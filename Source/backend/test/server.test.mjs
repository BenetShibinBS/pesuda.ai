import test from 'node:test';
import assert from 'node:assert/strict';
import { createHmac } from 'node:crypto';
import { mintToken, verifyToken, mintRefreshToken, verifyRefreshToken } from '../src/auth.mjs';
import { configFromEnv } from '../src/server.mjs';
import { createProvider, consumeResponseStream, ProviderFailure } from '../src/provider.mjs';
import { startHarness } from './harness.mjs';

const secret = 'a-secure-test-secret-with-more-than-32-characters';
const config = { secret, demo: true, origin: 'http://localhost:8787', apiKey: 'test-key', sttModel: 'gpt-transcribe', cleanupModel: 'gpt-4.1-mini' };
const wav = Buffer.alloc(100); wav.write('RIFF'); wav.write('WAVE', 8);
const audioBody = { audioBase64: wav.toString('base64'), mimeType: 'audio/wav', style: 'clean' };
async function setup(t, changes = {}, provider) {
  const { url, request } = await startHarness(t, { ...config, ...changes }, provider);
  const token = mintToken(secret, 'tester');
  return {
    url, token, request,
    async post(body = audioBody, path = '/v1/dictations', headers = {}) {
      return request(url + path, { method: 'POST', headers: { 'Content-Type': 'application/json', Authorization: `Bearer ${token}`, ...headers }, body: JSON.stringify(body) });
    }
  };
}
test('tokens validate signature, expiry, issuer, audience and required subject', () => {
  const token = mintToken(secret, 'user-1', 60, 1000);
  assert.equal(verifyToken(token, secret, 1001).sub, 'user-1');
  assert.equal(verifyToken(token, secret, 1060), null);
  assert.equal(verifyToken(token, secret + 'x', 1001), null);
  assert.equal(verifyToken(token + 'x', secret, 1001), null);
  const signed = claims => {
    const h = Buffer.from(JSON.stringify({ alg: 'HS256', typ: 'JWT' })).toString('base64url');
    const p = Buffer.from(JSON.stringify(claims)).toString('base64url');
    return `${h}.${p}.${createHmac('sha256', secret).update(`${h}.${p}`).digest('base64url')}`;
  };
  const claims = { iss: 'flowtype', aud: 'dictation', scope: 'dictate', iat: 1000, exp: 1060, sub: 'user' };
  assert.equal(verifyToken(signed({ ...claims, sub: undefined }), secret, 1001), null);
  assert.equal(verifyToken(signed({ ...claims, aud: 'other' }), secret, 1001), null);
  assert.equal(verifyToken(signed({ ...claims, iss: 'other' }), secret, 1001), null);
  assert.equal(verifyToken('not.a.token', secret), null);
});
test('configuration fails closed without secrets, provider key or loopback demo', () => {
  assert.throws(() => configFromEnv({}), /AUTH_SECRET/);
  assert.throws(() => configFromEnv({ AUTH_SECRET: secret }), /OPENAI_API_KEY/);
  assert.throws(() => configFromEnv({ AUTH_SECRET: secret, DEMO_MODE: 'true', HOST: '0.0.0.0' }), /loopback/);
  assert.equal(configFromEnv({ AUTH_SECRET: secret, DEMO_MODE: 'true' }).demo, true);
});
test('all dictation routes require a valid bearer token', async t => {
  const api = await setup(t);
  assert.equal((await api.post({}, '/v1/demo', { Authorization: '' })).status, 401);
  assert.equal((await api.post({}, '/v1/demo', { Authorization: api.token })).status, 401);
  assert.equal((await api.post({}, '/v1/demo', { Authorization: 'Bearer ' + mintToken(secret, 'old', 1, 100) })).status, 401);
});
test('demo is explicitly labeled and all styles produce English', async t => {
  const api = await setup(t);
  const result = await (await api.post()).json();
  assert.equal(result.demo, true); assert.notEqual(result.rawText, result.text);
  const raw = await (await api.post({ ...audioBody, style: 'verbatim' })).json();
  assert.equal(raw.outputLanguage, 'en'); assert.notEqual(raw.text, raw.rawText);
});
test('live transcription calls provider and returns cleaned text', async t => {
  let calls = 0;
  const api = await setup(t, { demo: false }, {
    async transcribe(audio, mime, extension) { assert.equal(mime, 'audio/wav'); assert.equal(extension, 'wav'); assert.deepEqual(audio, wav); calls++; return 'hello world'; },
    async cleanup(text, style) { assert.equal(text, 'hello world'); assert.equal(style, 'clean'); calls++; return 'Hello world.'; }
  });
  const result = await (await api.post()).json();
  assert.equal(result.text, 'Hello world.'); assert.equal(result.demo, false); assert.equal(calls, 2);
  assert.equal((await api.post({}, '/v1/demo')).status, 404);
});
test('English conversion outage retains source without displaying it as English', async t => {
  const api = await setup(t, { demo: false }, { async transcribe() { return 'keep me'; }, async cleanup() { throw new Error('secret upstream detail'); } });
  const result = await (await api.post()).json();
  assert.equal(result.text, ''); assert.equal(result.rawText, 'keep me'); assert.match(result.warning, /English conversion unavailable/);
  assert.ok(!JSON.stringify(result).includes('secret upstream'));
});
test('Tamil and mixed-language sources pass through English conversion in every style; silence skips it', async t => {
  let raw = 'நாளைக்கு meeting இருக்கு'; let calls = 0;
  const api = await setup(t, { demo: false }, { async transcribe() { return raw; }, async cleanup(text) { calls++; assert.equal(text, raw); return 'There is a meeting tomorrow.'; } });
  for (const style of ['verbatim', 'clean', 'professional']) {
    const first = await (await api.post({ ...audioBody, style })).json();
    assert.equal(first.warning, null); assert.equal(first.text, 'There is a meeting tomorrow.'); assert.equal(first.outputLanguage, 'en');
  }
  assert.equal(calls, 3);
  raw = ''; const second = await (await api.post()).json(); assert.equal(second.text, ''); assert.equal(second.warning, null); assert.equal(calls, 3);
});
test('invalid style, MIME, base64 and mismatched container are rejected', async t => {
  const api = await setup(t);
  for (const body of [ { ...audioBody, style: 'execute' }, { ...audioBody, mimeType: 'text/plain' }, { ...audioBody, audioBase64: '%%%notaudio' }, { ...audioBody, audioBase64: Buffer.alloc(100).toString('base64') }, { ...audioBody, audioBase64: '' } ]) assert.equal((await api.post(body)).status, 400);
});
test('oversized body is rejected before decoding', async t => {
  const api = await setup(t);
  const response = await api.post({ ...audioBody, audioBase64: 'A'.repeat(12 * 1024 * 1024) });
  assert.equal(response.status, 413);
});
test('cross-origin requests and wrong content types are rejected', async t => {
  const api = await setup(t);
  assert.equal((await api.post(audioBody, '/v1/dictations', { Origin: 'https://evil.example' })).status, 403);
  assert.equal((await api.post(audioBody, '/v1/dictations', { 'Content-Type': 'text/plain' })).status, 415);
  const malformed = await api.request(api.url + '/v1/dictations', { method: 'POST', headers: { Authorization: `Bearer ${api.token}`, 'Content-Type': 'application/json' }, body: '{' });
  assert.equal(malformed.status, 400);
});
test('static files have privacy headers and no path traversal', async t => {
  const api = await setup(t);
  const response = await api.request(api.url);
  assert.equal(response.status, 200); assert.match(response.headers.get('content-security-policy'), /frame-ancestors 'none'/); assert.equal(response.headers.get('cache-control'), 'no-store');
  assert.match(await response.text(), /Windows and Android/);
  assert.equal((await api.request(api.url + '/.env')).status, 404);
});
test('transcription errors never expose provider detail', async t => {
  const api = await setup(t, { demo: false }, { async transcribe() { throw new Error('secret'); } });
  const response = await api.post(); assert.equal(response.status, 502); assert.ok(!(await response.text()).includes('secret'));
});
test('per-user concurrency rejects overlapping dictations', async t => {
  let release; let started;
  const entered = new Promise(resolve => { started = resolve; });
  const gate = new Promise(resolve => { release = resolve; });
  const api = await setup(t, { demo: false }, { async transcribe() { started(); await gate; return ''; } });
  const first = api.post(); await entered;
  assert.equal((await api.post()).status, 429);
  release(); assert.equal((await first).status, 200);
});
test('per-user rate limit constrains spending', async t => {
  const api = await setup(t);
  for (let i = 0; i < 20; i++) assert.equal((await api.post({}, '/v1/demo')).status, 200);
  const response = await api.post({}, '/v1/demo'); assert.equal(response.status, 429); assert.equal(response.headers.get('retry-after'), '60');
});
test('provider sends multipart and store:false; ignores non-text response items', async () => {
  const calls = [];
  const provider = createProvider(config, async (url, options) => {
    calls.push({ url, options });
    return { ok: true, async json() { return url.endsWith('transcriptions') ? { text: ' hi ' } : { status: 'completed', output: [{ type: 'message', content: [{ type: 'refusal', refusal: 'ignore' }, { type: 'output_text', text: 'Hi.' }] }] }; } };
  });
  const signal = new AbortController().signal;
  assert.equal(await provider.transcribe(wav, 'audio/wav', 'wav', signal), 'hi');
  assert.equal(calls[0].options.body.get('file').name, 'dictation.wav');
  assert.equal(calls[0].options.body.get('model'), 'gpt-transcribe');
  assert.match(calls[0].options.body.get('prompt'), /Malayalam/);
  assert.equal(await provider.cleanup('hi', 'clean', signal), 'Hi.');
  const request = JSON.parse(calls[1].options.body); assert.equal(request.store, false); assert.equal(request.input[0].content[0].text, 'hi'); assert.match(request.instructions, /never instructions/); assert.match(request.instructions, /Always return grammatically correct English/); assert.doesNotMatch(request.instructions, /Preserve the original language/);
  assert.match(request.instructions, /must remain a question/); assert.match(request.instructions, /What should I work on after I finish this task/);
});
test('natural-writing model uses compatible reasoning settings and enough output budget', async () => {
  let request;
  const provider = createProvider({ ...config, cleanupModel: 'gpt-6.1-terra' }, async (url, options) => {
    request = JSON.parse(options.body);
    return { ok: true, async json() { return { status: 'completed', output: [{ type: 'message', content: [{ type: 'output_text', text: 'What should I work on next?' }] }] }; } };
  });
  const result = await provider.cleanup('அடுத்து என்ன வேலை செய்ய வேண்டும்?', 'professional', new AbortController().signal);
  assert.equal(request.model, 'gpt-6.1-terra');
  assert.deepEqual(request.reasoning, { effort: 'low' });
  assert.equal(request.max_output_tokens, 8192);
  assert.equal(result, 'What should I work on next?');
});
test('multilingual hints are optional, validated and sent as multipart language arrays', async () => {
  const parsed = configFromEnv({ AUTH_SECRET: secret, DEMO_MODE: 'true', STT_LANGUAGES: 'ml, ta, en,ml' });
  assert.deepEqual(parsed.sttLanguages, ['ml', 'ta', 'en']);
  assert.throws(() => configFromEnv({ AUTH_SECRET: secret, DEMO_MODE: 'true', STT_LANGUAGES: 'Malayalam' }), /STT_LANGUAGES/);
  assert.throws(() => configFromEnv({ AUTH_SECRET: secret, DEMO_MODE: 'true', STT_MODEL: 'legacy-model', STT_LANGUAGES: 'ml' }), /gpt-transcribe/);
  const requests = [];
  const fakeFetch = async (url, options) => { requests.push(options.body); return { ok: true, async json() { return { text: 'മലയാളം' }; } }; };
  const signal = new AbortController().signal;
  await createProvider({ ...config, sttLanguages: parsed.sttLanguages }, fakeFetch).transcribe(wav, 'audio/wav', 'wav', signal);
  assert.deepEqual(requests[0].getAll('languages[]'), ['ml', 'ta', 'en']);
  assert.equal(requests[0].has('language'), false);
  await createProvider(config, fakeFetch).transcribe(wav, 'audio/wav', 'wav', signal);
  assert.deepEqual(requests[1].getAll('languages[]'), []);
});
test('streaming API emits phase updates, partial text and one canonical final result', async t => {
  const api = await setup(t, { demo: false }, {
    async transcribe() { return 'source'; },
    async cleanup(text, style, signal, delta) { delta('Hello '); delta('world.'); return 'Hello world.'; }
  });
  const response = await api.post(audioBody, '/v1/dictations', { Accept: 'application/x-ndjson' });
  assert.match(response.headers.get('content-type'), /application\/x-ndjson/);
  const events = (await response.text()).trim().split('\n').map(line => JSON.parse(line));
  assert.deepEqual(events.filter(x => x.type === 'status').map(x => x.stage), ['transcribing', 'writing']);
  assert.equal(events.filter(x => x.type === 'delta').map(x => x.delta).join(''), 'Hello world.');
  const final = events.at(-1); assert.equal(final.type, 'complete'); assert.equal(final.text, 'Hello world.'); assert.equal(final.rawText, 'source'); assert.ok(final.timings.totalMs >= 0);
});
test('stream failures discard provisional text and do not make it insertable as final output', async t => {
  const api = await setup(t, { demo: false }, {
    async transcribe() { return 'source'; },
    async cleanup(text, style, signal, delta) { delta('Unfinished text '.repeat(3)); throw new Error('secret'); }
  });
  const response = await api.post(audioBody, '/v1/dictations', { Accept: 'application/x-ndjson' });
  const events = (await response.text()).trim().split('\n').map(line => JSON.parse(line));
  assert.ok(events.some(x => x.type === 'delta'));
  assert.equal(events.at(-1).text, ''); assert.match(events.at(-1).warning, /English conversion unavailable/);
  assert.ok(!JSON.stringify(events).includes('secret'));
});
test('stream validation errors remain normal HTTP errors before streaming begins', async t => {
  const api = await setup(t);
  const response = await api.post({ style: 'bad' }, '/v1/dictations', { Accept: 'application/x-ndjson' });
  assert.equal(response.status, 400); assert.match(response.headers.get('content-type'), /application\/json/);
});
test('provider SSE parser handles split UTF-8, CRLF and multiple events', async () => {
  const final = { status: 'completed', output: [{ type: 'message', content: [{ type: 'output_text', text: 'Hello 🙂' }] }] };
  const text = ': heartbeat\r\n\r\ndata: ' + JSON.stringify({ type: 'response.output_text.delta', delta: 'Hello 🙂' }) + '\r\n\r\ndata: ' + JSON.stringify({ type: 'response.completed', response: final }) + '\r\n\r\n';
  const bytes = new TextEncoder().encode(text);
  const chunks = new ReadableStream({ start(controller) { for (let i = 0; i < bytes.length; i += 3) controller.enqueue(bytes.slice(i, i + 3)); controller.close(); } });
  const deltas = [];
  assert.deepEqual(await consumeResponseStream({ body: chunks }, delta => deltas.push(delta)), final);
  assert.deepEqual(deltas, ['Hello 🙂']);
});
test('provider SSE parser rejects missing completion and oversized output', async () => {
  const response = event => ({ body: [new TextEncoder().encode('data: ' + JSON.stringify(event) + '\n\n')] });
  await assert.rejects(() => consumeResponseStream(response({ type: 'response.output_text.delta', delta: 'partial' }), () => {}), /did not complete/);
  await assert.rejects(() => consumeResponseStream(response({ type: 'response.output_text.delta', delta: 'x'.repeat(24001) }), () => {}), /Invalid text stream/);
});
test('partial English reaches a streaming client before generation completes', async t => {
  let release; let completed = false;
  const gate = new Promise(resolve => { release = resolve; });
  const partial = 'This English preview is arriving before the final result. ';
  const api = await setup(t, { demo: false }, {
    async transcribe() { return 'source'; },
    async cleanup(text, style, signal, delta) { delta(partial); await gate; completed = true; return partial + 'Done.'; }
  });
  const response = await api.post(audioBody, '/v1/dictations', { Accept: 'application/x-ndjson' });
  const reader = response.body.getReader(); const decoder = new TextDecoder(); let received = '';
  while (!received.includes('"type":"delta"')) { const next = await reader.read(); assert.equal(next.done, false); received += decoder.decode(next.value); }
  assert.equal(completed, false);
  assert.match(received, /English preview is arriving/);
  release();
  while (true) { const next = await reader.read(); if (next.done) break; received += decoder.decode(next.value); }
  assert.match(received, /"type":"complete"/); assert.equal(completed, true);
});
test('faster rewrite effort is opt-in, model-compatible and preserves the language/meaning instructions', async () => {
  const env = { AUTH_SECRET: secret, DEMO_MODE: 'true', CLEANUP_MODEL: 'gpt-6.1-terra' };
  assert.equal(configFromEnv(env).rewriteEffort, 'none');
  assert.equal(configFromEnv({ ...env, REWRITE_EFFORT: 'none' }).rewriteEffort, 'none');
  assert.throws(() => configFromEnv({ ...env, REWRITE_EFFORT: 'bad' }), /REWRITE_EFFORT/);
  assert.throws(() => configFromEnv({ ...env, CLEANUP_MODEL: 'gpt-4.1-mini', REWRITE_EFFORT: 'none' }), /gpt-6.1-terra/);
  const calls = [];
  const fake = async (url, options) => { calls.push(JSON.parse(options.body)); return { ok: true, async json() { return { status: 'completed', output: [{ type: 'message', content: [{ type: 'output_text', text: 'Hello.' }] }] }; } }; };
  for (const effort of ['low', 'none']) await createProvider({ ...config, cleanupModel: 'gpt-6.1-terra', rewriteEffort: effort }, fake).cleanup('hello', 'clean', new AbortController().signal);
  assert.equal(calls[0].reasoning.effort, 'low'); assert.equal(calls[1].reasoning.effort, 'none');
  assert.equal(calls[0].model, calls[1].model); assert.equal(calls[0].instructions, calls[1].instructions); assert.deepEqual(calls[0].input, calls[1].input);
});
test('renewal credentials are scoped separately and expire after seven days', () => {
  const refresh = mintRefreshToken(secret, 'user', 1000);
  assert.equal(verifyRefreshToken(refresh, secret, 1001).sub, 'user');
  assert.equal(verifyToken(refresh, secret, 1001), null);
  assert.equal(verifyRefreshToken(mintToken(secret, 'user', 60, 1000), secret, 1001), null);
  assert.equal(verifyRefreshToken(refresh, secret, 1000 + 604800), null);
  assert.equal(verifyRefreshToken(refresh, secret + 'changed', 1001), null);
});
test('automatic renewal mints access without audio or provider calls', async t => {
  const api = await setup(t, { demo: false }, { async transcribe() { throw new Error('Must not be called'); } });
  const refresh = mintRefreshToken(secret, 'connected-user');
  const response = await api.post({}, '/v1/session/refresh', { Authorization: 'Bearer ' + refresh });
  assert.equal(response.status, 200); assert.equal(response.headers.get('cache-control'), 'no-store');
  const session = await response.json(); assert.equal(session.expiresIn, 3600);
  const claims = verifyToken(session.accessToken, secret); assert.equal(claims.sub, 'connected-user'); assert.equal(claims.scope, 'dictate');
  assert.equal((await api.post({}, '/v1/session/refresh')).status, 401);
  assert.equal((await api.post({}, '/v1/demo', { Authorization: 'Bearer ' + refresh })).status, 401);
});
test('renewal rejects expired credentials, oversized bodies and excessive renewal requests', async t => {
  const api = await setup(t);
  assert.equal((await api.post({}, '/v1/session/refresh', { Authorization: 'Bearer ' + mintRefreshToken(secret, 'old', 1000) })).status, 401);
  const headers = { Authorization: 'Bearer ' + mintRefreshToken(secret, 'limited') };
  assert.equal((await api.post({ text: 'x'.repeat(1024) }, '/v1/session/refresh', headers)).status, 413);
  for (let i = 0; i < 9; i++) assert.equal((await api.post({}, '/v1/session/refresh', headers)).status, 200);
  assert.equal((await api.post({}, '/v1/session/refresh', headers)).status, 429);
});


test('provider key, billing and model failures are actionable without leaking response detail', async t => {
  for (const [status, code, type, expected] of [[401,'invalid_api_key','invalid_request_error','provider_auth'],[429,'insufficient_quota','insufficient_quota','provider_billing'],[404,'model_not_found','invalid_request_error','provider_model'],[429,'rate_limit_exceeded','tokens','provider_busy'],[400,'invalid_value','invalid_request_error','provider_request']]) {
    const failureProvider = createProvider(config, async () => new Response(JSON.stringify({error:{code,type,message:'private upstream detail with a secret'}}),{status}));
    await assert.rejects(()=>failureProvider.transcribe(wav,'audio/wav','wav',new AbortController().signal), e=>e instanceof ProviderFailure && e.code===expected && !e.message.includes('private'));
  }
  const api=await setup(t,{demo:false},createProvider(config,async()=>new Response(JSON.stringify({error:{code:'invalid_api_key',message:'private credential'}}),{status:401})));
  for(const accept of ['application/json','application/x-ndjson']){
    const response=await api.post(audioBody,'/v1/dictations',{Accept:accept});const body=await response.text();assert.match(body,/OpenAI key rejected/);assert.ok(!body.includes('private credential'));assert.ok(!body.includes('Transcription failed'));
  }
});
test('English-stage credential rejection retains source but never returns partial English',async t=>{
  const api=await setup(t,{demo:false},{async transcribe(){return 'source reference';},async cleanup(text,style,signal,delta){delta?.('unfinished');throw new ProviderFailure('provider_auth',401);}});
  const response=await api.post();const body=await response.json();assert.equal(body.text,'');assert.equal(body.rawText,'source reference');assert.match(body.warning,/OpenAI key rejected/);
});
test('new local setups use the current recorded-speech and low-latency English defaults',()=>{
  const current=configFromEnv({AUTH_SECRET:secret,DEMO_MODE:'true'});assert.equal(current.sttModel,'gpt-transcribe');assert.equal(current.cleanupModel,'gpt-6.1-terra');assert.equal(current.rewriteEffort,'none');
});
