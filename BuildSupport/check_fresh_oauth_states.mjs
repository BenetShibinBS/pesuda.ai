import {randomBytes,createHash} from 'node:crypto';
const results=[];
for(let i=0;i<2;i++){
 const u=new URL('https://xaachcvncuuruxjgooik.supabase.co/auth/v1/authorize');u.searchParams.set('provider','google');u.searchParams.set('redirect_to','com.flowtype.app://auth/google?flow_state='+randomBytes(32).toString('base64url'));u.searchParams.set('code_challenge',createHash('sha256').update(randomBytes(32)).digest('base64url'));u.searchParams.set('code_challenge_method','s256');u.searchParams.set('prompt','select_account');
 const r=await fetch(u,{redirect:'manual',headers:{'Cache-Control':'no-cache'},signal:AbortSignal.timeout(15000)});const target=new URL(r.headers.get('location'));results.push({state:target.searchParams.get('state'),status:r.status,host:target.hostname,path:target.pathname,parameters:[...target.searchParams.keys()],redirectUri:target.searchParams.get('redirect_uri'),returnMatches:target.searchParams.get('redirect_to')===u.searchParams.get('redirect_to')});
}
console.log(JSON.stringify({independentGoogleStates:!!results[0].state&&results[0].state!==results[1].state,stateIsUuid:/^[0-9a-f-]{36}$/i.test(results[0].state||''),status:results.map(r=>r.status),providerHost:results[0].host,providerPath:results[0].path,parameterNames:results[0].parameters,redirectUri:results[0].redirectUri,returnMatches:results[0].returnMatches}));
