import { Connection, PublicKey } from '@solana/web3.js';
import { TOKEN_2022_PROGRAM_ID, TOKEN_PROGRAM_ID } from '@solana/spl-token';
import type { AppConfig } from '../config.js';
import { CoinGeckoClient } from '../clients/coingecko.js';
import { SKR_MINT, SKR_STAKE_CONFIG, SKR_STAKING_PROGRAM } from '../constants.js';

const USER_STAKE_ACCOUNT_SIZE = 169;
const USER_STAKE_USER_OFFSET = 41;
const USER_STAKE_SHARES_OFFSET = 105;
const USER_STAKE_COST_BASIS_OFFSET = 121;
const USER_STAKE_UNSTAKING_OFFSET = 153;
const USER_STAKE_UNSTAKE_TIMESTAMP_OFFSET = 161;
const STAKE_CONFIG_SHARE_PRICE_OFFSET = 137;
const SHARE_PRECISION = 1_000_000_000n;
const SKR_DECIMALS = 6;
const SKR_DIVISOR = 1_000_000;

function readU128LE(data: Buffer, offset: number): bigint {
  const low = data.readBigUInt64LE(offset);
  const high = data.readBigUInt64LE(offset + 8);
  return low + (high << 64n);
}

function asNumber(amount: bigint): number {
  return Number(amount) / SKR_DIVISOR;
}

export class SkrService {
  constructor(private config: AppConfig, private coingecko: CoinGeckoClient) {}

  async panel(owner: string) {
    const connection = new Connection(this.config.SOLANA_RPC_URL, 'confirmed');
    const ownerKey = new PublicKey(owner);
    const skrMint = new PublicKey(SKR_MINT);
    const [legacyTokenAccounts, token2022Accounts, stakeAccounts, stakeConfigInfo, prices] = await Promise.all([
      connection.getTokenAccountsByOwner(ownerKey, { programId: TOKEN_PROGRAM_ID }, 'confirmed'),
      connection.getTokenAccountsByOwner(ownerKey, { programId: TOKEN_2022_PROGRAM_ID }, 'confirmed'),
      connection.getProgramAccounts(new PublicKey(SKR_STAKING_PROGRAM), {
        commitment: 'confirmed',
        filters: [
          { dataSize: USER_STAKE_ACCOUNT_SIZE },
          { memcmp: { offset: USER_STAKE_USER_OFFSET, bytes: owner } },
        ],
      }),
      connection.getAccountInfo(new PublicKey(SKR_STAKE_CONFIG), 'confirmed'),
      this.coingecko.simplePrices(['solana', 'seeker']).catch(() => ({ solana: null, seeker: null })),
    ]);

    let liquidRaw = 0n;
    for (const account of [...legacyTokenAccounts.value, ...token2022Accounts.value]) {
      if (account.account.data.length < 72) continue;
      const accountMint = new PublicKey(account.account.data.subarray(0, 32));
      if (accountMint.equals(skrMint)) liquidRaw += account.account.data.readBigUInt64LE(64);
    }
    let depositedRaw = 0n;
    let currentRaw = 0n;
    let unstakingRaw = 0n;
    let positions: Array<Record<string, unknown>> = [];
    if (stakeConfigInfo && stakeAccounts.length > 0) {
      const sharePrice = readU128LE(stakeConfigInfo.data, STAKE_CONFIG_SHARE_PRICE_OFFSET);
      positions = stakeAccounts.map(({ pubkey, account }) => {
        const data = account.data;
        const shares = readU128LE(data, USER_STAKE_SHARES_OFFSET);
        const costBasis = readU128LE(data, USER_STAKE_COST_BASIS_OFFSET);
        const unstakingAmount = data.readBigUInt64LE(USER_STAKE_UNSTAKING_OFFSET);
        const unstakeTimestamp = data.readBigInt64LE(USER_STAKE_UNSTAKE_TIMESTAMP_OFFSET);
        const deposited = shares * costBasis / SHARE_PRECISION;
        const current = shares * sharePrice / SHARE_PRECISION;
        depositedRaw += deposited;
        currentRaw += current;
        unstakingRaw += unstakingAmount;
        return {
          account: pubkey.toBase58(),
          guardianPool: new PublicKey(data.subarray(73, 105)).toBase58(),
          depositedSkr: asNumber(deposited),
          currentSkr: asNumber(current),
          yieldSkr: asNumber(current - deposited),
          unstakingSkr: asNumber(unstakingAmount),
          unstakeTimestamp: Number(unstakeTimestamp),
          withdrawAvailableAt: unstakeTimestamp > 0n ? new Date((Number(unstakeTimestamp) + 48 * 3600) * 1000).toISOString() : null,
        };
      });
    }
    const yieldRaw = currentRaw - depositedRaw;
    const skrUsd = prices.seeker ?? null;
    return {
      walletAddress: owner,
      mint: SKR_MINT,
      attribution: 'Data by CoinGecko API',
      liquid: {
        raw: liquidRaw.toString(),
        skr: asNumber(liquidRaw),
        usd: skrUsd === null ? null : asNumber(liquidRaw) * skrUsd,
      },
      staking: {
        program: SKR_STAKING_PROGRAM,
        stakeConfig: SKR_STAKE_CONFIG,
        positions,
        depositedSkr: asNumber(depositedRaw),
        currentSkr: asNumber(currentRaw),
        earnedSkr: asNumber(yieldRaw),
        earnedUsdCurrentPrice: skrUsd === null ? null : asNumber(yieldRaw) * skrUsd,
        unstakingSkr: asNumber(unstakingRaw),
        cooldownHours: 48,
      },
      yieldAttribution: {
        method: 'epoch prices are fetched only when a dated reward ledger exists; current yield is not backdated with today’s price',
        complete: false,
        epochs: [],
      },
      protocol: {
        rewardEpochHours: 48,
        inflationStartsPct: 10,
        annualDecayPct: 25,
        terminalInflationPct: 2,
      },
      spotUsd: skrUsd,
      fetchedAt: new Date().toISOString(),
    };
  }
}
