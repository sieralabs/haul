import type { AppConfig } from '../config.js';
import { JupiterClient } from '../clients/jupiter.js';
import { HaulDatabase } from '../db/database.js';
import { HttpError } from '../errors.js';
import type { BurnClosePlan, Network, ReceiptRecord } from '../types.js';
import { RawTokenAccount, SolanaService } from './solana.js';
import { InventoryService } from './inventory.js';
import { DEFAULT_EXCLUDED_MINTS, WRAPPED_SOL_MINT } from '../constants.js';
import { TOKEN_2022_PROGRAM_ID, TOKEN_PROGRAM_ID } from '@solana/spl-token';

function ensureProgramAllowed(account: RawTokenAccount): void {
  if (account.programId !== TOKEN_PROGRAM_ID.toBase58() && account.programId !== TOKEN_2022_PROGRAM_ID.toBase58()) {
    throw new HttpError(409, 'UNSAFE_TOKEN_PROGRAM', `unsupported token program for ${account.tokenAccount}`);
  }
}

export class ActionService {
  constructor(
    private config: AppConfig,
    private db: HaulDatabase,
    private solana: SolanaService,
    private jupiter: JupiterClient,
    private inventory: InventoryService,
  ) {}

  async prepareBurnClose(input: {
    owner: string;
    network: Network;
    tokenAccounts: string[];
    allowNonZeroBurn: boolean;
  }): Promise<BurnClosePlan> {
    const requested = [...new Set(input.tokenAccounts)];
    if (requested.length === 0) throw new HttpError(400, 'EMPTY_SELECTION', 'no token accounts selected');
    if (requested.length > 12) throw new HttpError(400, 'BATCH_TOO_LARGE', 'burn/close batches are bounded to 12 accounts');
    const [inventoryAccounts, pins, sgtMints] = await Promise.all([
      this.solana.tokenAccounts(input.owner, input.network),
      Promise.resolve(this.db.pinsFor(input.owner)),
      input.network === 'mainnet' ? this.inventory.sgtMints(input.owner, false) : Promise.resolve(new Set<string>()),
    ]);
    const byAccount = new Map(inventoryAccounts.map((account) => [account.tokenAccount, account]));
    const selected = requested.map((tokenAccount) => {
      const account = byAccount.get(tokenAccount);
      if (!account) throw new HttpError(404, 'TOKEN_ACCOUNT_NOT_FOUND', `token account ${tokenAccount} is not owned by this wallet`);
      const closeAuthority = account.closeAuthority ?? account.owner;
      if (account.owner !== input.owner && closeAuthority !== input.owner) {
        throw new HttpError(403, 'CLOSE_AUTHORITY_MISMATCH', `wallet is not owner or close authority for ${tokenAccount}`);
      }
      ensureProgramAllowed(account);
      if (account.state !== 'initialized') throw new HttpError(409, 'ACCOUNT_NOT_CLOSABLE', `token account ${tokenAccount} is ${account.state}`);
      if (account.isNative || account.mint === WRAPPED_SOL_MINT) throw new HttpError(409, 'EXCLUDED_WRAPPED_SOL', 'wrapped SOL is never bulk-burned');
      if (DEFAULT_EXCLUDED_MINTS.has(account.mint)) throw new HttpError(409, 'EXCLUDED_ECOSYSTEM_ASSET', `${account.mint} is protected`);
      if (sgtMints.has(account.mint)) throw new HttpError(409, 'EXCLUDED_SGT', 'Seeker Genesis Tokens are never bulk-burned');
      if (pins.has(account.mint)) throw new HttpError(409, 'PINNED_HOLDING', `${account.mint} is pinned`);
      if (account.nftLike) throw new HttpError(409, 'NFT_LIKE_EXCLUDED', 'NFT-like holdings are excluded from bulk burn');
      return account;
    });

    const nonzero = selected.filter((account) => BigInt(account.balanceRaw) > 0n);
    if (nonzero.length > 0 && !input.allowNonZeroBurn) {
      throw new HttpError(409, 'NONZERO_BALANCE_REQUIRES_APPROVAL', 'nonzero balances require explicit burn approval');
    }
    if (input.network === 'mainnet') {
      const quoteChecks = await Promise.all(nonzero.map((account) => this.jupiter.quoteExactIn(account.mint, account.balanceRaw)));
      quoteChecks.forEach((quote, index) => {
        if (!quote) throw new HttpError(409, 'NO_JUPITER_ROUTE', `${nonzero[index].mint} has no Jupiter route and cannot be selected`);
      });
    }

    const plan = await this.solana.buildBurnClosePlan({
      owner: input.owner,
      network: input.network,
      accounts: selected,
      allowNonZeroBurn: input.allowNonZeroBurn,
    });
    if (!plan.simulation.success) {
      const invalidFeeBalance = plan.simulation.error?.includes('InvalidAccountForFee') === true;
      throw new HttpError(
        409,
        invalidFeeBalance ? 'INSUFFICIENT_FEE_BALANCE' : 'SIMULATION_FAILED',
        invalidFeeBalance ? 'the wallet does not have enough SOL to pay the network fee for this cleanup' : 'transaction simulation failed',
        plan.simulation,
      );
    }
    return plan;
  }

  async sellQuote(owner: string, mint: string, amountRaw: string) {
    const quote = await this.jupiter.quoteExactIn(mint, amountRaw);
    if (!quote) throw new HttpError(404, 'NO_JUPITER_ROUTE', 'no Jupiter route exists for the exact size');
    return { owner, quote, attribution: 'Data by CoinGecko API' };
  }

  async prepareSell(owner: string, mint: string, amountRaw: string, network: Network, sourceTokenAccount: string) {
    if (network !== 'mainnet') throw new HttpError(409, 'SELL_NETWORK_UNSUPPORTED', 'Jupiter sell preparation is mainnet-only');
    const accounts = await this.solana.tokenAccounts(owner, network);
    const source = accounts.find((account) => account.tokenAccount === sourceTokenAccount);
    if (!source) throw new HttpError(404, 'TOKEN_ACCOUNT_NOT_FOUND', 'source token account is not owned by this wallet');
    if (source.mint !== mint) throw new HttpError(409, 'SOURCE_MINT_MISMATCH', 'source token account does not hold the requested mint');
    if (source.balanceRaw !== amountRaw) throw new HttpError(409, 'SELL_AMOUNT_MISMATCH', 'sell preparation must use the exact balance of the selected token account');
    if (!source.isAssociatedTokenAccount) {
      throw new HttpError(409, 'NON_ASSOCIATED_SOURCE_UNSUPPORTED', 'selling from non-associated token accounts is disabled because Jupiter would otherwise spend the associated account');
    }
    const quote = await this.jupiter.quoteExactIn(mint, amountRaw);
    if (!quote) throw new HttpError(404, 'NO_JUPITER_ROUTE', 'no Jupiter route exists for the exact size');
    const transactionBase64 = await this.jupiter.buildSwapTransaction(quote.raw, owner);
    return { owner, sourceTokenAccount, quote, transactionBase64, attribution: 'Data by CoinGecko API' };
  }

  async recordReceipt(input: {
    signature: string;
    owner: string;
    network: Network;
    action: string;
    accountsClosed: string[];
    retainedHoldings: string[];
    grossReclaimLamports?: number;
  }): Promise<ReceiptRecord> {
    const existing = this.db.getReceipt(input.signature);
    if (existing && (existing.walletAddress !== input.owner || existing.network !== input.network)) {
      throw new HttpError(409, 'RECEIPT_IDENTITY_CONFLICT', 'receipt signature is already bound to a different wallet or network');
    }
    const submitted = this.db.submittedTransaction(input.signature);
    if (!submitted) throw new HttpError(409, 'RECEIPT_SUBMISSION_UNKNOWN', 'receipts must reference a transaction submitted through this wallet session');
    if (submitted.walletAddress !== input.owner || submitted.network !== input.network) {
      throw new HttpError(409, 'RECEIPT_IDENTITY_CONFLICT', 'submitted transaction is bound to a different wallet or network');
    }
    if (existing) return this.refreshReceipt(input.signature);
    const chain = await this.solana.reconcileReceipt(input.signature, input.owner, input.network);
    const currentBinding = this.db.submittedTransaction(input.signature);
    if (!currentBinding || currentBinding.walletAddress !== input.owner || currentBinding.network !== input.network) {
      throw new HttpError(409, 'RECEIPT_IDENTITY_CONFLICT', 'submission binding changed before the receipt could be recorded');
    }
    if (!currentBinding.authoritative && chain.status === 'pending') {
      throw new HttpError(409, 'RECEIPT_SUBMISSION_PENDING', 'transaction submission is not authoritative and no chain transaction is visible yet');
    }
    if (chain.status !== 'pending') this.db.markSubmittedTransactionAuthoritative(input.signature, input.owner, input.network);
    const terminal = chain.status !== 'pending';
    const initialReceipt = {
      signature: input.signature,
      walletAddress: input.owner,
      network: input.network,
      action: input.action,
      feeLamports: terminal ? chain.feeLamports ?? null : null,
      grossReclaimLamports: input.grossReclaimLamports ?? null,
      confirmedNetLamports: terminal ? chain.confirmedNetLamports ?? null : null,
      accountsClosed: chain.status === 'confirmed'
        ? input.action === 'burn-close' ? chain.closedTokenAccounts ?? [] : []
        : chain.status === 'failed' ? [] : input.accountsClosed,
      retainedHoldings: input.retainedHoldings,
      status: chain.status,
      confirmedAt: terminal ? new Date().toISOString() : null,
    };
    const inserted = this.db.insertReceiptIfAbsent(initialReceipt);
    let stored = this.db.getReceipt(input.signature);
    if (!stored) throw new HttpError(500, 'RECEIPT_INSERT_FAILED', 'receipt could not be recorded');
    if (!inserted && terminal && (stored.status === 'pending' || stored.status === 'expired')) {
      this.db.upsertReceipt({
        ...initialReceipt,
        action: stored.action,
        grossReclaimLamports: stored.grossReclaimLamports,
        accountsClosed: chain.status === 'confirmed'
          ? stored.action === 'burn-close' ? chain.closedTokenAccounts ?? [] : []
          : [],
        retainedHoldings: stored.retainedHoldings,
      });
      stored = this.db.getReceipt(input.signature);
      if (!stored) throw new HttpError(500, 'RECEIPT_INSERT_FAILED', 'receipt could not be recorded');
    }
    return stored;
  }

  getReceipt(signature: string): ReceiptRecord | null {
    return this.db.getReceipt(signature);
  }

  async refreshReceipt(signature: string): Promise<ReceiptRecord> {
    const current = this.db.getReceipt(signature);
    if (!current) throw new HttpError(404, 'RECEIPT_NOT_FOUND', 'receipt is not recorded');
    const owner = current.walletAddress;
    const network = current.network;
    if (current.status === 'confirmed' || current.status === 'failed') return current;
    const chain = await this.solana.reconcileReceipt(signature, owner, network);
    const createdAtMs = Date.parse(current.createdAt);
    const expiredWithoutLanding = chain.status === 'pending' && Number.isFinite(createdAtMs) && Date.now() - createdAtMs > 10 * 60 * 1000;
    if (chain.status === 'pending' && !expiredWithoutLanding) {
      const raced = this.db.getReceipt(signature);
      if (!raced) throw new HttpError(404, 'RECEIPT_NOT_FOUND', 'receipt is not recorded');
      return raced;
    }
    const latest = this.db.getReceipt(signature);
    if (!latest) throw new HttpError(404, 'RECEIPT_NOT_FOUND', 'receipt is not recorded');
    if (latest.status === 'confirmed' || latest.status === 'failed') return latest;
    if (chain.status === 'pending' && latest.status === 'expired') return latest;
    const terminal = chain.status !== 'pending';
    this.db.upsertReceipt({
      signature,
      walletAddress: owner,
      network,
      action: latest.action,
      feeLamports: chain.feeLamports ?? null,
      grossReclaimLamports: latest.grossReclaimLamports,
      confirmedNetLamports: chain.confirmedNetLamports ?? null,
      accountsClosed: chain.status === 'confirmed'
        ? latest.action === 'burn-close' ? chain.closedTokenAccounts ?? [] : []
        : chain.status === 'failed' ? [] : latest.accountsClosed,
      retainedHoldings: latest.retainedHoldings,
      status: expiredWithoutLanding ? 'expired' : chain.status,
      confirmedAt: terminal ? new Date().toISOString() : null,
    });
    const updated = this.db.getReceipt(signature);
    if (!updated) throw new HttpError(404, 'RECEIPT_NOT_FOUND', 'receipt is not recorded');
    return updated;
  }
}
