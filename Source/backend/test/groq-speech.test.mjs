import test from 'node:test';
import assert from 'node:assert/strict';
import {createProvider as localProvider} from '../src/provider.mjs';
import {createProvider as cloudProvider} from '../../supabase/functions/flowtype/provider.mjs';
import {createHandler} from '../../supabase/functions/flowtype/handler.mjs';
import {configFromEnv} from '../src/server.mjs';

const config={apiKey:'openai-fixture-private',groqApiKey:'groq-fixture-private',sttModel:'gpt-transcribe',sttLanguages:['ml','ta','en'],cleanupModel:'gpt-6.1-terra',rewriteEffort:'none',rewriteServiceTier:'fast'};
const final={status:'completed',output:[{type:'message',content:[{type:'output_text',text:'What should I work on next?'}]}]};
const signal=()=>new AbortController().signal;

for(const [name,create] of [['local',localProvider],['cloud',cloudProvider]]){
  test(`${name}: Groq receives only its key and audio; OpenAI rewrite remains identical`,async()=>{
    const calls=[];
    const fetcher=async(url,request)=>{
      calls.push({url,...request});
      return Response.json(url.endsWith('/transcriptions')?{text:'source question'}:final);
    };
    const groq=create({...config,sttProvider:'groq',sttUrl:'https://untrusted.invalid'},fetcher);
    for(const [mime,ext] of [['audio/wav','wav'],['audio/mp4','m4a']]){
      const audio=new Uint8Array([1,2,3]);
      assert.equal(await groq.transcribe(audio,mime,ext,signal()),'source question');
      const call=calls.at(-1);
      assert.equal(call.url,'https://api.groq.com/openai/v1/audio/transcriptions');
      assert.equal(call.headers.Authorization,'Bearer '+config.groqApiKey);
      assert.equal(call.headers['Content-Type'],undefined);
      assert.equal(call.redirect,'error');
      assert.equal(call.body.get('model'),'whisper-large-v3-turbo');
      assert.equal(call.body.get('response_format'),'json');
      assert.equal(call.body.get('temperature'),'0');
      assert.equal(call.body.has('language'),false);
      assert.equal(call.body.has('languages[]'),false);
      assert.equal(call.body.has('service_tier'),false);
      assert.equal(call.body.get('file').name,'dictation.'+ext);
      assert.equal(call.body.get('file').type,mime);
      assert.deepEqual(new Uint8Array(await call.body.get('file').arrayBuffer()),audio);
    }
    await groq.cleanup('source question','clean',signal());
    const trialRewrite=calls.at(-1);
    await create(config,fetcher).cleanup('source question','clean',signal());
    const currentRewrite=calls.at(-1);
    assert.equal(trialRewrite.url,'https://api.openai.com/v1/responses');
    assert.equal(trialRewrite.headers.Authorization,'Bearer '+config.apiKey);
    assert.equal(trialRewrite.body,currentRewrite.body);
    assert.equal(trialRewrite.body.includes(config.groqApiKey),false);
  });

  test(`${name}: default stays OpenAI even when a Groq key exists`,async()=>{
    const provider=create(config,async(url,request)=>{
      assert.equal(url,'https://api.openai.com/v1/audio/transcriptions');
      assert.equal(request.headers.Authorization,'Bearer '+config.apiKey);
      assert.equal(request.body.get('model'),'gpt-transcribe');
      assert.deepEqual(request.body.getAll('languages[]'),['ml','ta','en']);
      return Response.json({text:'source'});
    });
    assert.equal(await provider.transcribe(new Uint8Array(32),'audio/wav','wav',signal()),'source');
    assert.throws(()=>create({...config,sttProvider:'unknown'}),/STT_PROVIDER/);
  });

  test(`${name}: Groq errors and free-tier limits never retry or fall back to paid speech`,async()=>{
    for(const [status,code,expected] of [[401,'invalid_api_key','groq_auth'],[403,'','groq_permission'],[404,'model_not_found','groq_model'],[400,'invalid_request','groq_request'],[429,'rate_limit_exceeded','groq_busy'],[429,'insufficient_quota','groq_billing'],[503,'','groq_unavailable']]){
      let calls=0;
      const provider=create({...config,sttProvider:'groq'},async()=>{calls++;return Response.json({error:{code,message:config.groqApiKey+' '+config.apiKey}},{status});});
      await assert.rejects(()=>provider.transcribe(new Uint8Array(32),'audio/wav','wav',signal()),error=>error.code===expected&&!error.message.includes('fixture-private'));
      assert.equal(calls,1);
    }
    let calls=0;
    const timeout=create({...config,sttProvider:'groq'},async()=>{calls++;throw new DOMException('private transport detail','TimeoutError');});
    await assert.rejects(()=>timeout.transcribe(new Uint8Array(32),'audio/wav','wav',signal()),error=>error.code==='groq_timeout'&&!error.message.includes('private transport'));
    assert.equal(calls,1);
    const missing=create({...config,sttProvider:'groq',groqApiKey:''},async()=>{throw Error('must not fetch');});
    await assert.rejects(()=>missing.transcribe(new Uint8Array(32),'audio/wav','wav',signal()),error=>error.code==='groq_config');
  });
}

test('local live Groq setup requires its own server key and retains the OpenAI rewrite key',()=>{
  const env={AUTH_SECRET:'fixture-only-secret-at-least-32-characters',OPENAI_API_KEY:config.apiKey};
  assert.equal(configFromEnv(env).sttProvider,'openai');
  assert.throws(()=>configFromEnv({...env,STT_PROVIDER:'groq'}),/GROQ_API_KEY/);
  assert.throws(()=>configFromEnv({...env,STT_PROVIDER:'bad'}),/STT_PROVIDER/);
  const selected=configFromEnv({...env,STT_PROVIDER:'groq',GROQ_API_KEY:config.groqApiKey});
  assert.equal(selected.sttProvider,'groq');assert.equal(selected.apiKey,config.apiKey);assert.equal(selected.groqApiKey,config.groqApiKey);
});

test('cloud trial keeps auth, quota and streaming completion; ignores client provider overrides',async()=>{
  for(const selected of ['openai','groq']){
    const urls=[];let claimed=false;
    const handler=createHandler({...config,sttProvider:selected,supabaseUrl:'https://fixture.supabase.co',publishableKey:'public-fixture',allowedEmails:['owner@example.test']},{fetcher:async(url,request)=>{
      urls.push(url);
      if(url.endsWith('/auth/v1/user'))return Response.json({id:'owner',email:'owner@example.test',email_confirmed_at:'today'});
      if(url.endsWith('/flowtype_claim_quota')){claimed=true;return Response.json(true);}
      assert.equal(claimed,true);
      if(url.endsWith('/transcriptions')){
        assert.equal(url,selected==='groq'?'https://api.groq.com/openai/v1/audio/transcriptions':'https://api.openai.com/v1/audio/transcriptions');
        return Response.json({text:'source question'});
      }
      assert.equal(url,'https://api.openai.com/v1/responses');
      return new Response('data: '+JSON.stringify({type:'response.output_text.delta',delta:'Preview'})+'\n\ndata: '+JSON.stringify({type:'response.completed',response:final})+'\n\n');
    }});
    const health=await(await handler(new Request('https://fixture.supabase.co'))).json();
    assert.equal(health.speechProvider,selected);assert.equal(health.groqKeyConfigured,true);assert.equal(health.configured,true);
    assert.equal(JSON.stringify(health).includes('fixture-private'),false);
    const audio=Buffer.alloc(32044);audio.write('RIFF');audio.write('WAVE',8);
    const response=await handler(new Request('https://fixture.supabase.co',{method:'POST',headers:{Authorization:'Bearer fixture','Content-Type':'application/json'},body:JSON.stringify({audioBase64:audio.toString('base64'),mimeType:'audio/wav',sttProvider:selected==='groq'?'openai':'groq',groqApiKey:'client-must-not-choose'})}));
    const events=(await response.text()).trim().split('\n').map(JSON.parse);
    assert.equal(events.at(-1).type,'complete');assert.equal(events.at(-1).text,'What should I work on next?');assert.equal(events.at(-1).rawText,'source question');
    assert(events.some(x=>x.type==='delta'));assert.equal(urls.length,4);assert(events.at(-1).timings.speechMs>=0);
  }
});

test('missing Groq server key exposes presence only and fails before auth, quota or provider spend',async()=>{
  const handler=createHandler({...config,sttProvider:'groq',groqApiKey:'',supabaseUrl:'https://fixture.supabase.co',publishableKey:'public-fixture',allowedEmails:['owner@example.test']},{fetcher:async()=>{throw Error('must not fetch');}});
  const health=await(await handler(new Request('https://fixture.supabase.co'))).json();
  assert.equal(health.configured,false);assert.equal(health.groqKeyConfigured,false);assert.equal(health.speechKeyConfigured,false);
  assert.equal((await handler(new Request('https://fixture.supabase.co',{method:'POST',body:'{}'}))).status,503);
});
