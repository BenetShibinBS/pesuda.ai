import { mintToken } from '../src/auth.mjs';
// Administrator CLI only. No public token-minting endpoint.
console.log(mintToken(process.env.AUTH_SECRET, process.argv[2] || 'local-user', 3600));
