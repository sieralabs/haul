import type { FastifyInstance } from 'fastify';
import { z } from 'zod';
import type { CoinGeckoClient } from '../clients/coingecko.js';
import type { HaulDatabase } from '../db/database.js';
import { HttpError } from '../errors.js';
import { hideWalletOnlyInventoryState } from '../http/privacy.js';
import type { OptionalMatchingSession, RequireWalletSession } from '../http/session.js';
import type { GenesisService } from '../services/genesis.js';
import type { InventoryService } from '../services/inventory.js';
import type { SkrService } from '../services/skr.js';
import { networkSchema, solanaAddressSchema } from '../util/validation.js';

const mintListSchema = z.array(solanaAddressSchema).min(1).max(100);
const booleanQuerySchema = z.preprocess((value) => {
  if (value === 'true') return true;
  if (value === 'false') return false;
  return value;
}, z.boolean());

export function registerInventoryRoutes(app: FastifyInstance, deps: {
  inventory: InventoryService;
  coingecko: CoinGeckoClient;
  genesis: GenesisService;
  skr: SkrService;
  db: HaulDatabase;
  requireWalletSession: RequireWalletSession;
  optionalMatchingSession: OptionalMatchingSession;
}): void {
  const { inventory, coingecko, genesis, skr, db, requireWalletSession, optionalMatchingSession } = deps;

  app.get('/v1/inventory/:address', async (request) => {
    const params = z.object({ address: solanaAddressSchema }).parse(request.params);
    const query = z.object({ network: networkSchema.default('mainnet'), watch: booleanQuerySchema.default(false) }).parse(request.query);
    const result = await inventory.inventory(params.address, query.network, query.watch);
    return optionalMatchingSession(request, params.address, query.network) ? result : hideWalletOnlyInventoryState(result);
  });

  app.get('/v1/inventory/:address/snapshot', async (request) => {
    const params = z.object({ address: solanaAddressSchema }).parse(request.params);
    const query = z.object({ network: networkSchema.default('mainnet') }).parse(request.query);
    const snapshot = inventory.latestSnapshot(params.address, query.network);
    if (!snapshot) throw new HttpError(404, 'SNAPSHOT_NOT_FOUND', 'no cached inventory snapshot exists');
    return optionalMatchingSession(request, params.address, query.network) ? snapshot : hideWalletOnlyInventoryState(snapshot);
  });

  app.get('/v1/prices', async (request) => {
    const query = z.object({ mints: z.string().min(1) }).parse(request.query);
    const mints = mintListSchema.parse(query.mints.split(',').map((mint) => mint.trim()).filter(Boolean));
    const prices = await coingecko.tokenPrices(mints);
    return {
      network: 'solana',
      attribution: 'Data by CoinGecko API',
      prices: Object.fromEntries([...prices.entries()].map(([mint, price]) => [mint, price])),
      fetchedAt: new Date().toISOString(),
    };
  });

  app.post('/v1/pins', async (request) => {
    const body = z.object({
      walletAddress: solanaAddressSchema,
      mint: solanaAddressSchema,
      pinned: z.boolean(),
    }).parse(request.body);
    requireWalletSession(request, body.walletAddress);
    db.setPin(body.walletAddress, body.mint, body.pinned);
    return { walletAddress: body.walletAddress, mint: body.mint, pinned: body.pinned };
  });

  app.get('/v1/genesis/:address', async (request) => {
    const params = z.object({ address: solanaAddressSchema }).parse(request.params);
    return genesis.lane(params.address);
  });

  app.get('/v1/skr/:address', async (request) => {
    const params = z.object({ address: solanaAddressSchema }).parse(request.params);
    return skr.panel(params.address);
  });
}
