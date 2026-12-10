export type Network = 'mainnet' | 'devnet';

export type TokenProgramKind = 'spl-token' | 'token-2022';

export interface TokenAccountInventoryItem {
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
  pinned: boolean;
  excluded: boolean;
  exclusionReason: string | null;
  priceUsd: number | null;
  marketMarkUsd: number | null;
  reserveUsd: number | null;
  quotedProceedsUsd: number | null;
  gtScore: number | null;
  mintAuthorityRenounced: boolean | null;
  freezeAuthorityRenounced: boolean | null;
  honeypot: boolean | null;
  holders: number | null;
  topHolderConcentrationPct: number | null;
  name: string | null;
  symbol: string | null;
  logoUrl: string | null;
  jupiterRoute: {
    available: boolean;
    status: 'available' | 'unavailable' | 'not_queried' | 'not_applicable' | 'unsupported_network';
    outAmountRaw: string | null;
    minimumReceivedRaw: string | null;
    priceImpactPct: number | null;
  };
}

export interface InboundEvent {
  walletAddress: string;
  network: Network;
  signature: string;
  instructionIndex: number;
  tokenAccount: string;
  mint: string;
  amountRaw: string;
  decimals: number | null;
  programId: string | null;
  source: string | null;
  blockTime: number | null;
  ingestionSource: 'helius-enhanced' | 'helius-webhook' | 'inventory-scan';
  createdAt: string;
}

export interface InventoryResponse {
  walletAddress: string;
  network: Network;
  watchOnly: boolean;
  attribution: 'Data by CoinGecko API';
  solBalanceLamports: number;
  reclaimableLamports: number;
  reclaimableSol: number;
  pricedTokens: number;
  totalMarketMarkUsd: number;
  accounts: TokenAccountInventoryItem[];
  inboundEvents: InboundEvent[];
  fetchedAt: string;
  priceReferenceOnly: boolean;
}

export interface BurnClosePlanItem {
  tokenAccount: string;
  mint: string;
  programId: string;
  balanceRaw: string;
  decimals: number;
  rentLamports: number;
  action: 'close' | 'burn-close';
}

export interface BurnClosePlan {
  owner: string;
  network: Network;
  items: BurnClosePlanItem[];
  grossReclaimLamports: number;
  estimatedNetworkFeeLamports: number;
  expectedNetLamports: number;
  transactionBase64: string;
  blockhash: string;
  lastValidBlockHeight: number;
  simulation: {
    success: boolean;
    error: string | null;
    unitsConsumed: number | null;
  };
  expiresAt: string;
}

export interface ReceiptRecord {
  signature: string;
  walletAddress: string;
  network: Network;
  action: string;
  feeLamports: number | null;
  grossReclaimLamports: number | null;
  confirmedNetLamports: number | null;
  confirmedNetSol: number | null;
  accountsClosed: string[];
  retainedHoldings: string[];
  status: 'pending' | 'confirmed' | 'failed' | 'expired';
  explorerUrl: string;
  createdAt: string;
  confirmedAt: string | null;
}
