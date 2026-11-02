import { createProvider, safeProviderFailure } from './provider.mjs';
const cors={ 'Access-Control-Allow-Origin':'*','Access-Control-Allow-Headers':'authorization, apikey, content-type','Access-Control-Allow-Methods':'POST, GET, OPTIONS','Cache-Control':'no-store','X-Content-Type-Options':'nosniff' };
const MAX_AUDIO=8*1024*1024, MAX_BODY=12*1024*1024;
class Problem extends Error { constructor(status,message){super(message);this.status=status;} }
const json=(status,body)=>new Response(JSON.stringify(body),{status,headers:{...cors,'Content-Type':'application/json'}});
async function body(req){const declared=Number(req.headers.get('content-length')||0);if(declared>MAX_BODY)throw new Problem(413,'Recording too large.');let received=0;const parts=[];const reader=req.body?.getReader();if(!reader)throw new Problem(400,'Missing request body.');try{while(true){const {done,value}=await reader.read();if(done)break;received+=value.length;if(received>MAX_BODY)throw new Problem(413,'Recording too large.');parts.push(value);}}finally{reader.releaseLock();}const all=new Uint8Array(received);let offset=0;for(const part of parts){all.set(part,offset);offset+=part.length;}try{return JSON.parse(new TextDecoder().decode(all));}catch{throw new Problem(400,'Invalid request JSON.');}}
function audioOf(input){if(!['audio/mp4','audio/wav'].includes(input.mimeType))throw new Problem(400,'Use an M4A or WAV recording.');const text=input.audioBase64;if(typeof text!=='string'||text.length>Math.ceil(MAX_AUDIO/3)*4||text.length%4||!/^[A-Za-z0-9+/]*={0,2}$/.test(text))throw new Problem(400,'Invalid recording.');let binary;try{binary=atob(text);}catch{throw new Problem(400,'Invalid recording.');}const signature=input.mimeType==='audio/wav'?binary.length>=44&&binary.slice(0,4)==='RIFF'&&binary.slice(8,12)==='WAVE':binary.slice(4,8)==='ftyp';if(binary.length<16||binary.length>MAX_AUDIO||!signature)throw new Problem(400,'Invalid recording container.');return Uint8Array.from(binary,c=>c.charCodeAt(0));}
export function createHandler(config,{fetcher=fetch,provider,logger=()=>{}}={}){
    const allowed=new Set((config.allowedEmails||[]).map(x=>x.trim().toLowerCase()).filter(Boolean));
    const speechProvider=config.sttProvider||'openai';
    const speechKeyConfigured=Boolean(speechProvider==='groq'?config.groqApiKey:config.apiKey);
    const ready=Boolean(config.apiKey&&speechKeyConfigured&&config.supabaseUrl&&config.publishableKey&&allowed.size);
    const speech=provider||createProvider({apiKey:config.apiKey,groqApiKey:config.groqApiKey,sttProvider:speechProvider,sttModel:config.sttModel||'gpt-transcribe',cleanupModel:config.cleanupModel||'gpt-6.1-terra',rewriteEffort:config.rewriteEffort||'none',rewriteServiceTier:config.rewriteServiceTier,sttLanguages:config.sttLanguages||['ml','ta','en']},fetcher);
    return async function handle(req){
        if(req.method==='OPTIONS')return new Response(null,{status:204,headers:cors});
        if(req.method==='GET')return json(200,{status:'ok',service:'flowtype',configured:ready,apiKeyConfigured:Boolean(config.apiKey),allowlistConfigured:Boolean(allowed.size),speechProvider,speechKeyConfigured,groqKeyConfigured:Boolean(config.groqApiKey)});
        if(req.method!=='POST')return json(405,{error:'Use POST.'});
        try{
            if(!ready)throw new Problem(503,'Cloud voice setup is incomplete.');
            const authorization=req.headers.get('authorization')||'';
            if(!/^Bearer [^\s]+$/.test(authorization))throw new Problem(401,'Sign in first.');
            const auth=await fetcher(config.supabaseUrl+'/auth/v1/user',{headers:{apikey:config.publishableKey,Authorization:authorization},signal:AbortSignal.any([req.signal,AbortSignal.timeout(10000)])});
            if(!auth.ok)throw new Problem(401,'Sign-in expired or invalid.');
            const user=await auth.json();
            if(!user.id||user.is_anonymous||!user.email_confirmed_at||!allowed.has(String(user.email||'').toLowerCase()))throw new Problem(403,'This account is not enabled for voice.');
            if(!String(req.headers.get('content-type')).startsWith('application/json'))throw new Problem(415,'Use JSON.');
            const input=await body(req);const action=input.action||'dictate';const style=input.style||'clean';
            if(!['clean','casual','professional','verbatim'].includes(style))throw new Problem(400,'Invalid writing tone.');
            if(!['dictate','rewrite'].includes(action))throw new Problem(400,'Invalid action.');
            let audio=null,source='';
            if(action==='dictate')audio=audioOf(input);else{source=input.sourceText;if(typeof source!=='string'||!source.trim()||source.length>20000)throw new Problem(400,'Invalid source text.');}
            const quota=await fetcher(config.supabaseUrl+'/rest/v1/rpc/flowtype_claim_quota',{method:'POST',headers:{apikey:config.publishableKey,Authorization:authorization,'Content-Type':'application/json'},body:'{}',signal:AbortSignal.any([req.signal,AbortSignal.timeout(10000)])});
            if(!quota.ok)throw new Problem(503,'Cloud usage control is not configured.');
            if(await quota.json()!==true)throw new Problem(429,'Voice usage limit reached.');
            const controller=new AbortController();let closed=false;
            const signal=AbortSignal.any([req.signal,controller.signal,AbortSignal.timeout(100000)]);
            const encoder=new TextEncoder();let stage=audio?'transcribing':'writing';const started=performance.now();let speechMs=0,rewriteStarted=started;
            const stream=new ReadableStream({start(sink){
                const send=event=>{if(!closed)sink.enqueue(encoder.encode(JSON.stringify(event)+'\n'));};
                (async()=>{try{
                    if(audio){send({type:'status',stage:'transcribing'});source=await speech.transcribe(audio,input.mimeType,input.mimeType==='audio/wav'?'wav':'m4a',signal);speechMs=Math.round(performance.now()-started);}
                    if(!source.trim()){send({type:'error',code:'no_speech'});return;}
                    stage='writing';rewriteStarted=performance.now();send({type:'status',stage:'writing'});
                    const english=await speech.cleanup(source,style,signal,delta=>send({type:'delta',delta}));
                    if(typeof english!=='string'||!english.trim()||english.length>24000)throw new Error('Invalid result');
                    send({type:'complete',rawText:source,text:english,outputLanguage:'en',demo:false,timings:{speechMs,rewriteMs:Math.round(performance.now()-rewriteStarted),totalMs:Math.round(performance.now()-started)}});
                }catch(error){const failure=safeProviderFailure(error);try{logger({event:'flowtype_provider_error',stage,code:failure.code,status:failure.status});}catch{}send({type:'error',code:failure.code,message:failure.message});}finally{audio?.fill(0);if(!closed){closed=true;sink.close();}}})();
            },cancel(){closed=true;controller.abort();audio?.fill(0);}});
            return new Response(stream,{status:200,headers:{...cors,'Content-Type':'application/x-ndjson; charset=utf-8'}});
        }catch(error){return json(error instanceof Problem?error.status:503,{error:error instanceof Problem?error.message:'Cloud voice is unavailable.'});}
    };
}
