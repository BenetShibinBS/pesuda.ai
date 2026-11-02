import test from 'node:test';
import assert from 'node:assert/strict';
import {LiveSession,LIVE_MODEL,MAX_PCM_BYTES} from '../functions/flowtype-live/session.mjs';
import {createLiveHandler} from '../functions/flowtype-live/handler.mjs';
const tick=()=>new Promise(resolve=>setImmediate(resolve));
async function fixture(options={}){
  const events=[],sent=[],timers=[],logs=[];let closed=0,rewrites=0,receiver;let rewriteSignal;
  const upstream={bufferedAmount:0,send:text=>sent.push(JSON.parse(text)),close:()=>{}};
  const session=new LiveSession({send:event=>events.push(event),close:()=>closed++,dial:async callback=>{receiver=callback;return upstream;},rewrite:async(source,style,signal,delta)=>{rewrites++;rewriteSignal=signal;return options.rewrite?options.rewrite(source,style,signal,delta):(delta('Good '),'Good English.');},now:()=>100,schedule:(fn,ms)=>{timers.push({fn,ms});return timers.length;},unschedule:()=>{},logger:event=>logs.push(event),...options.session});
  await session.start();
  const event=value=>receiver(value);
  const ready=()=>event({type:'session.updated'});
  const finish=()=>{session.input(new Uint8Array(4800));session.input('{"type":"finish"}');};
  return{session,upstream,events,sent,timers,logs,event,ready,finish,counts:()=>({closed,rewrites}),signal:()=>rewriteSignal};
}
test('live configuration uses the requested model, PCM24k and supported multilingual hints',async()=>{
  const f=await fixture();const config=f.sent[0];assert.equal(config.type,'session.update');assert.equal(config.session.type,'transcription');assert.deepEqual(config.session.audio.input.format,{type:'audio/pcm',rate:24000});assert.equal(config.session.audio.input.transcription.model,LIVE_MODEL);assert.deepEqual(config.session.audio.input.transcription.languages,['ml','ta','en']);assert.equal(config.session.audio.input.transcription.delay,'low');assert.equal(config.session.audio.input.turn_detection,null);f.ready();assert.equal(f.events[0].type,'ready');f.session.dispose();
});
test('audio and provisional speech arrive before Stop; English waits for the canonical committed item',async()=>{
  const f=await fixture();f.ready();f.session.input(new Uint8Array([1,0,2,0]));assert.equal(f.sent.at(-1).type,'input_audio_buffer.append');assert.equal(f.sent.at(-1).audio,'AQACAA==');
  f.event({type:'conversation.item.input_audio_transcription.delta',item_id:'turn',delta:'Original '});assert.equal(f.events.at(-1).text,'Original ');assert.equal(f.counts().rewrites,0);assert(!f.sent.some(x=>x.type==='input_audio_buffer.commit'));
  f.finish();f.event({type:'input_audio_buffer.committed',item_id:'turn'});f.event({type:'conversation.item.input_audio_transcription.completed',item_id:'wrong',transcript:'Wrong text'});assert.equal(f.counts().rewrites,0);
  f.event({type:'conversation.item.input_audio_transcription.completed',item_id:'turn',transcript:'Original question'});await tick();assert.equal(f.counts().rewrites,1);assert.equal(f.events.at(-1).type,'complete');assert.equal(f.events.at(-1).rawText,'Original question');assert.equal(f.events.at(-1).text,'Good English.');assert.equal(f.events.at(-1).speechModel,LIVE_MODEL);assert.equal(f.counts().closed,1);
});
test('out-of-order completion waits for the matching commit; duplicate final events cannot rewrite twice',async()=>{
  const f=await fixture();f.ready();f.finish();f.event({type:'conversation.item.input_audio_transcription.completed',item_id:'turn',transcript:'Question'});assert.equal(f.counts().rewrites,0);f.event({type:'input_audio_buffer.committed',item_id:'turn'});f.event({type:'conversation.item.input_audio_transcription.completed',item_id:'turn',transcript:'Duplicate'});await tick();assert.equal(f.counts().rewrites,1);assert.equal(f.events.filter(x=>x.type==='complete').length,1);
});
test('cancel aborts an in-flight English rewrite and suppresses later output',async()=>{
  let release;const pending=new Promise(resolve=>{release=resolve;});const f=await fixture({rewrite:async()=>pending});f.ready();f.finish();f.event({type:'input_audio_buffer.committed',item_id:'turn'});f.event({type:'conversation.item.input_audio_transcription.completed',item_id:'turn',transcript:'Question'});f.session.input('{"type":"cancel"}');assert.equal(f.signal().aborted,true);release('Late English');await tick();assert(!f.events.some(x=>x.type==='complete'));assert.equal(f.counts().closed,1);
});
test('late speech-provider errors cannot invalidate a canonical transcript already being rewritten',async()=>{
  let release;const pending=new Promise(resolve=>{release=resolve;});const f=await fixture({rewrite:async()=>pending});f.ready();f.finish();f.event({type:'input_audio_buffer.committed',item_id:'turn'});f.event({type:'conversation.item.input_audio_transcription.completed',item_id:'turn',transcript:'Question'});f.event({type:'error',error:{code:'late-speech-error'}});assert.equal(f.session.closed,false);release('Good English.');await tick();assert.equal(f.events.at(-1).type,'complete');
});
test('untrusted controls, early audio, bad PCM and excess audio fail closed without forwarding arbitrary events',async()=>{
  for(const data of ['{"type":"session.update","model":"other"}',new Uint8Array(3),'bad-json']){
    const f=await fixture();f.ready();f.session.input(data);assert.equal(f.events.at(-1).type,'error');assert.equal(f.counts().closed,1);assert.equal(f.sent.length,1);
  }
  const early=await fixture();early.session.input(new Uint8Array(4800));assert.equal(early.counts().closed,1);
  const cap=await fixture();cap.ready();for(let bytes=0;bytes<MAX_PCM_BYTES;bytes+=16000)cap.session.input(new Uint8Array(16000));cap.session.input(new Uint8Array(2));assert.equal(cap.events.at(-1).type,'error');assert.equal(cap.counts().rewrites,0);
});
test('timeouts, silence, disconnect and rate errors never emit an insertable final result or private details',async()=>{
  const timeout=await fixture();timeout.timers.find(x=>x.ms===15000).fn();assert.equal(timeout.counts().closed,1);
  const silent=await fixture();silent.ready();silent.finish();silent.event({type:'input_audio_buffer.committed',item_id:'turn'});silent.event({type:'conversation.item.input_audio_transcription.completed',item_id:'turn',transcript:''});await tick();assert.equal(silent.events.at(-1).code,'no_speech');assert.equal(silent.counts().rewrites,0);
  const failure=await fixture();failure.ready();failure.event({type:'error',error:{code:'insufficient_quota',type:'insufficient_quota',message:'private provider credential'}});assert.equal(failure.events.at(-1).code,'provider_billing');assert(!JSON.stringify([...failure.events,...failure.logs]).includes('private provider credential'));assert(!failure.events.some(x=>x.type==='complete'));
});
const config={apiKey:'private-fixture',supabaseUrl:'https://fixture.supabase.co',publishableKey:'public-fixture',allowedEmails:['owner@example.test']};
function handlerFixture(options={}){
  const calls=[];let upgraded=0;let socket;
  const handler=createLiveHandler({...config,...options.config},{fetcher:async(url,request)=>{
    calls.push({url,request});if(url.endsWith('/auth/v1/user'))return Response.json(options.user||{id:'owner',email:'owner@example.test',email_confirmed_at:'today'},{status:options.authStatus||200});return Response.json(options.quota!==false,{status:options.quotaStatus||200});
  },upgrade:()=>{upgraded++;socket={readyState:1,bufferedAmount:0,send:()=>{},close:()=>{}};return{socket,response:new Response('upgraded')};},dial:async()=>({send:()=>{},close:()=>{}}),hold:()=>{}});
  const request=(headers={})=>handler(new Request('https://fixture.supabase.co/functions/v1/flowtype-live',{headers:{Upgrade:'websocket',Authorization:'Bearer fixture',...headers}}));
  return{handler,request,calls,upgraded:()=>upgraded,socket:()=>socket};
}
test('live auth and quota checks run before upgrade or provider connection',async()=>{
  for(const [options,headers,status] of [[{}, {Authorization:''},401],[{authStatus:401},{},401],[{user:{id:'u',email:'other@example.test',email_confirmed_at:'today'}},{},403],[{user:{id:'u',email:'owner@example.test',email_confirmed_at:'today',is_anonymous:true}},{},403],[{quota:false},{},429],[{quotaStatus:404},{},503]]){
    const f=handlerFixture(options);assert.equal((await f.request(headers)).status,status);assert.equal(f.upgraded(),0);
  }
  const f=handlerFixture();assert.equal(await(await f.request()).text(),'upgraded');assert.equal(f.upgraded(),1);assert.equal(f.calls.length,2);assert.equal(f.calls[1].request.headers.Authorization,'Bearer fixture');f.socket().onclose();
});
test('public live health contains model and presence flags only; invalid methods and styles cannot spend',async()=>{
  const f=handlerFixture();const health=await(await f.handler(new Request('https://fixture.supabase.co'))).json();assert.equal(health.model,LIVE_MODEL);assert.equal(health.configured,true);assert(!JSON.stringify(health).includes(config.apiKey));assert.equal(f.calls.length,0);
  assert.equal((await f.handler(new Request('https://fixture.supabase.co',{method:'POST',body:'{}'}))).status,405);
  assert.equal((await f.handler(new Request('https://fixture.supabase.co?style=invalid',{headers:{Upgrade:'websocket',Authorization:'Bearer fixture'}}))).status,400);assert.equal(f.calls.length,0);
});
