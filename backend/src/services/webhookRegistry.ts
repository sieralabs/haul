import type { AppConfig } from '../config.js';
import type { HaulDatabase } from '../db/database.js';
import { HttpError } from '../errors.js';
import type { Network } from '../types.js';

function isRecord(value: unknown): value is Record<string, unknown> {
  return typeof value === 'object' && value !== null && !Array.isArray(value);
}

function webhookId(payload: unknown): string | null {
  if (!isRecord(payload)) return null;
  const id = payload.webhookID ?? payload.id ?? payload.webhook_id;
  return typeof id === 'string' && id.length > 0 ? id : null;
}

export class HeliusWebhookRegistry {
  private syncs = new Map<Network, Promise<void>>();

  constructor(private config: AppConfig, private db: HaulDatabase) {}

  get enabled(): boolean {
    return Boolean(this.config.HELIUS_WEBHOOK_PUBLIC_URL && this.config.HELIUS_WEBHOOK_AUTH_HEADER);
  }

  subscribe(walletAddress: string, network: Network): { subscribed: boolean; registration: 'enabled' | 'disabled' } {
    this.db.subscribeWebhookWallet(walletAddress, network);
    if (this.enabled) void this.sync(network).catch(() => undefined);
    return { subscribed: true, registration: this.enabled ? 'enabled' : 'disabled' };
  }

  async sync(network: Network): Promise<void> {
    const existing = this.syncs.get(network);
    if (existing) return existing;
    const sync = this.performSync(network).finally(() => this.syncs.delete(network));
    this.syncs.set(network, sync);
    return sync;
  }

  private async request(method: string, path: string, body?: unknown): Promise<unknown> {
    const controller = new AbortController();
    const timeout = setTimeout(() => controller.abort(), this.config.API_TIMEOUT_MS);
    try {
      const base = this.config.HELIUS_BASE_URL.replace(/\/$/, '');
      const response = await fetch(`${base}${path}${path.includes('?') ? '&' : '?'}api-key=${encodeURIComponent(this.config.HELIUS_API_KEY)}`, {
        method,
        headers: body === undefined ? { accept: 'application/json' } : { accept: 'application/json', 'content-type': 'application/json' },
        body: body === undefined ? undefined : JSON.stringify(body),
        signal: controller.signal,
      });
      if (!response.ok) throw new HttpError(response.status === 429 ? 429 : 502, 'HELIUS_WEBHOOK_UPSTREAM_ERROR', `Helius webhook request failed with status ${response.status}`, { upstreamStatus: response.status });
      const text = await response.text();
      return text ? JSON.parse(text) : null;
    } finally {
      clearTimeout(timeout);
    }
  }

  private payload(network: Network, addresses: string[]): Record<string, unknown> {
    return {
      webhookURL: this.config.HELIUS_WEBHOOK_PUBLIC_URL,
      transactionTypes: [],
      accountAddresses: addresses,
      webhookType: network === 'devnet' ? 'enhancedDevnet' : 'enhanced',
      authHeader: this.config.HELIUS_WEBHOOK_AUTH_HEADER,
      encoding: 'json',
      txnStatus: 'success',
    };
  }

  private async createWebhook(network: Network, desired: Record<string, unknown>): Promise<void> {
    const created = await this.request('POST', '/v0/webhooks', desired);
    const id = webhookId(created);
    if (!id) throw new HttpError(502, 'HELIUS_WEBHOOK_CREATE_FAILED', 'Helius did not return a webhook id');
    this.db.saveWebhookId(network, id);
  }

  private async performSync(network: Network): Promise<void> {
    if (!this.enabled) return;
    const addresses = this.db.webhookWallets(network, this.config.HELIUS_WEBHOOK_MAX_ADDRESSES);
    if (addresses.length === 0) return;
    const desired = this.payload(network, addresses);
    let id = this.db.webhookId(network);
    if (!id) {
      const existing = await this.request('GET', '/v0/webhooks');
      const rows = Array.isArray(existing) ? existing : [];
      const match = rows.find((row) => isRecord(row) && row.webhookURL === this.config.HELIUS_WEBHOOK_PUBLIC_URL && row.webhookType === desired.webhookType);
      id = webhookId(match);
      if (id) this.db.saveWebhookId(network, id);
    }
    if (!id) {
      await this.createWebhook(network, desired);
      return;
    }
    let current: unknown;
    try {
      current = await this.request('GET', `/v0/webhooks/${encodeURIComponent(id)}`);
    } catch (error) {
      const upstreamStatus = error instanceof HttpError && isRecord(error.details) ? error.details.upstreamStatus : null;
      if (upstreamStatus !== 404) throw error;
      await this.createWebhook(network, desired);
      return;
    }
    const currentAddresses = isRecord(current) && Array.isArray(current.accountAddresses) ? current.accountAddresses.map(String).sort() : [];
    const desiredAddresses = [...addresses].sort();
    const unchanged = currentAddresses.length === desiredAddresses.length && currentAddresses.every((address, index) => address === desiredAddresses[index])
      && isRecord(current) && current.webhookURL === this.config.HELIUS_WEBHOOK_PUBLIC_URL && current.webhookType === desired.webhookType;
    if (!unchanged) await this.request('PUT', `/v0/webhooks/${encodeURIComponent(id)}`, desired);
  }
}
