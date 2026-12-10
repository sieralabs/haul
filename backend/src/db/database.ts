import Database from 'better-sqlite3';
import { mkdirSync } from 'node:fs';
import { dirname } from 'node:path';
import type { InboundEvent, Network, ReceiptRecord } from '../types.js';

export class HaulDatabase {
  readonly db: Database.Database;

  constructor(path: string) {
    if (path !== ':memory:') mkdirSync(dirname(path), { recursive: true });
    this.db = new Database(path);
    this.db.pragma('journal_mode = WAL');
    this.db.pragma('foreign_keys = ON');
    this.migrate();
  }

  migrate(): void {
    this.db.exec(`
      CREATE TABLE IF NOT EXISTS inbound_events (
        id INTEGER PRIMARY KEY AUTOINCREMENT,
        wallet_address TEXT NOT NULL,
        network TEXT NOT NULL DEFAULT 'mainnet',
        signature TEXT NOT NULL,
        instruction_index INTEGER NOT NULL,
        token_account TEXT NOT NULL,
        mint TEXT NOT NULL,
        amount_raw TEXT NOT NULL,
        decimals INTEGER,
        program_id TEXT,
        source TEXT,
        block_time INTEGER,
        ingestion_source TEXT NOT NULL,
        created_at TEXT NOT NULL DEFAULT (strftime('%Y-%m-%dT%H:%M:%fZ','now')),
        UNIQUE(signature, instruction_index, token_account)
      );
      CREATE INDEX IF NOT EXISTS idx_inbound_wallet_time ON inbound_events(wallet_address, block_time DESC);

      CREATE TABLE IF NOT EXISTS inventory_snapshots (
        id INTEGER PRIMARY KEY AUTOINCREMENT,
        wallet_address TEXT NOT NULL,
        network TEXT NOT NULL,
        payload_json TEXT NOT NULL,
        created_at TEXT NOT NULL DEFAULT (strftime('%Y-%m-%dT%H:%M:%fZ','now'))
      );
      CREATE INDEX IF NOT EXISTS idx_inventory_wallet_time ON inventory_snapshots(wallet_address, created_at DESC);

      CREATE TABLE IF NOT EXISTS receipts (
        signature TEXT PRIMARY KEY,
        wallet_address TEXT NOT NULL,
        network TEXT NOT NULL,
        action TEXT NOT NULL,
        fee_lamports INTEGER,
        gross_reclaim_lamports INTEGER,
        confirmed_net_lamports INTEGER,
        accounts_closed_json TEXT NOT NULL,
        retained_holdings_json TEXT NOT NULL,
        status TEXT NOT NULL,
        created_at TEXT NOT NULL DEFAULT (strftime('%Y-%m-%dT%H:%M:%fZ','now')),
        confirmed_at TEXT
      );

      CREATE TABLE IF NOT EXISTS pins (
        wallet_address TEXT NOT NULL,
        mint TEXT NOT NULL,
        created_at TEXT NOT NULL DEFAULT (strftime('%Y-%m-%dT%H:%M:%fZ','now')),
        PRIMARY KEY(wallet_address, mint)
      );

      CREATE TABLE IF NOT EXISTS siws_nonces (
        nonce TEXT PRIMARY KEY,
        wallet_address TEXT NOT NULL,
        domain TEXT NOT NULL,
        message TEXT NOT NULL,
        expires_at INTEGER NOT NULL,
        used_at INTEGER,
        created_at TEXT NOT NULL DEFAULT (strftime('%Y-%m-%dT%H:%M:%fZ','now'))
      );

      CREATE TABLE IF NOT EXISTS siws_sessions (
        token_hash TEXT PRIMARY KEY,
        wallet_address TEXT NOT NULL,
        network TEXT NOT NULL,
        expires_at INTEGER NOT NULL,
        created_at TEXT NOT NULL DEFAULT (strftime('%Y-%m-%dT%H:%M:%fZ','now'))
      );
      CREATE INDEX IF NOT EXISTS idx_siws_sessions_wallet ON siws_sessions(wallet_address, expires_at);

      CREATE TABLE IF NOT EXISTS submitted_transactions (
        signature TEXT PRIMARY KEY,
        wallet_address TEXT NOT NULL,
        network TEXT NOT NULL,
        authoritative INTEGER NOT NULL DEFAULT 1,
        created_at TEXT NOT NULL DEFAULT (strftime('%Y-%m-%dT%H:%M:%fZ','now'))
      );

      CREATE TABLE IF NOT EXISTS webhook_events (
        event_key TEXT PRIMARY KEY,
        payload_json TEXT NOT NULL,
        processed_at TEXT NOT NULL DEFAULT (strftime('%Y-%m-%dT%H:%M:%fZ','now'))
      );

      CREATE TABLE IF NOT EXISTS webhook_subscriptions (
        wallet_address TEXT NOT NULL,
        network TEXT NOT NULL,
        created_at TEXT NOT NULL DEFAULT (strftime('%Y-%m-%dT%H:%M:%fZ','now')),
        last_seen_at TEXT NOT NULL DEFAULT (strftime('%Y-%m-%dT%H:%M:%fZ','now')),
        PRIMARY KEY(wallet_address, network)
      );

      CREATE TABLE IF NOT EXISTS webhook_registry (
        network TEXT PRIMARY KEY,
        webhook_id TEXT NOT NULL,
        updated_at TEXT NOT NULL DEFAULT (strftime('%Y-%m-%dT%H:%M:%fZ','now'))
      );
    `);
    const inboundColumns = this.db.prepare('PRAGMA table_info(inbound_events)').all() as Array<Record<string, unknown>>;
    if (!inboundColumns.some((column) => column.name === 'network')) {
      this.db.exec("ALTER TABLE inbound_events ADD COLUMN network TEXT NOT NULL DEFAULT 'mainnet'");
    }
    const columns = this.db.prepare('PRAGMA table_info(submitted_transactions)').all() as Array<Record<string, unknown>>;
    if (!columns.some((column) => column.name === 'authoritative')) {
      this.db.exec('ALTER TABLE submitted_transactions ADD COLUMN authoritative INTEGER NOT NULL DEFAULT 1');
    }
  }

  insertWebhookEventIfAbsent(eventKey: string, payload: unknown): boolean {
    const result = this.db.prepare('INSERT OR IGNORE INTO webhook_events(event_key, payload_json) VALUES (?, ?)')
      .run(eventKey, JSON.stringify(payload));
    this.db.prepare(`
      DELETE FROM webhook_events
      WHERE rowid NOT IN (SELECT rowid FROM webhook_events ORDER BY rowid DESC LIMIT 10000)
    `).run();
    return result.changes === 1;
  }

  upsertInboundEvent(event: Omit<InboundEvent, 'createdAt' | 'network'>, network: Network = 'mainnet'): void {
    const tx = this.db.transaction(() => {
      this.db.prepare(`
        INSERT INTO inbound_events (
          wallet_address, network, signature, instruction_index, token_account, mint, amount_raw,
          decimals, program_id, source, block_time, ingestion_source
        ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
        ON CONFLICT(signature, instruction_index, token_account) DO UPDATE SET
          wallet_address = excluded.wallet_address,
          mint = excluded.mint,
          amount_raw = excluded.amount_raw,
          decimals = excluded.decimals,
          program_id = excluded.program_id,
          source = excluded.source,
          block_time = excluded.block_time,
          ingestion_source = excluded.ingestion_source
      `).run(
        event.walletAddress,
        network,
        event.signature,
        event.instructionIndex,
        event.tokenAccount,
        event.mint,
        event.amountRaw,
        event.decimals,
        event.programId,
        event.source,
        event.blockTime,
        event.ingestionSource,
      );
      this.db.prepare(`
        DELETE FROM inbound_events
        WHERE wallet_address = ? AND network = ? AND id NOT IN (
          SELECT id FROM inbound_events WHERE wallet_address = ? AND network = ?
          ORDER BY COALESCE(block_time, 0) DESC, id DESC LIMIT 200
        )
      `).run(event.walletAddress, network, event.walletAddress, network);
      this.db.prepare(`
        DELETE FROM inbound_events
        WHERE id NOT IN (SELECT id FROM inbound_events ORDER BY id DESC LIMIT 5000)
      `).run();
    });
    tx();
  }

  listInboundEvents(walletAddress: string, limit = 100, network: Network = 'mainnet'): InboundEvent[] {
    const rows = this.db.prepare(`
      SELECT * FROM inbound_events WHERE wallet_address = ? AND network = ? ORDER BY COALESCE(block_time, 0) DESC, id DESC LIMIT ?
    `).all(walletAddress, network, limit) as Record<string, unknown>[];
    return rows.map((row) => ({
      walletAddress: String(row.wallet_address),
      network: String(row.network) as Network,
      signature: String(row.signature),
      instructionIndex: Number(row.instruction_index),
      tokenAccount: String(row.token_account),
      mint: String(row.mint),
      amountRaw: String(row.amount_raw),
      decimals: row.decimals === null ? null : Number(row.decimals),
      programId: row.program_id === null ? null : String(row.program_id),
      source: row.source === null ? null : String(row.source),
      blockTime: row.block_time === null ? null : Number(row.block_time),
      ingestionSource: String(row.ingestion_source) as InboundEvent['ingestionSource'],
      createdAt: String(row.created_at),
    }));
  }

  saveInventorySnapshot(walletAddress: string, network: Network, payload: unknown): void {
    const serialized = JSON.stringify(payload);
    if (Buffer.byteLength(serialized, 'utf8') > 256 * 1024) return;
    const tx = this.db.transaction(() => {
      this.db.prepare('DELETE FROM inventory_snapshots WHERE wallet_address = ? AND network = ?').run(walletAddress, network);
      this.db.prepare('INSERT INTO inventory_snapshots(wallet_address, network, payload_json) VALUES (?, ?, ?)')
        .run(walletAddress, network, serialized);
      this.db.prepare(`
        DELETE FROM inventory_snapshots
        WHERE id NOT IN (SELECT id FROM inventory_snapshots ORDER BY id DESC LIMIT 100)
      `).run();
    });
    tx();
  }

  latestInventorySnapshot(walletAddress: string, network: Network): unknown | null {
    const row = this.db.prepare(`
      SELECT payload_json FROM inventory_snapshots WHERE wallet_address = ? AND network = ? ORDER BY id DESC LIMIT 1
    `).get(walletAddress, network) as { payload_json?: string } | undefined;
    return row?.payload_json ? JSON.parse(row.payload_json) : null;
  }

  pinsFor(walletAddress: string): Set<string> {
    const rows = this.db.prepare('SELECT mint FROM pins WHERE wallet_address = ?').all(walletAddress) as { mint: string }[];
    return new Set(rows.map((row) => row.mint));
  }

  setPin(walletAddress: string, mint: string, pinned: boolean): void {
    if (pinned) this.db.prepare('INSERT OR IGNORE INTO pins(wallet_address, mint) VALUES (?, ?)').run(walletAddress, mint);
    else this.db.prepare('DELETE FROM pins WHERE wallet_address = ? AND mint = ?').run(walletAddress, mint);
  }

  recordSubmittedTransaction(signature: string, walletAddress: string, network: Network, authoritative = false): void {
    this.db.prepare('INSERT OR IGNORE INTO submitted_transactions(signature, wallet_address, network, authoritative) VALUES (?, ?, ?, ?)')
      .run(signature, walletAddress, network, authoritative ? 1 : 0);
  }

  rebindProvisionalSubmittedTransaction(signature: string, walletAddress: string, network: Network): boolean {
    const result = this.db.prepare('UPDATE submitted_transactions SET network = ?, authoritative = 0 WHERE signature = ? AND wallet_address = ? AND authoritative = 0')
      .run(network, signature, walletAddress);
    return result.changes === 1;
  }

  markSubmittedTransactionAuthoritative(signature: string, walletAddress: string, network: Network): void {
    this.db.prepare('UPDATE submitted_transactions SET authoritative = 1 WHERE signature = ? AND wallet_address = ? AND network = ?')
      .run(signature, walletAddress, network);
  }

  clearProvisionalSubmittedTransaction(signature: string, walletAddress: string, network: Network): void {
    this.db.prepare('DELETE FROM submitted_transactions WHERE signature = ? AND wallet_address = ? AND network = ? AND authoritative = 0')
      .run(signature, walletAddress, network);
  }

  submittedTransaction(signature: string): { walletAddress: string; network: Network; authoritative: boolean } | null {
    const row = this.db.prepare('SELECT wallet_address, network, authoritative FROM submitted_transactions WHERE signature = ?').get(signature) as Record<string, unknown> | undefined;
    return row ? { walletAddress: String(row.wallet_address), network: String(row.network) as Network, authoritative: Number(row.authoritative) === 1 } : null;
  }

  createSession(tokenHash: string, walletAddress: string, network: Network, expiresAt: number): void {
    this.db.prepare('DELETE FROM siws_sessions WHERE expires_at < ?').run(Date.now());
    this.db.prepare('INSERT INTO siws_sessions(token_hash, wallet_address, network, expires_at) VALUES (?, ?, ?, ?)')
      .run(tokenHash, walletAddress, network, expiresAt);
  }

  sessionFor(tokenHash: string): { walletAddress: string; network: Network; expiresAt: number } | null {
    const row = this.db.prepare('SELECT wallet_address, network, expires_at FROM siws_sessions WHERE token_hash = ?').get(tokenHash) as Record<string, unknown> | undefined;
    if (!row) return null;
    const expiresAt = Number(row.expires_at);
    if (expiresAt < Date.now()) {
      this.db.prepare('DELETE FROM siws_sessions WHERE token_hash = ?').run(tokenHash);
      return null;
    }
    return { walletAddress: String(row.wallet_address), network: String(row.network) as Network, expiresAt };
  }

  storeNonce(nonce: string, walletAddress: string, domain: string, message: string, expiresAt: number): void {
    this.db.prepare('DELETE FROM siws_nonces WHERE expires_at < ? OR used_at IS NOT NULL').run(Date.now());
    this.db.prepare('INSERT INTO siws_nonces(nonce, wallet_address, domain, message, expires_at) VALUES (?, ?, ?, ?, ?)')
      .run(nonce, walletAddress, domain, message, expiresAt);
  }

  consumeNonce(nonce: string): { walletAddress: string; domain: string; message: string; expiresAt: number } | null {
    const tx = this.db.transaction(() => {
      const row = this.db.prepare('SELECT * FROM siws_nonces WHERE nonce = ? AND used_at IS NULL').get(nonce) as Record<string, unknown> | undefined;
      if (!row) return null;
      this.db.prepare('UPDATE siws_nonces SET used_at = ? WHERE nonce = ?').run(Date.now(), nonce);
      return {
        walletAddress: String(row.wallet_address),
        domain: String(row.domain),
        message: String(row.message),
        expiresAt: Number(row.expires_at),
      };
    });
    return tx();
  }

  insertReceiptIfAbsent(receipt: Omit<ReceiptRecord, 'createdAt' | 'confirmedNetSol' | 'explorerUrl'> & { confirmedAt?: string | null }): boolean {
    const result = this.db.prepare(`
      INSERT OR IGNORE INTO receipts(signature, wallet_address, network, action, fee_lamports, gross_reclaim_lamports, confirmed_net_lamports, accounts_closed_json, retained_holdings_json, status, confirmed_at)
      VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
    `).run(
      receipt.signature,
      receipt.walletAddress,
      receipt.network,
      receipt.action,
      receipt.feeLamports,
      receipt.grossReclaimLamports,
      receipt.confirmedNetLamports,
      JSON.stringify(receipt.accountsClosed),
      JSON.stringify(receipt.retainedHoldings),
      receipt.status,
      receipt.confirmedAt ?? null,
    );
    return result.changes === 1;
  }

  upsertReceipt(receipt: Omit<ReceiptRecord, 'createdAt' | 'confirmedNetSol' | 'explorerUrl'> & { confirmedAt?: string | null }): void {
    this.db.prepare(`
      INSERT INTO receipts(signature, wallet_address, network, action, fee_lamports, gross_reclaim_lamports, confirmed_net_lamports, accounts_closed_json, retained_holdings_json, status, confirmed_at)
      VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
      ON CONFLICT(signature) DO UPDATE SET
        fee_lamports = excluded.fee_lamports,
        gross_reclaim_lamports = excluded.gross_reclaim_lamports,
        confirmed_net_lamports = excluded.confirmed_net_lamports,
        accounts_closed_json = excluded.accounts_closed_json,
        retained_holdings_json = excluded.retained_holdings_json,
        status = excluded.status,
        confirmed_at = excluded.confirmed_at
    `).run(
      receipt.signature,
      receipt.walletAddress,
      receipt.network,
      receipt.action,
      receipt.feeLamports,
      receipt.grossReclaimLamports,
      receipt.confirmedNetLamports,
      JSON.stringify(receipt.accountsClosed),
      JSON.stringify(receipt.retainedHoldings),
      receipt.status,
      receipt.confirmedAt ?? null,
    );
  }

  getReceipt(signature: string): ReceiptRecord | null {
    const row = this.db.prepare('SELECT * FROM receipts WHERE signature = ?').get(signature) as Record<string, unknown> | undefined;
    if (!row) return null;
    const net = row.confirmed_net_lamports === null ? null : Number(row.confirmed_net_lamports);
    return {
      signature: String(row.signature),
      walletAddress: String(row.wallet_address),
      network: String(row.network) as Network,
      action: String(row.action),
      feeLamports: row.fee_lamports === null ? null : Number(row.fee_lamports),
      grossReclaimLamports: row.gross_reclaim_lamports === null ? null : Number(row.gross_reclaim_lamports),
      confirmedNetLamports: net,
      confirmedNetSol: net === null ? null : net / 1_000_000_000,
      accountsClosed: JSON.parse(String(row.accounts_closed_json)),
      retainedHoldings: JSON.parse(String(row.retained_holdings_json)),
      status: String(row.status) as ReceiptRecord['status'],
      explorerUrl: `https://explorer.solana.com/tx/${String(row.signature)}${String(row.network) === 'devnet' ? '?cluster=devnet' : ''}`,
      createdAt: String(row.created_at),
      confirmedAt: row.confirmed_at === null ? null : String(row.confirmed_at),
    };
  }

  subscribeWebhookWallet(walletAddress: string, network: Network): void {
    this.db.prepare(`
      INSERT INTO webhook_subscriptions(wallet_address, network) VALUES (?, ?)
      ON CONFLICT(wallet_address, network) DO UPDATE SET last_seen_at = strftime('%Y-%m-%dT%H:%M:%fZ','now')
    `).run(walletAddress, network);
    this.db.prepare(`
      DELETE FROM webhook_subscriptions
      WHERE network = ? AND wallet_address NOT IN (
        SELECT wallet_address FROM webhook_subscriptions WHERE network = ?
        ORDER BY last_seen_at DESC LIMIT 1000
      )
    `).run(network, network);
  }

  webhookWallets(network: Network, limit = 1000): string[] {
    const rows = this.db.prepare('SELECT wallet_address FROM webhook_subscriptions WHERE network = ? ORDER BY last_seen_at DESC LIMIT ?')
      .all(network, limit) as Array<{ wallet_address: string }>;
    return rows.map((row) => row.wallet_address);
  }

  webhookId(network: Network): string | null {
    const row = this.db.prepare('SELECT webhook_id FROM webhook_registry WHERE network = ?').get(network) as { webhook_id?: string } | undefined;
    return row?.webhook_id ?? null;
  }

  saveWebhookId(network: Network, webhookId: string): void {
    this.db.prepare(`
      INSERT INTO webhook_registry(network, webhook_id, updated_at) VALUES (?, ?, strftime('%Y-%m-%dT%H:%M:%fZ','now'))
      ON CONFLICT(network) DO UPDATE SET webhook_id = excluded.webhook_id, updated_at = excluded.updated_at
    `).run(network, webhookId);
  }

  close(): void {
    this.db.close();
  }
}
