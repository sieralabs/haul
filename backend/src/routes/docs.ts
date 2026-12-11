import fs from 'node:fs';
import path from 'node:path';
import { fileURLToPath } from 'node:url';
import type { FastifyInstance, FastifyReply, FastifyRequest } from 'fastify';

const CONTENT_TYPES: Record<string, string> = {
  '.html': 'text/html; charset=utf-8',
  '.css': 'text/css; charset=utf-8',
  '.js': 'application/javascript; charset=utf-8',
  '.json': 'application/json; charset=utf-8',
  '.svg': 'image/svg+xml',
  '.png': 'image/png',
  '.jpg': 'image/jpeg',
  '.jpeg': 'image/jpeg',
  '.webp': 'image/webp',
  '.ico': 'image/x-icon',
  '.mp4': 'video/mp4',
  '.webm': 'video/webm',
};

const DOCS_ROOT = path.resolve(path.dirname(fileURLToPath(import.meta.url)), '../../../docs');

function safeResolveDocFile(relativePath: string): string | null {
  const clean = relativePath.replace(/^\/+/, '');
  if (!clean || clean.includes('\0')) return null;
  const resolved = path.resolve(DOCS_ROOT, clean);
  if (!resolved.startsWith(DOCS_ROOT + path.sep)) return null;
  try {
    return fs.statSync(resolved).isFile() ? resolved : null;
  } catch {
    return null;
  }
}

function sendDocFile(reply: FastifyReply, relativePath: string, request?: FastifyRequest) {
  const filePath = safeResolveDocFile(relativePath);
  if (!filePath) {
    return reply.status(404).send({ error: { code: 'NOT_FOUND', message: 'page or asset not found' } });
  }
  const ext = path.extname(filePath).toLowerCase();
  const ctype = CONTENT_TYPES[ext] ?? 'application/octet-stream';
  const body = fs.readFileSync(filePath);
  const rangeHeader = request?.headers.range;
  if (rangeHeader && (ext === '.mp4' || ext === '.webm')) {
    const match = /^bytes=(\d*)-(\d*)$/.exec(rangeHeader);
    if (match) {
      const start = match[1] ? Number(match[1]) : 0;
      const end = match[2] ? Math.min(Number(match[2]), body.length - 1) : body.length - 1;
      if (start <= end && start < body.length) {
        return reply
          .status(206)
          .header('Content-Range', `bytes ${start}-${end}/${body.length}`)
          .header('Accept-Ranges', 'bytes')
          .header('Content-Length', String(end - start + 1))
          .type(ctype)
          .send(body.subarray(start, end + 1));
      }
    }
  }
  if (ext === '.mp4' || ext === '.webm') {
    reply.header('Accept-Ranges', 'bytes');
  }
  return reply.type(ctype).send(body);
}

export function registerStaticDocsRoutes(app: FastifyInstance): void {
  app.get('/', async (_request, reply) => sendDocFile(reply, 'index.html'));
  app.get('/index.html', async (_request, reply) => sendDocFile(reply, 'index.html'));
  app.get('/pitch', async (_request, reply) => sendDocFile(reply, 'pitch.html'));
  app.get('/pitch.html', async (_request, reply) => sendDocFile(reply, 'pitch.html'));

  for (const asset of ['styles.css', 'pitch.css', 'app.js', 'pitch.js']) {
    app.get(`/${asset}`, async (_request, reply) => sendDocFile(reply, asset));
  }

  app.get('/assets/*', async (request, reply) => {
    const wildcard = (request.params as { '*': string })['*'] ?? '';
    return sendDocFile(reply, `assets/${wildcard}`, request);
  });

  app.get('/screenshots/*', async (request, reply) => {
    const wildcard = (request.params as { '*': string })['*'] ?? '';
    return sendDocFile(reply, `screenshots/${wildcard}`);
  });
}
