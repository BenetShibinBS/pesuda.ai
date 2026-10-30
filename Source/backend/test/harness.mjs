import { Readable } from 'node:stream';
import { EventEmitter, once } from 'node:events';
import { createApp, createHandler } from '../src/server.mjs';

// Default: execute the real handler without opening sockets.
// FLOWTYPE_HTTP_TESTS=true runs the same assertions over actual loopback HTTP.
export async function startHarness(t, config, provider) {
  if (process.env.FLOWTYPE_HTTP_TESTS === 'true') {
    const app = createApp(config, provider);
    app.listen(0, '127.0.0.1'); await once(app, 'listening');
    t.after(() => new Promise(resolve => { app.closeAllConnections(); app.close(resolve); }));
    return { url: `http://127.0.0.1:${app.address().port}`, request: fetch };
  }
  const handler = createHandler(config, provider);
  return { url: 'http://localhost:8787', request: (url, options = {}) => new Promise((resolve, reject) => {
    const body = options.body ? Buffer.from(options.body) : Buffer.alloc(0);
    const req = Readable.from(body.length ? [body] : []);
    req.method = options.method || 'GET';
    const parsed = new URL(url); req.url = parsed.pathname + parsed.search;
    req.headers = Object.fromEntries(Object.entries(options.headers || {}).map(([k, v]) => [k.toLowerCase(), v]));
    if (body.length) req.headers['content-length'] = String(body.length);
    req.socket = { remoteAddress: '127.0.0.1' };
    const res = new EventEmitter(); const headers = new Headers(); let status = 200; const chunks = []; let controller = null;
    res.destroyed = false; res.writableEnded = false;
    res.setHeader = (key, value) => headers.set(key, value);
    res.writeHead = (code, values) => {
      status = code; for (const [key, value] of Object.entries(values || {})) headers.set(key, value);
      if ((headers.get('content-type') || '').includes('application/x-ndjson')) {
        const stream = new ReadableStream({ start(c) { controller = c; }, cancel() { res.destroyed = true; res.emit('close'); } });
        resolve(new Response(stream, { status, headers }));
      }
    };
    res.write = data => { if (controller) controller.enqueue(Buffer.from(data)); else chunks.push(Buffer.from(data)); return true; };
    res.end = data => { if (data) res.write(data); res.writableEnded = true; if (controller) controller.close(); else resolve(new Response(Buffer.concat(chunks), { status, headers })); res.emit('close'); };
    handler(req, res).catch(reject);
  }) };
}
