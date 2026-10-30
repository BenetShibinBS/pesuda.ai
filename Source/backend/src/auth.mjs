import { createHmac, timingSafeEqual } from 'node:crypto';
const encode = value => Buffer.from(JSON.stringify(value)).toString('base64url');
const sign = (value, secret) => createHmac('sha256', secret).update(value).digest('base64url');
export function mintToken(secret, sub, seconds = 3600, now = Math.floor(Date.now() / 1000)) {
  return mintCredential(secret, sub, seconds, now, 'dictate', 86400);
}
export function mintRefreshToken(secret, sub, now = Math.floor(Date.now() / 1000)) {
  return mintCredential(secret, sub, 604800, now, 'refresh', 604800);
}
function mintCredential(secret, sub, seconds, now, scope, maximum) {
  if (!secret || secret.length < 32 || typeof sub !== 'string' || !/^[a-zA-Z0-9_-]{1,80}$/.test(sub) || !Number.isInteger(seconds) || seconds < 1 || seconds > maximum) throw new Error('Invalid token configuration');
  const body = `${encode({ alg: 'HS256', typ: 'JWT' })}.${encode({ sub, iat: now, exp: now + seconds, iss: 'flowtype', aud: 'dictation', scope })}`;
  return `${body}.${sign(body, secret)}`;
}
export function verifyToken(token, secret, now = Math.floor(Date.now() / 1000)) {
  return verifyCredential(token, secret, now, 'dictate', 86400);
}
export function verifyRefreshToken(token, secret, now = Math.floor(Date.now() / 1000)) {
  return verifyCredential(token, secret, now, 'refresh', 604800);
}
function verifyCredential(token, secret, now, scope, maximum) {
  try {
    if (typeof token !== 'string' || token.length > 2048) return null;
    const parts = token.split('.');
    if (parts.length !== 3) return null;
    const expected = Buffer.from(sign(`${parts[0]}.${parts[1]}`, secret));
    const supplied = Buffer.from(parts[2]);
    if (supplied.length !== expected.length || !timingSafeEqual(supplied, expected)) return null;
    const header = JSON.parse(Buffer.from(parts[0], 'base64url'));
    const claims = JSON.parse(Buffer.from(parts[1], 'base64url'));
    if (header.alg !== 'HS256' || header.typ !== 'JWT' || claims.iss !== 'flowtype' || claims.aud !== 'dictation' || claims.scope !== scope || typeof claims.sub !== 'string' || !/^[a-zA-Z0-9_-]{1,80}$/.test(claims.sub) || !Number.isInteger(claims.exp) || !Number.isInteger(claims.iat) || claims.iat > now + 30 || claims.exp <= now || claims.exp <= claims.iat || claims.exp - claims.iat > maximum) return null;
    return claims;
  } catch { return null; }
}
