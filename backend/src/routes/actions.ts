import type { FastifyInstance } from 'fastify';
import { z } from 'zod';
import type { HaulDatabase } from '../db/database.js';
import { HttpError } from '../errors.js';
import type { ActionService } from '../services/actions.js';
import type { SolanaService } from '../services/solana.js';
import type { RequireWalletSession } from '../http/session.js';
import { networkSchema, solanaAddressSchema } from '../util/validation.js';

export function registerActionRoutes(app: FastifyInstance, deps: {
  actions: ActionService;
  solana: SolanaService;
  db: HaulDatabase;
  requireWalletSession: RequireWalletSession;
}): void {
  const { actions, solana, db, requireWalletSession } = deps;
  const activeSubmissions = new Set<string>();

  app.post('/v1/actions/burn-close/prepare', async (request) => {
    const body = z.object({
      owner: solanaAddressSchema,
      network: networkSchema.default('mainnet'),
      tokenAccounts: z.array(solanaAddressSchema).min(1).max(12),
      allowNonZeroBurn: z.boolean().default(false),
    }).parse(request.body);
    requireWalletSession(request, body.owner, body.network);
    return actions.prepareBurnClose(body);
  });

  app.post('/v1/actions/sell/quote', async (request) => {
    const body = z.object({
      owner: solanaAddressSchema,
      mint: solanaAddressSchema,
      amountRaw: z.string().regex(/^\d+$/),
    }).parse(request.body);
    requireWalletSession(request, body.owner);
    return actions.sellQuote(body.owner, body.mint, body.amountRaw);
  });

  app.post('/v1/actions/sell/prepare', async (request) => {
    const body = z.object({
      owner: solanaAddressSchema,
      network: networkSchema.default('mainnet'),
      mint: solanaAddressSchema,
      amountRaw: z.string().regex(/^\d+$/),
      tokenAccount: solanaAddressSchema,
    }).parse(request.body);
    requireWalletSession(request, body.owner, body.network);
    return actions.prepareSell(body.owner, body.mint, body.amountRaw, body.network, body.tokenAccount);
  });

  app.post('/v1/actions/submit', async (request) => {
    const body = z.object({
      owner: solanaAddressSchema,
      network: networkSchema.default('mainnet'),
      transactionBase64: z.string().min(64).max(14_000),
    }).parse(request.body);
    requireWalletSession(request, body.owner, body.network);
    const expectedSignature = solana.validateOwnerSignedTransaction(body.transactionBase64, body.owner);
    if (activeSubmissions.has(expectedSignature)) throw new HttpError(409, 'SUBMISSION_IN_PROGRESS', 'this signed transaction is already being submitted');
    activeSubmissions.add(expectedSignature);
    try {
      const existing = db.submittedTransaction(expectedSignature);
      if (existing && existing.walletAddress !== body.owner) {
        throw new HttpError(409, 'SUBMIT_IDENTITY_CONFLICT', 'transaction signature is already bound to a different wallet');
      }
      if (existing && existing.network !== body.network) {
        if (existing.authoritative) {
          throw new HttpError(409, 'SUBMIT_NETWORK_CONFLICT', 'transaction signature is already bound to another network');
        }
        let originalNetworkHasTransaction = false;
        try {
          originalNetworkHasTransaction = await solana.transactionExists(expectedSignature, existing.network);
        } catch {
          throw new HttpError(409, 'SUBMIT_NETWORK_UNCERTAIN', 'the earlier network submission could not be checked; retry before changing networks');
        }
        if (originalNetworkHasTransaction) {
          db.markSubmittedTransactionAuthoritative(expectedSignature, existing.walletAddress, existing.network);
          throw new HttpError(409, 'SUBMIT_NETWORK_CONFLICT', 'transaction signature is already present on another network');
        }
        if (db.getReceipt(expectedSignature)) {
          throw new HttpError(409, 'SUBMIT_NETWORK_CONFLICT', 'a receipt is already bound to the earlier network');
        }
        if (!db.rebindProvisionalSubmittedTransaction(expectedSignature, body.owner, body.network)) {
          throw new HttpError(409, 'SUBMIT_NETWORK_CONFLICT', 'transaction signature is already bound to another network');
        }
      }
      if (!existing) db.recordSubmittedTransaction(expectedSignature, body.owner, body.network, false);
      let signature: string;
      try {
        signature = await solana.submitTransaction(body.transactionBase64, body.network);
      } catch (error) {
        let transactionVisible: boolean | null = null;
        try {
          transactionVisible = await solana.transactionExists(expectedSignature, body.network);
        } catch {
          transactionVisible = null;
        }
        if (transactionVisible) {
          db.markSubmittedTransactionAuthoritative(expectedSignature, body.owner, body.network);
          return { signature: expectedSignature, network: body.network };
        }
        // A negative visibility check is not proof that an ambiguous send cannot land later.
        // Keep the provisional binding so receipt recovery can recognize the transaction if it appears.
        throw error;
      }
      if (signature !== expectedSignature) {
        db.clearProvisionalSubmittedTransaction(expectedSignature, body.owner, body.network);
        throw new HttpError(409, 'SUBMIT_SIGNATURE_MISMATCH', 'submitted transaction signature did not match the signed payload');
      }
      db.markSubmittedTransactionAuthoritative(expectedSignature, body.owner, body.network);
      return { signature, network: body.network };
    } finally {
      activeSubmissions.delete(expectedSignature);
    }
  });
}
