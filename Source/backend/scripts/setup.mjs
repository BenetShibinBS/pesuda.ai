import { randomBytes } from 'node:crypto';
import { writeFileSync, existsSync } from 'node:fs';
if (existsSync('.env')) {
  console.log('.env already exists; left unchanged.');
} else {
  writeFileSync('.env', `AUTH_SECRET=${randomBytes(48).toString('base64url')}\nHOST=127.0.0.1\nPORT=8787\nWEB_ORIGIN=http://localhost:8787\nDEMO_MODE=true\nOPENAI_API_KEY=\nSTT_MODEL=gpt-transcribe\nCLEANUP_MODEL=gpt-6.1-terra\nREWRITE_EFFORT=none\n`, { mode: 0o600, flag: 'wx' });
  console.log('Created private .env in demo mode. Run npm run token, then npm start.');
}
