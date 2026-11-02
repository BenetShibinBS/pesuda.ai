import test from 'node:test';
import assert from 'node:assert/strict';
import {createProvider as localProvider} from '../src/provider.mjs';
import {createProvider as cloudProvider} from '../../supabase/functions/flowtype/provider.mjs';
import {createHandler} from '../../supabase/functions/flowtype/handler.mjs';
import {configFromEnv} from '../src/server.mjs';

const config={apiKey:'fixture',sttModel:'gpt-transcribe',cleanupModel:'gpt-6.1-terra',rewriteEffort:'none'};
const final={status:'completed',output:[{type:'message',content:[{type:'output_text',text:'What should I do next?'}]}]};
const signal=()=>new AbortController().signal;

for(const [name,create] of [['local',localProvider],['cloud',cloudProvider]]){
  test(`${name}: Fast mode changes only the rewrite tier and never speech processing`,async()=>{
    const requests=[];
    for(const tier of [undefined,'default','fast']){
      const provider=create({...config,rewriteServiceTier:tier},async(url,request)=>{
        requests.push({url,body:request.body instanceof FormData?request.body:JSON.parse(request.body)});
        return Response.json(url.endsWith('/transcriptions')?{text:'source'}:final);
      });
      await provider.transcribe(new Uint8Array(32),'audio/mp4','m4a',signal());
      assert.equal(await provider.cleanup('source','clean',signal()),'What should I do next?');
    }
    for(const call of requests.filter(x=>x.body instanceof FormData)){
      assert.equal(call.body.get('model'),'gpt-transcribe');
      assert.equal(call.body.has('service_tier'),false);
    }
    const [current,standard,fast]=requests.filter(x=>!(x.body instanceof FormData)).map(x=>x.body);
    assert.equal(Object.hasOwn(current,'service_tier'),false);
    assert.deepEqual(standard,{...current,service_tier:'default'});
    assert.deepEqual(fast,{...current,service_tier:'fast'});
    assert.equal(fast.reasoning.effort,'none');
    assert.equal(fast.store,false);
    assert.throws(()=>create({...config,rewriteServiceTier:'ultrafast'}),/REWRITE_SERVICE_TIER/);
  });
}

test('local setup keeps the existing billing tier unless explicitly configured',()=>{
  const env={AUTH_SECRET:'fixture-only-secret-at-least-32-characters',DEMO_MODE:'true'};
  assert.equal(configFromEnv(env).rewriteServiceTier,'');
  for(const tier of ['default','fast'])assert.equal(configFromEnv({...env,REWRITE_SERVICE_TIER:tier}).rewriteServiceTier,tier);
  assert.throws(()=>configFromEnv({...env,REWRITE_SERVICE_TIER:'typo'}),/REWRITE_SERVICE_TIER/);
});

test('cloud uses the server tier; request fields cannot opt callers into premium billing',async()=>{
  for(const tier of [undefined,'default','fast']){
    let rewrite;
    const handler=createHandler({...config,supabaseUrl:'https://fixture.supabase.co',publishableKey:'public-fixture',allowedEmails:['owner@example.test'],rewriteServiceTier:tier},{fetcher:async(url,request)=>{
      if(url.endsWith('/auth/v1/user'))return Response.json({id:'owner',email:'owner@example.test',email_confirmed_at:'today'});
      if(url.endsWith('/flowtype_claim_quota'))return Response.json(true);
      assert.equal(url,'https://api.openai.com/v1/responses');
      rewrite=JSON.parse(request.body);
      return new Response('data: '+JSON.stringify({type:'response.output_text.delta',delta:'What should I do next?'})+'\n\ndata: '+JSON.stringify({type:'response.completed',response:final})+'\n\n');
    }});
    const response=await handler(new Request('https://fixture.supabase.co/functions/v1/flowtype',{method:'POST',headers:{Authorization:'Bearer fixture','Content-Type':'application/json'},body:JSON.stringify({action:'rewrite',sourceText:'Question',style:'clean',rewriteServiceTier:'fast',service_tier:'fast'})}));
    const events=(await response.text()).trim().split('\n').map(JSON.parse);
    assert.equal(events.at(-1).type,'complete');
    assert.equal(rewrite.service_tier,tier);
    assert.equal(rewrite.stream,true);
    assert.equal(rewrite.model,'gpt-6.1-terra');
  }
});
