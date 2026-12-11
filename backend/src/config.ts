import dotenv from 'dotenv';
import { z } from 'zod';

dotenv.config();

const configSchema = z.object({
  HOST: z.string().default('0.0.0.0'),
  PORT: z.coerce.number().int().positive().default(3013),
  NODE_ENV: z.enum(['development', 'test', 'production']).default('development'),
  COINGECKO_BASE_URL: z.url().default('https://pro-api.coingecko.com/api/v3'),
  COINGECKO_API_KEY: z.string().min(1),
  COINGECKO_API_PLAN: z.string().default('pro'),
  HELIUS_BASE_URL: z.url().default('https://mainnet.helius-rpc.com'),
  HELIUS_API_KEY: z.string().min(1),
  SOLANA_RPC_URL: z.url().default('https://api.mainnet-beta.solana.com'),
  SOLANA_DEVNET_RPC_URL: z.url().default('https://api.devnet.solana.com'),
  SIWS_DOMAIN: z.string().min(1).default('haul.sieralabs.com'),
  DATABASE_PATH: z.string().default('./data/haul.db'),
  HELIUS_WEBHOOK_AUTH_HEADER: z.string().optional().transform((value) => value?.trim() || undefined),
  HELIUS_WEBHOOK_PUBLIC_URL: z.url().optional().transform((value) => value?.trim() || undefined),
  HELIUS_WEBHOOK_MAX_ADDRESSES: z.coerce.number().int().positive().max(100_000).default(1_000),
  TRUST_PROXY_CIDRS: z.string().default('127.0.0.1,::1,172.18.0.0/16'),
  API_TIMEOUT_MS: z.coerce.number().int().positive().default(12_000),
  API_MAX_LIMIT: z.coerce.number().int().positive().max(500).default(100),
  COINGECKO_DAILY_BUDGET: z.coerce.number().int().positive().default(1_500),
});

export type AppConfig = z.infer<typeof configSchema>;

export function loadConfig(env: NodeJS.ProcessEnv = process.env): AppConfig {
  const config = configSchema.parse(env);
  for (const [name, value] of Object.entries({
    COINGECKO_BASE_URL: config.COINGECKO_BASE_URL,
    HELIUS_BASE_URL: config.HELIUS_BASE_URL,
    SOLANA_RPC_URL: config.SOLANA_RPC_URL,
    SOLANA_DEVNET_RPC_URL: config.SOLANA_DEVNET_RPC_URL,
  })) {
    if (!value.startsWith('https://')) throw new Error(`${name} must use HTTPS before API keys or wallet data are sent`);
  }
  if (config.HELIUS_WEBHOOK_PUBLIC_URL && !config.HELIUS_WEBHOOK_PUBLIC_URL.startsWith('https://')) {
    throw new Error('HELIUS_WEBHOOK_PUBLIC_URL must use HTTPS before wallet subscriptions are registered');
  }
  const placeholders = new Set(['replace-me', 'change-me', 'changeme', 'example', 'placeholder', 'use-a-random-secret']);
  if (config.HELIUS_WEBHOOK_AUTH_HEADER && placeholders.has(config.HELIUS_WEBHOOK_AUTH_HEADER.toLowerCase())) {
    throw new Error('HELIUS_WEBHOOK_AUTH_HEADER is a placeholder; use a random secret or leave it empty to disable ingestion');
  }
  return config;
}
