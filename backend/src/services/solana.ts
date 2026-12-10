import {
  AccountInfo,
  Commitment,
  Connection,
  ParsedAccountData,
  PublicKey,
  Transaction,
  VersionedTransaction,
} from '@solana/web3.js';
import {
  createBurnCheckedInstruction,
  createCloseAccountInstruction,
  getAssociatedTokenAddressSync,
  TOKEN_2022_PROGRAM_ID,
  TOKEN_PROGRAM_ID,
} from '@solana/spl-token';
import bs58 from 'bs58';
import nacl from 'tweetnacl';
import type { AppConfig } from '../config.js';
import { HeliusClient } from '../clients/helius.js';
import { HttpError } from '../errors.js';
import type { BurnClosePlan, BurnClosePlanItem, Network, TokenProgramKind } from '../types.js';

export interface RawTokenAccount {
  tokenAccount: string;
  mint: string;
  owner: string;
  closeAuthority: string | null;
  programId: string;
  programKind: TokenProgramKind;
  balanceRaw: string;
  balanceUi: number;
  decimals: number;
  lamports: number;
  dataLength: number;
  state: 'initialized' | 'uninitialized' | 'frozen';
  isNative: boolean;
  isAssociatedTokenAccount: boolean;
  nftLike: boolean;
  extensions: string[];
}

export function decodeTokenAccountData(data: Buffer): {
  mint: string;
  owner: string;
  amountRaw: string;
  state: 'initialized' | 'uninitialized' | 'frozen';
  isNative: boolean;
  closeAuthority: string | null;
} {
  if (data.length < 165) throw new Error(`token account data too short: ${data.length}`);
  const stateByte = data.readUInt8(108);
  const closeAuthorityOption = data.readUInt32LE(129);
  return {
    mint: new PublicKey(data.subarray(0, 32)).toBase58(),
    owner: new PublicKey(data.subarray(32, 64)).toBase58(),
    amountRaw: data.readBigUInt64LE(64).toString(),
    state: stateByte === 1 ? 'initialized' : stateByte === 2 ? 'frozen' : 'uninitialized',
    isNative: data.readUInt32LE(109) === 1,
    closeAuthority: closeAuthorityOption === 1 ? new PublicKey(data.subarray(133, 165)).toBase58() : null,
  };
}


function decodeMintDecimals(data: Buffer | null): number | null {
  if (!data || data.length < 45) return null;
  return data.readUInt8(44);
}

export function token2022Extensions(data: Buffer): string[] {
  if (data.length <= 166) return [];
  const extensions: string[] = [];
  let cursor = 166;
  while (cursor + 4 <= data.length && extensions.length < 32) {
    const type = data.readUInt16LE(cursor);
    const length = data.readUInt16LE(cursor + 2);
    if (length < 0 || cursor + 4 + length > data.length) break;
    extensions.push(`type-${type}`);
    cursor += 4 + length;
  }
  return extensions;
}

export function programKind(programId: PublicKey): TokenProgramKind {
  if (programId.equals(TOKEN_2022_PROGRAM_ID)) return 'token-2022';
  return 'spl-token';
}


function readCompactU16(raw: Buffer, offset: number): { value: number; offset: number } {
  let value = 0;
  let shift = 0;
  let position = offset;
  for (;;) {
    if (position >= raw.length || shift > 14) throw new HttpError(400, 'INVALID_TRANSACTION_PAYLOAD', 'transaction compact encoding is invalid');
    const byte = raw[position++];
    value |= (byte & 0x7f) << shift;
    if ((byte & 0x80) === 0) break;
    shift += 7;
  }
  return { value, offset: position };
}


function abortableFetch(timeoutMs: number): typeof fetch {
  return async (input, init) => {
    const controller = new AbortController();
    const timeout = setTimeout(() => controller.abort(), timeoutMs);
    let finished = false;
    const finish = () => {
      if (!finished) {
        finished = true;
        clearTimeout(timeout);
      }
    };
    try {
      const response = await fetch(input, { ...init, signal: controller.signal });
      for (const method of ['arrayBuffer', 'blob', 'formData', 'json', 'text'] as const) {
        const original = response[method].bind(response) as (...args: never[]) => Promise<unknown>;
        Object.defineProperty(response, method, {
          value: async (...args: never[]) => {
            try {
              return await original(...args);
            } finally {
              finish();
            }
          },
        });
      }
      return response;
    } catch (error) {
      finish();
      throw error;
    }
  };
}

export class SolanaService {
  constructor(private config: AppConfig, private helius: HeliusClient) {}

  connection(network: Network): Connection {
    return new Connection(network === 'devnet' ? this.config.SOLANA_DEVNET_RPC_URL : this.helius.rpcUrl(network), {
      commitment: 'confirmed',
      fetch: abortableFetch(this.config.API_TIMEOUT_MS),
      confirmTransactionInitialTimeout: this.config.API_TIMEOUT_MS,
    });
  }

  async solBalance(owner: string, network: Network): Promise<number> {
    return this.connection(network).getBalance(new PublicKey(owner), 'confirmed');
  }

  async tokenAccounts(owner: string, network: Network): Promise<RawTokenAccount[]> {
    const connection = this.connection(network);
    const ownerKey = new PublicKey(owner);
    const programs = [TOKEN_PROGRAM_ID, TOKEN_2022_PROGRAM_ID];
    const all: RawTokenAccount[] = [];
    for (const programId of programs) {
      const parsedResponse = await connection.getParsedTokenAccountsByOwner(ownerKey, { programId }, 'confirmed');
      const keys = parsedResponse.value.map((row) => row.pubkey);
      const rawAccounts: Awaited<ReturnType<typeof connection.getMultipleAccountsInfo>> = [];
      for (let start = 0; start < keys.length; start += 100) {
        rawAccounts.push(...await connection.getMultipleAccountsInfo(keys.slice(start, start + 100), 'confirmed'));
      }
      const decodedRows = parsedResponse.value.map((row, index) => {
        const rawInfo = rawAccounts[index];
        const rawBuffer = rawInfo?.data ? Buffer.from(rawInfo.data) : null;
        return {
          rawBuffer,
          decoded: rawBuffer && rawBuffer.length >= 165 ? decodeTokenAccountData(rawBuffer) : null,
        };
      });
      const mintKeys = [...new Set(parsedResponse.value.map((row, index) => {
        const accountData = row.account.data as ParsedAccountData;
        const info = accountData.parsed?.info as Record<string, unknown> | undefined;
        return String(info?.mint ?? decodedRows[index].decoded?.mint ?? '');
      }).filter(Boolean))].map((mint) => new PublicKey(mint));
      const mintDecimals = new Map<string, number>();
      for (let start = 0; start < mintKeys.length; start += 100) {
        const batch = mintKeys.slice(start, start + 100);
        const mintRows = await connection.getMultipleAccountsInfo(batch, 'confirmed');
        batch.forEach((key, index) => {
          const decimals = decodeMintDecimals(mintRows[index]?.data ? Buffer.from(mintRows[index].data) : null);
          if (decimals !== null) mintDecimals.set(key.toBase58(), decimals);
        });
      }
      parsedResponse.value.forEach((row, index) => {
        const accountData = row.account.data as ParsedAccountData;
        const info = accountData.parsed?.info as Record<string, unknown> | undefined;
        const tokenAmount = info?.tokenAmount as Record<string, unknown> | undefined;
        const { rawBuffer, decoded } = decodedRows[index];
        const balanceRaw = String(tokenAmount?.amount ?? decoded?.amountRaw ?? '0');
        const mintAddress = String(info?.mint ?? decoded?.mint ?? '');
        const parsedDecimals = typeof tokenAmount?.decimals === 'number' ? tokenAmount.decimals : null;
        const decimals = parsedDecimals ?? mintDecimals.get(mintAddress);
        if (decimals === undefined || decimals === null) return;
        const uiAmount = typeof tokenAmount?.uiAmount === 'number' ? tokenAmount.uiAmount : Number(balanceRaw) / 10 ** decimals;
        const dataLength = rawBuffer?.length ?? Number((row.account.data as unknown as { space?: number }).space ?? 0);
        all.push({
          tokenAccount: row.pubkey.toBase58(),
          mint: mintAddress,
          owner: String(info?.owner ?? decoded?.owner ?? owner),
          closeAuthority: decoded?.closeAuthority ?? null,
          programId: programId.toBase58(),
          programKind: programKind(programId),
          balanceRaw,
          balanceUi: uiAmount,
          decimals,
          lamports: row.account.lamports,
          dataLength,
          state: decoded?.state ?? 'initialized',
          isNative: Boolean(info?.isNative ?? decoded?.isNative ?? false),
          isAssociatedTokenAccount: (() => {
            try {
              return getAssociatedTokenAddressSync(new PublicKey(mintAddress), ownerKey, false, programId).equals(row.pubkey);
            } catch {
              return false;
            }
          })(),
          nftLike: decimals === 0 && balanceRaw === '1',
          extensions: rawBuffer ? token2022Extensions(rawBuffer) : [],
        });
      });
    }
    return all.filter((account) => account.mint.length > 0);
  }

  async buildBurnClosePlan(input: {
    owner: string;
    network: Network;
    accounts: RawTokenAccount[];
    allowNonZeroBurn: boolean;
    commitment?: Commitment;
  }): Promise<BurnClosePlan> {
    if (input.accounts.length === 0) throw new HttpError(400, 'EMPTY_SELECTION', 'no token accounts selected');
    if (input.accounts.length > 12) throw new HttpError(400, 'TOO_MANY_ACCOUNTS', 'bounded batches are limited to 12 accounts');
    const ownerKey = new PublicKey(input.owner);
    const transaction = new Transaction();
    const items: BurnClosePlanItem[] = [];
    let gross = 0;
    for (const account of input.accounts) {
      const tokenAccountKey = new PublicKey(account.tokenAccount);
      const mintKey = new PublicKey(account.mint);
      const programId = new PublicKey(account.programId);
      const balance = BigInt(account.balanceRaw);
      if (balance > 0n) {
        if (!input.allowNonZeroBurn) {
          throw new HttpError(409, 'NONZERO_BALANCE_REQUIRES_APPROVAL', `account ${account.tokenAccount} has a nonzero balance`);
        }
        transaction.add(createBurnCheckedInstruction(tokenAccountKey, mintKey, ownerKey, balance, account.decimals, [], programId));
        items.push({
          tokenAccount: account.tokenAccount,
          mint: account.mint,
          programId: account.programId,
          balanceRaw: account.balanceRaw,
          decimals: account.decimals,
          rentLamports: account.lamports,
          action: 'burn-close',
        });
      } else {
        items.push({
          tokenAccount: account.tokenAccount,
          mint: account.mint,
          programId: account.programId,
          balanceRaw: account.balanceRaw,
          decimals: account.decimals,
          rentLamports: account.lamports,
          action: 'close',
        });
      }
      transaction.add(createCloseAccountInstruction(tokenAccountKey, ownerKey, ownerKey, [], programId));
      gross += account.lamports;
    }

    const connection = this.connection(input.network);
    const latest = await connection.getLatestBlockhash(input.commitment ?? 'confirmed');
    transaction.recentBlockhash = latest.blockhash;
    transaction.feePayer = ownerKey;
    const feeCalculator = await connection.getFeeForMessage(transaction.compileMessage(), 'confirmed');
    if (feeCalculator.value === null) throw new HttpError(503, 'FEE_QUOTE_UNAVAILABLE', 'RPC could not quote the transaction fee; retry preparation');
    const fee = feeCalculator.value;
    const serialized = transaction.serialize({ requireAllSignatures: false, verifySignatures: false });
    if (serialized.length > 1232) throw new HttpError(400, 'BATCH_TOO_LARGE', 'selected instructions exceed the legacy transaction size limit');
    const simulation = await connection.simulateTransaction(VersionedTransaction.deserialize(serialized), {
      commitment: input.commitment ?? 'confirmed',
      replaceRecentBlockhash: false,
      sigVerify: false,
    });
    const simulationError = simulation.value.err ? JSON.stringify(simulation.value.err) : null;
    return {
      owner: input.owner,
      network: input.network,
      items,
      grossReclaimLamports: gross,
      estimatedNetworkFeeLamports: fee,
      expectedNetLamports: gross - fee,
      transactionBase64: Buffer.from(serialized).toString('base64'),
      blockhash: latest.blockhash,
      lastValidBlockHeight: latest.lastValidBlockHeight,
      simulation: {
        success: !simulation.value.err,
        error: simulationError,
        unitsConsumed: simulation.value.unitsConsumed ?? null,
      },
      expiresAt: new Date(Date.now() + 90_000).toISOString(),
    };
  }

  validateOwnerSignedTransaction(transactionBase64: string, owner: string): string {
    const raw = Buffer.from(transactionBase64, 'base64');
    if (raw.length < 66 || raw.length > 10_000) throw new HttpError(400, 'INVALID_TRANSACTION_PAYLOAD', 'signed transaction payload is missing or oversized');
    const signatureCount = readCompactU16(raw, 0);
    if (signatureCount.value < 1) throw new HttpError(400, 'UNSIGNED_TRANSACTION', 'signed transaction payload does not contain a signature');
    const messageOffset = signatureCount.offset + signatureCount.value * 64;
    if (raw.length <= messageOffset + 5) throw new HttpError(400, 'INVALID_TRANSACTION_PAYLOAD', 'signed transaction message is missing or truncated');
    const firstSignature = raw.subarray(signatureCount.offset, signatureCount.offset + 64);
    const versioned = (raw[messageOffset] & 0x80) !== 0;
    const headerOffset = messageOffset + (versioned ? 1 : 0);
    const requiredSignatures = raw[headerOffset];
    if (!requiredSignatures) throw new HttpError(400, 'INVALID_TRANSACTION_HEADER', 'transaction has no required signers');
    const accountCount = readCompactU16(raw, headerOffset + 3);
    if (accountCount.value < 1 || raw.length < accountCount.offset + 32) {
      throw new HttpError(400, 'INVALID_TRANSACTION_ACCOUNTS', 'transaction account keys are missing or truncated');
    }
    const feePayer = raw.subarray(accountCount.offset, accountCount.offset + 32);
    const ownerKey = new PublicKey(owner).toBytes();
    if (!Buffer.from(feePayer).equals(Buffer.from(ownerKey))) {
      throw new HttpError(403, 'TRANSACTION_OWNER_MISMATCH', 'authenticated wallet is not the transaction fee payer');
    }
    const message = raw.subarray(messageOffset);
    if (!nacl.sign.detached.verify(new Uint8Array(message), new Uint8Array(firstSignature), ownerKey)) {
      throw new HttpError(403, 'TRANSACTION_SIGNATURE_INVALID', 'first transaction signature does not verify for the authenticated wallet');
    }
    return bs58.encode(firstSignature);
  }

  async preflightSignedTransaction(transactionBase64: string, network: Network): Promise<void> {
    const raw = Buffer.from(transactionBase64, 'base64');
    if (raw.length < 64 || raw.length > 10_000) throw new HttpError(400, 'INVALID_TRANSACTION_PAYLOAD', 'signed transaction payload is missing or oversized');
    const connection = this.connection(network);
    const simulation = await connection.simulateTransaction(VersionedTransaction.deserialize(raw), {
      commitment: 'confirmed',
      replaceRecentBlockhash: false,
      sigVerify: true,
    });
    if (simulation.value.err) {
      throw new HttpError(409, 'SUBMIT_SIMULATION_FAILED', 'signed transaction failed preflight simulation and was not broadcast', simulation.value.err);
    }
  }

  async submitTransaction(transactionBase64: string, network: Network): Promise<string> {
    const raw = Buffer.from(transactionBase64, 'base64');
    if (raw.length < 64 || raw.length > 10_000) throw new HttpError(400, 'INVALID_TRANSACTION_PAYLOAD', 'signed transaction payload is missing or oversized');
    const connection = this.connection(network);
    return connection.sendRawTransaction(raw, {
      skipPreflight: false,
      preflightCommitment: 'confirmed',
      maxRetries: 4,
    });
  }

  async transactionExists(signature: string, network: Network): Promise<boolean> {
    const connection = this.connection(network);
    const statuses = await connection.getSignatureStatuses([signature], { searchTransactionHistory: true });
    if (statuses.value[0]) return true;
    const tx = await connection.getTransaction(signature, {
      commitment: 'confirmed',
      maxSupportedTransactionVersion: 0,
    });
    return tx !== null;
  }

  async reconcileReceipt(signature: string, owner: string, network: Network) {
    const connection = this.connection(network);
    const tx = await connection.getTransaction(signature, {
      commitment: 'confirmed',
      maxSupportedTransactionVersion: 0,
    });
    if (!tx) return { status: 'pending' as const };
    const ownerKey = new PublicKey(owner).toBytes();
    const index = tx.transaction.message.staticAccountKeys.findIndex((key) => Buffer.from(key.toBytes()).equals(Buffer.from(ownerKey)));
    const requiredSignatures = tx.transaction.message.header?.numRequiredSignatures ?? 1;
    if (index < 0 || index >= requiredSignatures) {
      throw new HttpError(409, 'RECEIPT_OWNER_NOT_SIGNER', 'the claimed wallet is not a signer of this transaction');
    }
    if (!tx.meta) return { status: 'pending' as const };
    const pre = tx.meta?.preBalances?.[index] ?? null;
    const post = tx.meta?.postBalances?.[index] ?? null;
    const net = pre !== null && post !== null ? post - pre : null;
    const postTokenIndexes = new Set((tx.meta?.postTokenBalances ?? []).map((balance) => balance.accountIndex));
    const loaded = tx.meta?.loadedAddresses;
    const accountKeys = [
      ...tx.transaction.message.staticAccountKeys,
      ...(loaded?.writable ?? []),
      ...(loaded?.readonly ?? []),
    ];
    const closedTokenAccounts = (tx.meta?.preTokenBalances ?? [])
      .filter((balance) => balance.owner === owner && !postTokenIndexes.has(balance.accountIndex))
      .map((balance) => accountKeys[balance.accountIndex]?.toBase58())
      .filter((address): address is string => typeof address === 'string');
    return {
      status: tx.meta?.err ? 'failed' as const : 'confirmed' as const,
      feeLamports: tx.meta?.fee ?? null,
      confirmedNetLamports: net,
      closedTokenAccounts,
    };
  }
}
