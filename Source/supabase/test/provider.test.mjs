import test from 'node:test';
import assert from 'node:assert/strict';
import {createProvider, ProviderFailure, classifyProviderFailure, safeProviderFailure, inspectProviderAccess} from '../functions/flowtype/provider.mjs';
const config={apiKey:'fixture-private-key',sttModel:'gpt-transcribe',cleanupModel:'gpt-6.1-terra',rewriteEffort:'none',sttLanguages:['ml','ta','en']};
const signal=()=>new AbortController().signal;

test('read-only probe uses fixed OpenAI GET and returns no credentials or account metadata',async()=>{
 let count=0;const result=await inspectProviderAccess(config,async(url,request)=>{count++;assert.equal(url,'https://api.openai.com/v1/models');assert.equal(request.method,'GET');assert.equal(request.redirect,'error');assert.equal(request.body,undefined);assert.equal(request.headers.Authorization,'Bearer '+config.apiKey);return Response.json({data:[{id:config.sttModel,owned_by:'private-owner'},{id:config.cleanupModel}]});});
 assert.equal(count,1);assert.deepEqual(result,{event:'flowtype_provider_check',code:'provider_key_accepted',status:200,speechModelListed:true,englishModelListed:true});assert(!JSON.stringify(result).includes(config.apiKey));assert(!JSON.stringify(result).includes('private-owner'));
});
test('rejected key probe discards the raw provider message',async()=>{const result=await inspectProviderAccess(config,async()=>Response.json({error:{message:config.apiKey,code:'invalid_api_key'}},{status:401}));assert.equal(result.code,'provider_auth');assert.equal(result.status,401);assert(!JSON.stringify(result).includes(config.apiKey));});
test('provider distinguishes credits, model, permission, request and transient limits',()=>{
 for(const [status,code,type,expected] of [[429,'credit_balance_exhausted','','provider_billing'],[429,'project_spend_limit_exceeded','','provider_billing'],[429,'unknown','insufficient_quota','provider_billing'],[404,'model_not_found','','provider_model'],[403,'','','provider_permission'],[400,'invalid_parameter','','provider_request'],[429,'rate_limit_exceeded','','provider_busy'],[500,'','','provider_unavailable']])assert.equal(classifyProviderFailure(status,code,type).code,expected);
});
test('transcription errors preserve safe status and never include response bodies',async()=>{
 const provider=createProvider(config,async()=>Response.json({error:{message:'Incorrect key '+config.apiKey,code:'invalid_api_key'}},{status:401}));await assert.rejects(provider.transcribe(new Uint8Array(32),'audio/mp4','m4a',signal()),error=>error instanceof ProviderFailure&&error.code==='provider_auth'&&error.status===401&&!error.message.includes(config.apiKey));
});
test('unknown and timeout errors are sanitized',()=>{assert.equal(safeProviderFailure(new Error(config.apiKey)).code,'provider_unavailable');const error=new Error(config.apiKey);error.name='TimeoutError';assert.equal(safeProviderFailure(error).code,'provider_timeout');assert(!safeProviderFailure(error).message.includes(config.apiKey));});
test('valid M4A request retains multilingual hints and proper multipart content type',async()=>{
 const provider=createProvider(config,async(url,request)=>{assert.equal(url,'https://api.openai.com/v1/audio/transcriptions');assert(request.body instanceof FormData);assert.deepEqual(request.body.getAll('languages[]'),['ml','ta','en']);assert.equal(request.body.get('model'),config.sttModel);assert.equal(request.headers['Content-Type'],undefined);return Response.json({text:'fixture transcript'});});assert.equal(await provider.transcribe(new Uint8Array(32),'audio/mp4','m4a',signal()),'fixture transcript');
});
