import { spawn } from 'node:child_process';
import { createHash } from 'node:crypto';
import { fileURLToPath } from 'node:url';
import path from 'node:path';
import { describe, expect, it } from 'vitest';

const serverScript = path.resolve(
  path.dirname(fileURLToPath(import.meta.url)),
  '../../scripts/smoke-server.mjs'
);

async function startSmokeServer() {
  const child = spawn(process.execPath, [serverScript], {
    env: { ...process.env, ARGON_SMOKE_PORT: '0' },
    stdio: ['ignore', 'pipe', 'pipe'],
  });
  const ready = await new Promise((resolve, reject) => {
    let buffer = '';
    const timer = setTimeout(() => reject(new Error('smoke-server timed out')), 5000);
    child.stdout.on('data', (chunk) => {
      buffer += chunk.toString();
      const nl = buffer.indexOf('\n');
      if (nl >= 0) {
        clearTimeout(timer);
        try {
          resolve(JSON.parse(buffer.slice(0, nl)));
        } catch (err) {
          reject(err);
        }
      }
    });
    child.once('error', (err) => {
      clearTimeout(timer);
      reject(err);
    });
    child.once('exit', (code) => {
      clearTimeout(timer);
      reject(new Error(`smoke-server exited early with code ${code}`));
    });
  });
  return { child, ...ready };
}

describe('smoke-server fixture contract', () => {
  it('serves verified range, fallback, unknown-length, and denied responses', async () => {
    const fixture = await startSmokeServer();
    const base = `http://127.0.0.1:${fixture.port}`;
    try {
      const fullRes = await fetch(`${base}/range.bin`);
      expect(fullRes.status).toBe(200);
      const fullBuf = Buffer.from(await fullRes.arrayBuffer());
      expect(fullBuf.length).toBe(fixture.bytes);
      expect(createHash('sha256').update(fullBuf).digest('hex')).toBe(fixture.sha256);

      const partRes = await fetch(`${base}/range.bin`, { headers: { Range: 'bytes=0-1023' } });
      expect(partRes.status).toBe(206);
      expect(partRes.headers.get('content-range')).toBe(`bytes 0-1023/${fixture.bytes}`);
      expect((await partRes.arrayBuffer()).byteLength).toBe(1024);

      const probeFallback = await fetch(`${base}/fallback.bin`, { headers: { Range: 'bytes=0-0' } });
      expect(probeFallback.status).toBe(206);
      const fullFallback = await fetch(`${base}/fallback.bin`, { headers: { Range: 'bytes=0-1023' } });
      expect(fullFallback.status).toBe(200);

      const unknownRes = await fetch(`${base}/unknown.bin`);
      expect(unknownRes.status).toBe(200);
      expect(unknownRes.headers.get('content-length')).toBeNull();

      const deniedRes = await fetch(`${base}/denied`);
      expect(deniedRes.status).toBe(403);
    } finally {
      fixture.child.kill();
    }
  });
});
