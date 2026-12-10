import type { AppConfig } from '../config.js';
import { CoinGeckoClient, TokenEnrichment } from '../clients/coingecko.js';
import { HeliusClient, extractInboundEvents } from '../clients/helius.js';
import { JupiterClient } from '../clients/jupiter.js';
import { HaulDatabase } from '../db/database.js';
import { DEFAULT_EXCLUDED_MINTS, LAMPORTS_PER_SOL, WRAPPED_SOL_MINT } from '../constants.js';
import type { InventoryResponse, Network, TokenAccountInventoryItem } from '../types.js';
import { RawTokenAccount, SolanaService } from './solana.js';
import { address, createSolanaRpc } from '@solana/kit';
import { getSeekerGenesisTokens } from '@solana-mobile/skr-genesis-token';

function emptyRoute(status: 'unavailable' | 'not_queried' | 'not_applicable' | 'unsupported_network' = 'unavailable') {
  return { available: false, status, outAmountRaw: null, minimumReceivedRaw: null, priceImpactPct: null };
}

function mergeEnrichment(base: TokenEnrichment | undefined, info: TokenEnrichment | null | undefined): TokenEnrichment | undefined {
  if (!base) return info ?? undefined;
  if (!info) return base;
  return {
    ...base,
    name: info.name ?? base.name,
    symbol: info.symbol ?? base.symbol,
    logoUrl: info.logoUrl ?? base.logoUrl,
    reserveUsd: info.reserveUsd ?? base.reserveUsd,
    gtScore: info.gtScore ?? base.gtScore,
    mintAuthorityRenounced: info.mintAuthorityRenounced ?? base.mintAuthorityRenounced,
    freezeAuthorityRenounced: info.freezeAuthorityRenounced ?? base.freezeAuthorityRenounced,
    honeypot: info.honeypot ?? base.honeypot,
    holders: info.holders ?? base.holders,
    priceUsd: info.priceUsd ?? base.priceUsd,
  };
}

export class InventoryService {
  constructor(
    private config: AppConfig,
    private db: HaulDatabase,
    private coingecko: CoinGeckoClient,
    private helius: HeliusClient,
    private jupiter: JupiterClient,
    private solana: SolanaService,
  ) {}

  async sgtMints(owner: string, failOpen = true): Promise<Set<string>> {
    try {
      const rpc = createSolanaRpc(this.config.SOLANA_RPC_URL);
      const tokens = await getSeekerGenesisTokens(rpc, address(owner), { abortSignal: AbortSignal.timeout(this.config.API_TIMEOUT_MS) });
      return new Set(tokens.map((token) => String(token.mint)));
    } catch (error) {
      if (!failOpen) throw error;
      return new Set();
    }
  }

  async ingestEnhancedHistory(owner: string): Promise<void> {
    try {
      const transactions = await this.helius.enhancedTransactions(owner, this.config.API_MAX_LIMIT);
      for (const event of extractInboundEvents(owner, transactions, 'helius-enhanced')) this.db.upsertInboundEvent(event);
    } catch {
    }
  }

  async inventory(owner: string, network: Network, watchOnly: boolean): Promise<InventoryResponse> {
    if (network === 'mainnet') await this.ingestEnhancedHistory(owner);
    const [accounts, solBalance, pins, sgtMints] = await Promise.all([
      this.solana.tokenAccounts(owner, network),
      this.solana.solBalance(owner, network),
      Promise.resolve(this.db.pinsFor(owner)),
      network === 'mainnet' ? this.sgtMints(owner) : Promise.resolve(new Set<string>()),
    ]);

    const nonzeroMints = [...new Set(accounts.filter((account) => account.balanceRaw !== '0').map((account) => account.mint))];
    const [prices, multi, simple] = await Promise.all([
      nonzeroMints.length ? this.coingecko.tokenPrices(nonzeroMints).catch(() => new Map<string, number>()) : Promise.resolve(new Map<string, number>()),
      nonzeroMints.length ? this.coingecko.multiTokenData(nonzeroMints).catch(() => new Map<string, TokenEnrichment>()) : Promise.resolve(new Map<string, TokenEnrichment>()),
      this.coingecko.simplePrices(['solana', 'seeker']).catch(() => ({ solana: null, seeker: null })),
    ]);

    const infoByMint = new Map<string, TokenEnrichment>();
    const infoTargets = nonzeroMints.slice(0, 30);
    const infos = await Promise.allSettled(infoTargets.map((mint) => this.coingecko.tokenInfo(mint)));
    infos.forEach((result, index) => {
      if (result.status === 'fulfilled') infoByMint.set(infoTargets[index], mergeEnrichment(multi.get(infoTargets[index]), result.value) as TokenEnrichment);
    });

    const concentration = new Map<string, number | null>();
    const concentrationResults = await Promise.allSettled(infoTargets.slice(0, 15).map((mint) => this.coingecko.topHolderConcentration(mint)));
    concentrationResults.forEach((result, index) => {
      concentration.set(infoTargets[index], result.status === 'fulfilled' ? result.value : null);
    });

    const quotableAccounts = accounts
      .filter((account) => account.balanceRaw !== '0' && account.balanceUi > 0 && !account.nftLike && network === 'mainnet');
    const quoteCandidates = quotableAccounts.slice(0, 20);
    const quoteCandidateAccounts = new Set(quoteCandidates.map((account) => account.tokenAccount));
    const quotableAccountSet = new Set(quotableAccounts.map((account) => account.tokenAccount));
    const quoteResults = await Promise.allSettled(quoteCandidates.map((account) => this.jupiter.quoteExactIn(account.mint, account.balanceRaw)));
    const quoteByAccount = new Map<string, Awaited<ReturnType<JupiterClient['quoteExactIn']>>>();
    const quoteErroredAccounts = new Set<string>();
    quoteResults.forEach((result, index) => {
      if (result.status === 'fulfilled') quoteByAccount.set(quoteCandidates[index].tokenAccount, result.value);
      else quoteErroredAccounts.add(quoteCandidates[index].tokenAccount);
    });

    const solUsd = simple.solana ?? null;
    const items = accounts.map((account) => this.presentAccount(account, {
      pins,
      sgtMints,
      owner,
      price: prices.get(account.mint) ?? multi.get(account.mint)?.priceUsd ?? null,
      enrichment: infoByMint.get(account.mint) ?? multi.get(account.mint),
      topHolderConcentrationPct: concentration.get(account.mint) ?? null,
      quote: quoteByAccount.get(account.tokenAccount) ?? null,
      quoteStatus: network !== 'mainnet'
        ? 'unsupported_network' as const
        : account.balanceRaw === '0' || account.nftLike
          ? 'not_applicable' as const
          : quoteErroredAccounts.has(account.tokenAccount)
            ? 'not_queried' as const
            : quoteCandidateAccounts.has(account.tokenAccount)
              ? 'unavailable' as const
              : quotableAccountSet.has(account.tokenAccount)
                ? 'not_queried' as const
                : 'not_applicable' as const,
      solUsd,
    }));

    const response: InventoryResponse = {
      walletAddress: owner,
      network,
      watchOnly,
      attribution: 'Data by CoinGecko API',
      solBalanceLamports: solBalance,
      reclaimableLamports: items.filter((item) => !item.excluded && item.state !== 'frozen').reduce((sum, item) => sum + item.lamports, 0),
      reclaimableSol: items.filter((item) => !item.excluded && item.state !== 'frozen').reduce((sum, item) => sum + item.lamports, 0) / LAMPORTS_PER_SOL,
      pricedTokens: items.filter((item) => item.priceUsd !== null).length,
      totalMarketMarkUsd: items.reduce((sum, item) => sum + (item.marketMarkUsd ?? 0), 0),
      accounts: items.sort((a, b) => (b.marketMarkUsd ?? 0) - (a.marketMarkUsd ?? 0) || b.lamports - a.lamports),
      inboundEvents: network === 'mainnet' ? this.db.listInboundEvents(owner, this.config.API_MAX_LIMIT) : [],
      fetchedAt: new Date().toISOString(),
      priceReferenceOnly: network === 'devnet',
    };
    this.db.saveInventorySnapshot(owner, network, response);
    return response;
  }

  private presentAccount(account: RawTokenAccount, context: {
    owner: string;
    pins: Set<string>;
    sgtMints: Set<string>;
    price: number | null;
    enrichment?: TokenEnrichment;
    topHolderConcentrationPct: number | null;
    quote: Awaited<ReturnType<JupiterClient['quoteExactIn']>> | null;
    quoteStatus: 'unavailable' | 'not_queried' | 'not_applicable' | 'unsupported_network';
    solUsd: number | null;
  }): TokenAccountInventoryItem {
    const pinned = context.pins.has(account.mint);
    let exclusionReason: string | null = null;
    if (account.isNative || account.mint === WRAPPED_SOL_MINT) exclusionReason = 'wrapped SOL is excluded';
    else if (DEFAULT_EXCLUDED_MINTS.has(account.mint)) exclusionReason = 'protected ecosystem asset';
    else if (context.sgtMints.has(account.mint)) exclusionReason = 'Seeker Genesis Token is excluded';
    else if (pinned) exclusionReason = 'pinned by user';
    else if ((account.closeAuthority ?? account.owner) !== context.owner) exclusionReason = 'close authority differs';
    else if (account.nftLike) exclusionReason = 'NFT-like holding is excluded';
    else if (account.state === 'frozen') exclusionReason = 'frozen account';
    const price = context.price;
    const marketMarkUsd = price !== null ? account.balanceUi * price : null;
    const quoteOutLamports = context.quote ? Number(context.quote.outAmountRaw) : null;
    return {
      ...account,
      pinned,
      excluded: exclusionReason !== null,
      exclusionReason,
      priceUsd: price,
      marketMarkUsd,
      reserveUsd: context.enrichment?.reserveUsd ?? null,
      quotedProceedsUsd: quoteOutLamports !== null && context.solUsd !== null ? quoteOutLamports / LAMPORTS_PER_SOL * context.solUsd : null,
      gtScore: context.enrichment?.gtScore ?? null,
      mintAuthorityRenounced: context.enrichment?.mintAuthorityRenounced ?? null,
      freezeAuthorityRenounced: context.enrichment?.freezeAuthorityRenounced ?? null,
      honeypot: context.enrichment?.honeypot ?? null,
      holders: context.enrichment?.holders ?? null,
      topHolderConcentrationPct: context.topHolderConcentrationPct,
      name: context.enrichment?.name ?? null,
      symbol: context.enrichment?.symbol ?? null,
      logoUrl: context.enrichment?.logoUrl ?? null,
      jupiterRoute: context.quote
        ? {
            available: true,
            status: 'available' as const,
            outAmountRaw: context.quote.outAmountRaw,
            minimumReceivedRaw: context.quote.minimumReceivedRaw,
            priceImpactPct: context.quote.priceImpactPct,
          }
        : emptyRoute(context.quoteStatus),
    };
  }

  latestSnapshot(owner: string, network: Network): InventoryResponse | null {
    return this.db.latestInventorySnapshot(owner, network) as InventoryResponse | null;
  }
}
