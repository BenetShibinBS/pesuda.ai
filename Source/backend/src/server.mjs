import http from 'node:http';
import { readFile } from 'node:fs/promises';
import { randomUUID } from 'node:crypto';
import { verifyToken, verifyRefreshToken, mintToken } from './auth.mjs';
import { createProvider, safeProviderFailure } from './provider.mjs';

export const MAX_AUDIO = 8 * 1024 * 1024;
const MAX_BODY = Math.ceil(MAX_AUDIO / 3) * 4 + 1024;
const STYLES = new Set(['verbatim', 'clean', 'professional']);
const SAMPLE = 'um hey maya can we move our call to three tomorrow i need a little more time to finish the proposal';
class Problem extends Error { constructor(status, message) { super(message); this.status = status; } }
export function configFromEnv(env = process.env) {
  const demo = env.DEMO_MODE === 'true';
  if (!env.AUTH_SECRET || env.AUTH_SECRET.length < 32) throw new Error('Set a random AUTH_SECRET of at least 32 characters; run npm run setup.');
  if (!demo && !env.OPENAI_API_KEY) throw new Error('Live mode requires OPENAI_API_KEY. Use DEMO_MODE=true for fixtures.');
  const host = env.HOST || '127.0.0.1';
  if (demo && !['127.0.0.1', '::1', 'localhost'].includes(host)) throw new Error('Demo mode must bind to loopback.');
  const sttModel = env.STT_MODEL || 'gpt-transcribe';
  const sttProvider = env.STT_PROVIDER || 'openai';
  if (!['openai', 'groq'].includes(sttProvider)) throw new Error('STT_PROVIDER must be openai or groq.');
  if (!demo && sttProvider === 'groq' && !env.GROQ_API_KEY) throw new Error('Groq speech requires a server-only GROQ_API_KEY.');
  const sttLanguages = [...new Set((env.STT_LANGUAGES || '').split(',').map(x => x.trim().toLowerCase()).filter(Boolean))];
  if (sttLanguages.length > 8 || sttLanguages.some(x => !/^[a-z]{2}$/.test(x))) throw new Error('STT_LANGUAGES must contain at most eight comma-separated two-letter language codes.');
  if (sttLanguages.length && sttModel !== 'gpt-transcribe') throw new Error('STT_LANGUAGES is supported by this adapter only with gpt-transcribe.');
  const cleanupModel = env.CLEANUP_MODEL || 'gpt-6.1-terra';
  const rewriteEffort = env.REWRITE_EFFORT || 'none';
  const rewriteServiceTier = env.REWRITE_SERVICE_TIER || '';
  if (rewriteServiceTier && !['default', 'fast'].includes(rewriteServiceTier)) throw new Error('REWRITE_SERVICE_TIER must be default or fast.');
  if (!['none', 'low'].includes(rewriteEffort)) throw new Error('REWRITE_EFFORT must be none or low.');
  if (env.REWRITE_EFFORT && cleanupModel !== 'gpt-6.1-terra') throw new Error('REWRITE_EFFORT is supported by this adapter only with gpt-6.1-terra.');
  return { secret: env.AUTH_SECRET, demo, host, port: Number(env.PORT || 8787), origin: env.WEB_ORIGIN || 'http://localhost:8787', apiKey: env.OPENAI_API_KEY, groqApiKey: env.GROQ_API_KEY, sttProvider, sttModel, sttLanguages, cleanupModel, rewriteEffort, rewriteServiceTier };
}
function audioFrom(body) {
  const types = { 'audio/mp4': 'm4a', 'audio/m4a': 'm4a', 'audio/webm': 'webm', 'audio/wav': 'wav' };
  const extension = types[body.mimeType];
  if (!extension) throw new Problem(400, 'Use M4A, WebM or WAV audio.');
  if (typeof body.audioBase64 !== 'string' || body.audioBase64.length > MAX_BODY || body.audioBase64.length % 4 !== 0 || !/^[A-Za-z0-9+/]*={0,2}$/.test(body.audioBase64)) throw new Problem(400, 'Invalid audio encoding.');
  const audio = Buffer.from(body.audioBase64, 'base64');
  if (audio.toString('base64') !== body.audioBase64) throw new Problem(400, 'Invalid audio encoding.');
  if (audio.length > MAX_AUDIO) throw new Problem(413, 'Recording exceeds 8 MiB.');
  if (audio.length < 16) throw new Problem(400, 'Recording is empty or too short.');
  const signature = extension === 'm4a' ? audio.toString('ascii', 4, 8) === 'ftyp' : extension === 'webm' ? audio.subarray(0, 4).toString('hex') === '1a45dfa3' : audio.toString('ascii', 0, 4) === 'RIFF' && audio.toString('ascii', 8, 12) === 'WAVE';
  if (!signature) throw new Problem(400, 'Audio container does not match its type.');
  return { audio, extension };
}
async function readJSON(req, maximum = MAX_BODY) {
  if ((req.headers['content-type'] || '').split(';')[0] !== 'application/json') throw new Problem(415, 'Use application/json.');
  if (Number(req.headers['content-length'] || 0) > maximum) throw new Problem(413, 'Request too large.');
  const chunks = []; let size = 0;
  for await (const chunk of req) {
    size += chunk.length;
    if (size > maximum) throw new Problem(413, 'Request too large.');
    chunks.push(chunk);
  }
  try {
    const body = JSON.parse(Buffer.concat(chunks).toString('utf8'));
    if (!body || Array.isArray(body) || typeof body !== 'object') throw new Error();
    return body;
  } catch { throw new Problem(400, 'Invalid JSON.'); }
}
function makeLimiter() {
  const windows = new Map();
  return (key, maximum) => {
    const now = Date.now();
    if (windows.size >= 5000) for (const [k, v] of windows) if (v.until <= now) windows.delete(k);
    let entry = windows.get(key);
    if (!entry || entry.until <= now) {
      if (!entry && windows.size >= 5000) throw new Problem(503, 'Server busy. Try again later.');
      windows.set(key, entry = { count: 0, until: now + 60000 });
    }
    if (++entry.count > maximum) throw new Problem(429, 'Rate limit reached. Try again in a minute.');
  };
}
export function createHandler(config, injectedProvider) {
  const provider = injectedProvider || createProvider(config);
  const limit = makeLimiter(); const active = new Set(); let total = 0;
  const staticFiles = { '/': ['index.html', 'text/html; charset=utf-8'], '/app.js': ['app.js', 'text/javascript; charset=utf-8'], '/style.css': ['style.css', 'text/css; charset=utf-8'] };
  return async (req, res) => {
    const requestId = randomUUID();
    res.setHeader('Cache-Control', 'no-store');
    res.setHeader('X-Content-Type-Options', 'nosniff');
    res.setHeader('Referrer-Policy', 'no-referrer');
    res.setHeader('Content-Security-Policy', "default-src 'self'; script-src 'self'; style-src 'self'; connect-src 'self'; img-src 'self' data:; frame-ancestors 'none'; base-uri 'none'; form-action 'self'");
    res.setHeader('Permissions-Policy', 'microphone=(self), camera=(), geolocation=()');
    res.setHeader('X-Request-Id', requestId);
    let streaming = false;
    const started = performance.now();
    const emit = value => { if (!res.destroyed) res.write(JSON.stringify(value) + '\n'); };
    const send = (status, value) => { if (!res.destroyed) { res.writeHead(status, { 'Content-Type': 'application/json' }); res.end(JSON.stringify(value)); } };
    let subject;
    const abort = new AbortController();
    req.on('aborted', () => abort.abort());
    res.on('close', () => { if (!res.writableEnded) abort.abort(); });
    try {
      const path = (req.url || '/').split('?')[0];
      if (req.headers.origin && req.headers.origin !== config.origin) throw new Problem(403, 'Origin not allowed.');
      limit(`ip:${req.socket.remoteAddress}`, 120); // Never trust client-supplied forwarding headers.
      if (req.method === 'GET' && path === '/health') return send(200, { status: 'ok', demo: config.demo, outputLanguage: 'en' });
      if (req.method === 'GET' && staticFiles[path]) {
        const [file, contentType] = staticFiles[path];
        const data = await readFile(new URL(`../public/${file}`, import.meta.url));
        res.writeHead(200, { 'Content-Type': contentType }); return res.end(data);
      }
      if (req.method !== 'POST' || !['/v1/dictations', '/v1/demo', '/v1/session/refresh'].includes(path)) throw new Problem(404, 'Not found.');
      const authorization = req.headers.authorization || '';
      if (path === '/v1/session/refresh') {
        const renewal = authorization.startsWith('Bearer ') ? verifyRefreshToken(authorization.slice(7), config.secret) : null;
        if (!renewal) throw new Problem(401, 'Automatic session ended. Reconnect using the local setup command.');
        limit(`refresh:${renewal.sub}`, 10);
        await readJSON(req, 1024);
        return send(200, { accessToken: mintToken(config.secret, renewal.sub), expiresIn: 3600 });
      }
      const claims = authorization.startsWith('Bearer ') ? verifyToken(authorization.slice(7), config.secret) : null;
      if (!claims) throw new Problem(401, 'Session missing or expired. Add a fresh session token in settings.');
      subject = claims.sub;
      limit(`user:${subject}`, 20);
      if (active.has(subject) || total >= 4) throw new Problem(429, 'Another dictation is processing. Try again shortly.');
      active.add(subject); total++;
      try {
        const body = await readJSON(req);
        const style = body.style || 'clean';
        if (!STYLES.has(style)) throw new Problem(400, 'Invalid cleanup style.');
        let validatedAudio = null;
        if (path === '/v1/demo') { if (!config.demo) throw new Problem(404, 'Not found.'); }
        else validatedAudio = audioFrom(body);
        streaming = (req.headers.accept || '').includes('application/x-ndjson');
        if (streaming) {
          res.writeHead(200, { 'Content-Type': 'application/x-ndjson; charset=utf-8', 'X-Accel-Buffering': 'no' });
          res.flushHeaders?.();
          emit({ type: 'status', stage: 'transcribing' });
        }
        const speechStarted = performance.now();
        let raw;
        if (path === '/v1/demo') {
          if (!config.demo) throw new Problem(404, 'Not found.');
          raw = SAMPLE;
        } else {
          const { audio, extension } = validatedAudio;
          try { raw = config.demo ? SAMPLE : await provider.transcribe(audio, body.mimeType, extension, abort.signal); }
          catch (error) { const failure = safeProviderFailure(error); throw new Problem(502, failure.message); }
        }
        const speechMs = Math.round(performance.now() - speechStarted);
        const rewriteStarted = performance.now();
        if (streaming) emit({ type: 'status', stage: 'writing' });
        let text = raw; let warning = null;
        if (raw) {
          if (config.demo) text = style === 'professional' ? 'Hi Maya, could we move our call to 3 tomorrow? I need more time to finish the proposal.' : 'Hey Maya, can we move our call to three tomorrow? I need a little more time to finish the proposal.';
          else {
            let pending = ''; let sentAt = performance.now();
            const onDelta = streaming ? delta => {
              pending += delta;
              if (pending.length >= 32 || performance.now() - sentAt >= 50) { emit({ type: 'delta', delta: pending }); pending = ''; sentAt = performance.now(); }
            } : undefined;
            try { text = await provider.cleanup(raw, style, abort.signal, onDelta); if (pending) emit({ type: 'delta', delta: pending }); }
            catch (error) { text = ''; const failure = safeProviderFailure(error); warning = error instanceof Error && failure.code !== 'provider_unavailable' ? failure.message : 'English conversion unavailable. Please try again. The source transcript is retained for reference.'; }
          }
        }
        const result = { id: requestId, rawText: raw, text, style, warning, demo: config.demo, outputLanguage: 'en', timings: { speechMs, rewriteMs: Math.round(performance.now() - rewriteStarted), totalMs: Math.round(performance.now() - started) } };
        if (streaming) { emit({ type: 'complete', ...result }); return res.end(); }
        return send(200, result);
      } finally { active.delete(subject); total--; }
    } catch (error) {
      const status = error instanceof Problem ? error.status : 500;
      if (streaming) { emit({ type: 'error', error: status === 500 ? 'Request failed.' : error.message, id: requestId }); return res.end(); }
      if (status === 429) res.setHeader('Retry-After', '60');
      // Do not log headers, tokens, user text, provider errors, or audio.
      return send(status, { error: status === 500 ? 'Request failed.' : error.message, id: requestId });
    }
  };
}
export function createApp(config, injectedProvider) {
  const server = http.createServer(createHandler(config, injectedProvider));
  server.requestTimeout = 120000; server.headersTimeout = 15000; server.keepAliveTimeout = 5000;
  server.maxConnections = 100;
  return server;
}
