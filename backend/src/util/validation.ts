import { z } from 'zod';

export const base58Regex = /^[1-9A-HJ-NP-Za-km-z]{32,64}$/;
export const solanaAddressSchema = z.string().regex(base58Regex, 'expected a base58 Solana address');
export const signatureSchema = z.string().regex(/^[1-9A-HJ-NP-Za-km-z]{64,96}$/, 'expected a base58 transaction signature');
export const networkSchema = z.enum(['mainnet', 'devnet']);

export function shortAddress(address: string): string {
  return address.length <= 12 ? address : `${address.slice(0, 4)}…${address.slice(-4)}`;
}

export function chunk<T>(items: T[], size: number): T[][] {
  const out: T[][] = [];
  for (let index = 0; index < items.length; index += size) out.push(items.slice(index, index + size));
  return out;
}
