import {createProvider} from '../flowtype/provider.mjs';
import {LiveSession,LIVE_MODEL} from './session.mjs';
const cors={'Access-Control-Allow-Origin':'*','Access-Control-Allow-Headers':'authorization, apikey, content-type','Access-Control-Allow-Methods':'GET, OPTIONS','Cache-Control':'no-store','X-Content-Type-Options':'nosniff'};
const json=(status,body)=>new Response(JSON.stringify(body),{status,headers:{...cors,'Content-Type':'application/json'}});

export function createLiveHandler(config,{fetcher=fetch,upgrade,dial,hold=()=>{},logger=()=>{}}={}){
  const allowed=new Set((config.allowedEmails||[]).map(x=>x.trim().toLowerCase()).filter(Boolean));
  const ready=Boolean(config.apiKey&&config.supabaseUrl&&config.publishableKey&&allowed.size);
  const provider=createProvider({...config,cleanupModel:config.cleanupModel||'gpt-6.1-terra',rewriteEffort:config.rewriteEffort||'none',rewriteServiceTier:config.rewriteServiceTier||'fast'},fetcher);
  return async req=>{
    if(req.method==='OPTIONS')return new Response(null,{status:204,headers:cors});
    if(req.method!=='GET')return json(405,{error:'Use a live WebSocket connection.'});
    if((req.headers.get('upgrade')||'').toLowerCase()!=='websocket')return json(200,{status:'ok',service:'flowtype-live',configured:ready,model:LIVE_MODEL,sampleRate:24000,maxSeconds:60});
    if(!ready)return json(503,{error:'Live speech setup is incomplete.'});
    const authorization=req.headers.get('authorization')||'';
    if(!/^Bearer [^\s]+$/.test(authorization))return json(401,{error:'Sign in first.'});
    const style=new URL(req.url).searchParams.get('style')||'clean';
    if(!['clean','casual','professional','verbatim'].includes(style))return json(400,{error:'Invalid writing tone.'});
    try{
      const signal=AbortSignal.any([req.signal,AbortSignal.timeout(10000)]);
      const headers={apikey:config.publishableKey,Authorization:authorization};
      const auth=await fetcher(config.supabaseUrl+'/auth/v1/user',{headers,signal});
      if(!auth.ok)return json(401,{error:'Sign-in expired or invalid.'});
      const user=await auth.json();
      if(!user.id||user.is_anonymous||!user.email_confirmed_at||!allowed.has(String(user.email||'').toLowerCase()))return json(403,{error:'This account is not enabled for voice.'});
      const quota=await fetcher(config.supabaseUrl+'/rest/v1/rpc/flowtype_claim_quota',{method:'POST',headers:{...headers,'Content-Type':'application/json'},body:'{}',signal});
      if(!quota.ok)return json(503,{error:'Cloud usage control is not configured.'});
      if(await quota.json()!==true)return json(429,{error:'Voice usage limit reached.'});
      const {socket,response}=upgrade(req);socket.binaryType='arraybuffer';
      let session;let resolveClosed;const lifetime=new Promise(resolve=>{resolveClosed=resolve;});hold(lifetime);
      socket.onopen=()=>{
        session=new LiveSession({style,dial,logger,rewrite:(...args)=>provider.cleanup(...args),send:event=>{
          if(socket.readyState!==1)throw Error('Live client disconnected');
          if(socket.bufferedAmount>262144)throw Error('Live client cannot keep up');
          socket.send(JSON.stringify(event));
        },close:()=>{try{socket.close(1000);}finally{resolveClosed();}}});
        session.start();
      };
      socket.onmessage=event=>session?.input(event.data);
      socket.onclose=()=>{session?.dispose();resolveClosed();};
      socket.onerror=()=>{session?.dispose();resolveClosed();};
      return response;
    }catch{return json(503,{error:'Live speech could not connect. Please try again.'});}
  };
}
