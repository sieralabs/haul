import { createHash, randomBytes } from 'node:crypto';
import bs58 from 'bs58';
import nacl from 'tweetnacl';
import type { AppConfig } from '../config.js';
import { HaulDatabase } from '../db/database.js';
import { HttpError } from '../errors.js';

function encode(bytes: Uint8Array): string {
  return Buffer.from(bytes).toString('base64');
}

function decodeBase64(value: string, label: string): Uint8Array {
  try {
    return new Uint8Array(Buffer.from(value, 'base64'));
  } catch {
    throw new HttpError(400, 'INVALID_BASE64', `${label} must be base64`);
  }
}

export class SiwsService {
  constructor(private config: AppConfig, private db: HaulDatabase) {}

  issueNonce(walletAddress: string, network: 'mainnet' | 'devnet' = 'mainnet') {
    const nonce = randomBytes(24).toString('hex');
    const issuedAt = new Date().toISOString();
    const expiresAt = Date.now() + 10 * 60 * 1000;
    const message = [
      `${this.config.SIWS_DOMAIN} wants you to sign in with your Solana account:`,
      walletAddress,
      '',
      'Haul wallet verification',
      '',
      `URI: https://${this.config.SIWS_DOMAIN}`,
      'Version: 1',
      `Chain: solana:${network}`,
      `Nonce: ${nonce}`,
      `Issued At: ${issuedAt}`,
      `Expiration Time: ${new Date(expiresAt).toISOString()}`,
    ].join('\n');
    this.db.storeNonce(nonce, walletAddress, this.config.SIWS_DOMAIN, message, expiresAt);
    return {
      nonce,
      domain: this.config.SIWS_DOMAIN,
      walletAddress,
      message,
      messageBase64: encode(new TextEncoder().encode(message)),
      issuedAt,
      expiresAt: new Date(expiresAt).toISOString(),
    };
  }

  verify(input: { nonce: string; walletAddress: string; signedMessageBase64?: string; signatureBase64: string }) {
    const stored = this.db.consumeNonce(input.nonce);
    if (!stored) throw new HttpError(401, 'INVALID_NONCE', 'nonce is unknown or already used');
    if (stored.expiresAt < Date.now()) throw new HttpError(401, 'EXPIRED_NONCE', 'nonce expired');
    if (stored.walletAddress !== input.walletAddress) throw new HttpError(401, 'WALLET_MISMATCH', 'signed wallet does not match nonce wallet');
    const signedMessage = input.signedMessageBase64
      ? new TextDecoder().decode(decodeBase64(input.signedMessageBase64, 'signedMessageBase64'))
      : stored.message;
    const lines = signedMessage.split('\n').map((line) => line.trim());
    const exactDomain = lines[0] === `${stored.domain} wants you to sign in with your Solana account:`;
    const exactUri = lines.includes(`URI: https://${stored.domain}`);
    const exactNonce = lines.includes(`Nonce: ${input.nonce}`);
    if (!exactDomain || !exactUri || !exactNonce) {
      throw new HttpError(401, 'SIWS_MESSAGE_MISMATCH', 'signed message does not exactly bind the issued domain, URI, and nonce');
    }
    const chainMatch = /^Chain(?: ID)?:\s*(?:solana:)?(mainnet|devnet|testnet)\s*$/im.exec(signedMessage);
    const expectedNetwork = stored.message.includes('Chain: solana:devnet') ? 'devnet' : 'mainnet';
    if (!chainMatch || chainMatch[1] !== expectedNetwork) {
      throw new HttpError(401, 'SIWS_CHAIN_MISMATCH', 'signed message chain does not match the issued network');
    }
    const signature = decodeBase64(input.signatureBase64, 'signatureBase64');
    const publicKey = bs58.decode(input.walletAddress);
    if (signature.length !== 64 || publicKey.length !== 32) {
      throw new HttpError(401, 'INVALID_SIGNATURE', 'SIWS signature or wallet key has an invalid length');
    }
    const valid = nacl.sign.detached.verify(new TextEncoder().encode(signedMessage), signature, publicKey);
    if (!valid) throw new HttpError(401, 'INVALID_SIGNATURE', 'SIWS signature verification failed');
    const sessionToken = randomBytes(32).toString('base64url');
    const tokenHash = createHash('sha256').update(sessionToken).digest('hex');
    const sessionExpiresAt = Date.now() + 12 * 60 * 60 * 1000;
    const network = expectedNetwork;
    this.db.createSession(tokenHash, input.walletAddress, network, sessionExpiresAt);
    return {
      verified: true,
      walletAddress: input.walletAddress,
      domain: stored.domain,
      sessionToken,
      sessionExpiresAt: new Date(sessionExpiresAt).toISOString(),
    };
  }
}
