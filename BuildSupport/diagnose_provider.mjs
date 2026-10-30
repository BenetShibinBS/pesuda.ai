import fs from 'node:fs';
import {parseEnv} from 'node:util';
const config=parseEnv(fs.readFileSync('D:/FlowType-Windows-Android-MVP/FlowType/backend/.env','utf8'));
for(const model of [config.STT_MODEL||'gpt-transcribe',config.CLEANUP_MODEL||'gpt-6.1-terra']){
 try{const response=await fetch('https://api.openai.com/v1/models/'+encodeURIComponent(model),{headers:{Authorization:'Bearer '+config.OPENAI_API_KEY},redirect:'error',signal:AbortSignal.timeout(20000)});const data=await response.json();console.log(JSON.stringify({model,status:response.status,code:data.error?.code||null,type:data.error?.type||null,accessible:response.ok}));}
 catch(error){console.log(JSON.stringify({model,networkError:error.name,causeCode:error.cause?.code||null}));}
}
