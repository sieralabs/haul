import { createHash } from 'node:crypto';
import type { FastifyRequest } from 'fastify';
import type { HaulDatabase } from '../db/database.js';
import { HttpError } from '../errors.js';

export function bearerToken(request: FastifyRequest): string | null {
  const header = request.headers.authorization;
  if (!header?.startsWith('Bearer ')) return null;
  return header.slice('Bearer '.length).trim() || null;
}

export function tokenHash(token: string): string {
  return createHash('sha256').update(token).digest('hex');
}

export type RequireWalletSession = (request: FastifyRequest, walletAddress: string, network?: string) => void;
export type OptionalMatchingSession = (request: FastifyRequest, walletAddress: string, network?: string) => boolean;

export function createSessionGuards(db: HaulDatabase): {
  requireWalletSession: RequireWalletSession;
  optionalMatchingSession: OptionalMatchingSession;
} {
  function requireWalletSession(request: FastifyRequest, walletAddress: string, network?: string): void {
    const token = bearerToken(request);
    const session = token ? db.sessionFor(tokenHash(token)) : null;
    if (!session) throw new HttpError(401, 'SIWS_REQUIRED', 'sign in with the wallet before changing wallet-owned state');
    if (session.walletAddress !== walletAddress) throw new HttpError(403, 'SESSION_WALLET_MISMATCH', 'authenticated wallet does not match the requested wallet');
    if (network && session.network !== network) throw new HttpError(403, 'SESSION_NETWORK_MISMATCH', 'authenticated session does not match the requested network');
  }

  function optionalMatchingSession(request: FastifyRequest, walletAddress: string, network?: string): boolean {
    const token = bearerToken(request);
    const session = token ? db.sessionFor(tokenHash(token)) : null;
    return Boolean(session && session.walletAddress === walletAddress && (!network || session.network === network));
  }

  return { requireWalletSession, optionalMatchingSession };
}
