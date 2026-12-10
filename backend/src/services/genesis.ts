import { address, createSolanaRpc } from '@solana/kit';
import { getSeekerGenesisTokens } from '@solana-mobile/skr-genesis-token';
import type { AppConfig } from '../config.js';

export class GenesisService {
  constructor(private config: AppConfig) {}

  async lane(owner: string) {
    const rpc = createSolanaRpc(this.config.SOLANA_RPC_URL);
    const tokens = await getSeekerGenesisTokens(rpc, address(owner), { abortSignal: AbortSignal.timeout(this.config.API_TIMEOUT_MS) });
    return {
      walletAddress: owner,
      verified: tokens.length > 0,
      verificationMethod: 'Token-2022 TokenGroupMember and MetadataPointer extensions',
      groupAddress: 'GT22s89nU4iWFkNXj1Bw6uYhJJWDRPpShHt4Bk8f99Te',
      tokens: tokens.map((token) => ({
        mint: String(token.mint),
        tokenAccount: String(token.tokenAccount),
        memberNumber: token.memberNumber.toString(),
      })),
      drops: tokens.map((token) => ({
        id: `sgt-${String(token.mint)}`,
        issuer: 'Solana Mobile',
        title: `Seeker Genesis Token #${token.memberNumber.toString()}`,
        verified: true,
        mint: String(token.mint),
      })),
      fetchedAt: new Date().toISOString(),
    };
  }
}
