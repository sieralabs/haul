import type { FastifyInstance } from 'fastify';
import { z } from 'zod';
import { HttpError } from '../errors.js';
import type { OptionalMatchingSession, RequireWalletSession } from '../http/session.js';
import type { ActionService } from '../services/actions.js';
import { networkSchema, signatureSchema, solanaAddressSchema } from '../util/validation.js';

export function registerReceiptRoutes(app: FastifyInstance, deps: {
  actions: ActionService;
  requireWalletSession: RequireWalletSession;
  optionalMatchingSession: OptionalMatchingSession;
}): void {
  const { actions, requireWalletSession, optionalMatchingSession } = deps;

  app.post('/v1/receipts', async (request) => {
    const body = z.object({
      signature: signatureSchema,
      owner: solanaAddressSchema,
      network: networkSchema.default('mainnet'),
      action: z.enum(['burn-close', 'sell']).default('burn-close'),
      accountsClosed: z.array(solanaAddressSchema).default([]),
      retainedHoldings: z.array(solanaAddressSchema).default([]),
      grossReclaimLamports: z.number().int().nonnegative().optional(),
    }).parse(request.body);
    requireWalletSession(request, body.owner, body.network);
    const receipt = await actions.recordReceipt(body);
    return { ...receipt, detailsRedacted: false };
  });

  app.get('/v1/receipts/:signature', async (request) => {
    const params = z.object({ signature: signatureSchema }).parse(request.params);
    z.object({ owner: solanaAddressSchema.optional(), network: networkSchema.default('mainnet').optional() }).parse(request.query);
    const stored = actions.getReceipt(params.signature);
    if (!stored) throw new HttpError(404, 'RECEIPT_NOT_FOUND', 'receipt is not recorded');
    if (optionalMatchingSession(request, stored.walletAddress, stored.network)) {
      const receipt = await actions.refreshReceipt(params.signature);
      return { ...receipt, detailsRedacted: false };
    }
    return { ...stored, accountsClosed: [], retainedHoldings: [], grossReclaimLamports: null, detailsRedacted: true };
  });
}
