import type { FastifyInstance } from 'fastify';
import { z } from 'zod';
import type { SiwsService } from '../services/siws.js';
import { networkSchema, solanaAddressSchema } from '../util/validation.js';

export function registerSiwsRoutes(app: FastifyInstance, siws: SiwsService): void {
  app.post('/v1/siws/nonce', async (request) => {
    const body = z.object({ walletAddress: solanaAddressSchema, network: networkSchema.default('mainnet') }).parse(request.body);
    return siws.issueNonce(body.walletAddress, body.network);
  });

  app.post('/v1/siws/verify', async (request) => {
    const body = z.object({
      nonce: z.string().min(12),
      walletAddress: solanaAddressSchema,
      signedMessageBase64: z.string().optional(),
      signatureBase64: z.string().min(16),
    }).parse(request.body);
    return siws.verify(body);
  });
}
