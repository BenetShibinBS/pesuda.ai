import test from 'node:test';
import assert from 'node:assert/strict';
import {createHandler} from '../functions/flowtype/handler.mjs';
import {ProviderFailure} from '../functions/flowtype/provider.mjs';
const config={supabaseUrl:'https://project.supabase.co',publishableKey:'public-fixture',apiKey:'fixture-provider-value',allowedEmails:['owner@example.test']};
const audio=Buffer.alloc(32);audio.write('ftyp',4);
const payload={action:'dictate',mimeType:'audio/mp4',audioBase64:audio.toString('base64'),style:'clean'};
function setup(options={}){
  const calls=[],audioCalls=[];let transcribed=0,rewritten=0;
  const fetcher=async(url,request)=>{calls.push({url,request});if(url.endsWith('/auth/v1/user'))return new Response(JSON.stringify(options.user||{id:'fixture',email:'owner@example.test',email_confirmed_at:'today'}),{status:options.authStatus||200});if(url.endsWith('/flowtype_claim_quota'))return new Response(JSON.stringify(options.quota!==false),{status:options.quotaStatus||200});throw Error('Unexpected request');};
  const provider={async transcribe(bytes,mime,extension){audioCalls.push({mime,extension,size:bytes.length});transcribed++;if(options.speechFailure)throw options.speechFailure;return options.raw??'Original question';},async cleanup(raw,style,signal,delta){rewritten++;delta('Preview ');if(options.failure)throw options.failure;if(options.fail)throw Error(config.apiKey);return 'What should I do next?';}};
  const handler=createHandler({...config,...options.config},{fetcher,provider,logger:options.logger});
  return{handler,calls,audioCalls,count:()=>({transcribed,rewritten}),post:(body=payload,auth='Bearer fixture')=>handler(new Request('https://project.supabase.co/functions/v1/flowtype',{method:'POST',headers:{'Content-Type':'application/json',...(auth?{Authorization:auth}:{})},body:JSON.stringify(body)}))};
}
test('configuration and authentication fail closed',async()=>{
  const missing=setup({config:{apiKey:''}});assert.equal((await missing.post()).status,503);assert.equal(missing.calls.length,0);
  const none=setup();assert.equal((await none.post(payload,'')).status,401);assert.equal(none.calls.length,0);
  const expired=setup({authStatus:401});assert.equal((await expired.post()).status,401);assert.equal(expired.count().rewritten,0);
});
test('unconfirmed, anonymous and nonallowlisted callers are rejected',async()=>{
  for(const user of [{id:'u',email:'owner@example.test'},{id:'u',email:'owner@example.test',email_confirmed_at:'today',is_anonymous:true},{id:'u',email:'other@example.test',email_confirmed_at:'today'}]){const s=setup({user});assert.equal((await s.post()).status,403);assert.equal(s.calls.length,1);assert.equal(s.count().rewritten,0);}
});
test('invalid audio and tone are rejected before quota and generation',async()=>{
  for(const body of [{...payload,audioBase64:'bad'},{...payload,style:'unknown'},{action:'rewrite',sourceText:'',style:'clean'}]){const s=setup();assert.equal((await s.post(body)).status,400);assert.equal(s.calls.length,1);assert.equal(s.count().rewritten,0);}
});
test('rate limit and missing quota fail without provider calls',async()=>{
  for(const options of [{quota:false},{quotaStatus:404}]){const s=setup(options);assert.equal((await s.post()).status,options.quota===false?429:503);assert.deepEqual(s.count(),{transcribed:0,rewritten:0});}
});
test('authenticated dictate emits preview and canonical English',async()=>{
  const s=setup();const response=await s.post();assert.equal(response.status,200);const events=(await response.text()).trim().split('\n').map(JSON.parse);assert(events.some(x=>x.type==='delta'));assert.equal(events.at(-1).type,'complete');assert.equal(events.at(-1).text,'What should I do next?');assert.equal(s.calls[1].request.headers.Authorization,'Bearer fixture');assert.deepEqual(s.count(),{transcribed:1,rewritten:1});
});
test('tone revision never retranscribes audio',async()=>{const s=setup();const response=await s.post({action:'rewrite',sourceText:'Original',style:'casual'});assert((await response.text()).includes('complete'));assert.deepEqual(s.count(),{transcribed:0,rewritten:1});});
test('failure and silence never emit final results or secret values',async()=>{
  const failed=setup({fail:true});const text=await(await failed.post()).text();assert(text.includes('error'));assert(!text.includes('complete'));assert(!text.includes(config.apiKey));
  const silent=setup({raw:''});const silence=await(await silent.post()).text();assert(silence.includes('no_speech'));assert(!silence.includes('complete'));assert.equal(silent.count().rewritten,0);
});

test('provider failures report the stage and safe code without transcripts, keys or tokens',async()=>{
 for(const stage of ['transcribing','writing']){const logged=[];const error=new ProviderFailure('provider_auth',401);const s=setup({[stage==='transcribing'?'speechFailure':'failure']:error,logger:event=>logged.push(event)});const text=await(await s.post()).text();assert(text.includes('provider_auth'));assert(!text.includes('complete'));assert(!text.includes(config.apiKey));assert(!text.includes('Original question'));assert.deepEqual(logged,[{event:'flowtype_provider_error',stage,code:'provider_auth',status:401}]);}
});


test('Windows WAV follows the same auth quota and canonical English path',async()=>{
 const wav=Buffer.alloc(32044);wav.write('RIFF');wav.write('WAVE',8);const s=setup();const response=await s.post({...payload,mimeType:'audio/wav',audioBase64:wav.toString('base64')});assert.equal(response.status,200);const events=(await response.text()).trim().split('\n').map(JSON.parse);const complete=events.at(-1);assert.equal(complete.type,'complete');assert.equal(complete.text,'What should I do next?');assert(complete.timings.speechMs>=0);assert(complete.timings.totalMs>=complete.timings.speechMs);assert.equal(s.calls.length,2);assert.deepEqual(s.audioCalls,[{mime:"audio/wav",extension:"wav",size:32044}]);
});
test('WAV and M4A container mismatches are rejected before quota',async()=>{
 for(const body of [{...payload,mimeType:'audio/wav'},{...payload,mimeType:'audio/unknown'}]){const s=setup();assert.equal((await s.post(body)).status,400);assert.equal(s.calls.length,1);assert.equal(s.count().transcribed,0)}
});
