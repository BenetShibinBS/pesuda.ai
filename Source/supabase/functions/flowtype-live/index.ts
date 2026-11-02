import WebSocket from 'npm:ws@8.22.0';
import {createLiveHandler} from './handler.mjs';

const apiKey=Deno.env.get('OPENAI_API_KEY');
const dial=(onEvent,onClose,signal)=>new Promise((resolve,reject)=>{
  const socket=new WebSocket('wss://api.openai.com/v1/realtime?intent=transcription',{headers:{Authorization:`Bearer ${apiKey}`},handshakeTimeout:12000,maxPayload:262144,perMessageDeflate:false,followRedirects:false});
  const abort=()=>socket.terminate();signal.addEventListener('abort',abort,{once:true});
  socket.once('open',()=>resolve(socket));
  socket.on('message',data=>{try{const text=data.toString();if(text.length>262144)throw Error();onEvent(JSON.parse(text));}catch{onClose();socket.close();}});
  socket.on('close',()=>{signal.removeEventListener('abort',abort);onClose();});
  socket.on('error',()=>{reject(new Error('Live upstream connection failed'));onClose();});
});
const handler=createLiveHandler({
  supabaseUrl:Deno.env.get('SUPABASE_URL'),publishableKey:'sb_publishable_k8FSaW1f27F-ZwhHzoEEnw_WyV96IsJ',apiKey,
  allowedEmails:(Deno.env.get('FLOWTYPE_ALLOWED_EMAILS')||'benetshibin1@gmail.com').split(','),
  cleanupModel:Deno.env.get('CLEANUP_MODEL')||'gpt-6.1-terra',rewriteEffort:Deno.env.get('REWRITE_EFFORT')||'none',rewriteServiceTier:Deno.env.get('REWRITE_SERVICE_TIER')||'fast'
},{dial,upgrade:req=>Deno.upgradeWebSocket(req),hold:promise=>EdgeRuntime.waitUntil(promise),logger:event=>console.warn(JSON.stringify(event))});
Deno.serve(handler);
