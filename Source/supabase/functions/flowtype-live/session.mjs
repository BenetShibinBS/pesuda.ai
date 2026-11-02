import {classifyProviderFailure, safeProviderFailure} from '../flowtype/provider.mjs';

export const LIVE_MODEL='gpt-live-transcribe';
export const PCM_RATE=24000;
export const MAX_PCM_BYTES=PCM_RATE*2*60;
const MAX_TEXT=20000;

// One deliberately started recording, one committed turn, one canonical English result.
// Audio and transcripts are held in memory only and are never logged.
export class LiveSession {
  constructor({send,close,dial,rewrite,style='clean',now=()=>performance.now(),schedule=(fn,ms)=>setTimeout(fn,ms),unschedule=id=>clearTimeout(id),logger=()=>{}}){
    Object.assign(this,{send,close,dial,rewrite,style,now,schedule,unschedule,logger});
    this.phase='connecting';this.bytes=0;this.items=new Map();this.controller=new AbortController();this.closed=false;this.expectedClose=false;
    this.deadline=schedule(()=>this.fail('Live recording timed out. Please try again.'),110000);
    this.setupDeadline=schedule(()=>this.fail('Live speech could not connect. Please try again.'),15000);
  }
  async start(){
    try{
      const upstream=await this.dial(event=>this.providerEvent(event),()=>{if(!this.expectedClose&&!this.closed)this.fail('Live speech connection ended. Please record again.');},this.controller.signal);
      if(this.closed){upstream.close();return;}this.upstream=upstream;
      upstream.send(JSON.stringify({type:'session.update',session:{type:'transcription',audio:{input:{format:{type:'audio/pcm',rate:PCM_RATE},transcription:{model:LIVE_MODEL,delay:'low',languages:['ml','ta','en'],prompt:'Colloquial Malayalam, Tamil and English, including mixed-language conversations and workplace dictation.'},turn_detection:null}}}}));
    }catch(error){this.providerFailure(error);}
  }
  emit(event){if(!this.closed){try{this.send(event);}catch{this.dispose();}}}
  input(data){
    if(this.closed)return;
    try{
      if(typeof data==='string'){
        if(data.length>128)throw Error('Invalid live control message.');
        const event=JSON.parse(data);
        if(event.type==='cancel'){this.dispose();return;}
        if(event.type!=='finish'||this.phase!=='recording')throw Error('Invalid live recording state.');
        if(this.bytes<4800)throw Error('Recording too short. Please try again.');
        this.stoppedAt=this.now();this.phase='finishing';
        this.finishDeadline=this.schedule(()=>this.fail('Live speech did not finish. Please try again.'),30000);
        this.upstream.send(JSON.stringify({type:'input_audio_buffer.commit'}));return;
      }
      const bytes=data instanceof Uint8Array?data:data instanceof ArrayBuffer?new Uint8Array(data):null;
      if(this.phase!=='recording'||!bytes||!bytes.length||bytes.length>16384||bytes.length%2)throw Error('Invalid live audio chunk.');
      if(this.bytes+bytes.length>MAX_PCM_BYTES)throw Error('Recording exceeds 60 seconds.');
      if(this.upstream.bufferedAmount>131072)throw Error('Live connection cannot keep up. Please try again.');
      this.bytes+=bytes.length;
      let binary='';for(const byte of bytes)binary+=String.fromCharCode(byte);
      this.upstream.send(JSON.stringify({type:'input_audio_buffer.append',audio:btoa(binary)}));
    }catch(error){this.fail(error instanceof SyntaxError?'Invalid live control message.':error.message||'Live recording failed.');}
  }
  providerEvent(event){
    if(this.closed||this.phase==='rewriting')return;
    try{
      if(event.type==='error'||event.type==='conversation.item.input_audio_transcription.failed'){
        const error=event.error||{};const status=error.code==='invalid_api_key'?401:error.code==='model_not_found'?404:error.type==='insufficient_quota'||error.code==='insufficient_quota'?429:0;
        this.providerFailure(classifyProviderFailure(status,error.code,error.type));return;
      }
      if(event.type==='session.updated'&&this.phase==='connecting'){
        this.unschedule(this.setupDeadline);this.phase='recording';this.emit({type:'ready',model:LIVE_MODEL,sampleRate:PCM_RATE});return;
      }
      if(!['conversation.item.input_audio_transcription.delta','conversation.item.input_audio_transcription.completed','input_audio_buffer.committed'].includes(event.type))return;
      if(typeof event.item_id!=='string'||!event.item_id||event.item_id.length>256)throw Error('Invalid live transcript event.');
      if(event.type==='input_audio_buffer.committed'){
        if(this.phase!=='finishing'||this.committedId)throw Error('Unexpected live audio commit.');
        this.committedId=event.item_id;
      }else{
        if(!this.items.has(event.item_id)){if(this.items.size>=2)throw Error('Unexpected live transcript items.');this.items.set(event.item_id,{partial:'',final:null});}
        const item=this.items.get(event.item_id);
        if(event.type.endsWith('.delta')){
          if(typeof event.delta!=='string'||item.partial.length+event.delta.length>MAX_TEXT)throw Error('Live transcript too long.');
          item.partial+=event.delta;
          if(this.phase==='recording'||this.phase==='finishing')this.emit({type:'transcript',text:item.partial});
        }else{
          if(typeof event.transcript!=='string'||event.transcript.length>MAX_TEXT)throw Error('Invalid final live transcript.');
          item.final=event.transcript.trim();
        }
      }
      const canonical=this.items.get(this.committedId);
      if(this.phase==='finishing'&&canonical?.final!==null&&canonical?.final!==undefined)this.finishTranscript(canonical.final).catch(()=>this.fail('Live speech was interrupted. Please record again.'));
    }catch(error){try{this.logger({event:'flowtype_live_protocol_error',stage:this.phase,eventType:typeof event?.type==='string'&&/^[a-z_.]{1,100}$/.test(event.type)?event.type:'unknown',errorType:error?.name||'Error'});}catch{}this.fail('Live transcript was interrupted. Please record again.');}
  }
  async finishTranscript(source){
    this.phase='rewriting';this.expectedClose=true;this.upstream.close();this.items.clear();
    if(!source){this.fail('No speech detected. Please try again.','no_speech');return;}
    const speechMs=Math.max(0,Math.round(this.now()-this.stoppedAt));const began=this.now();
    this.emit({type:'status',stage:'writing'});
    try{
      const text=await this.rewrite(source,this.style,this.controller.signal,delta=>{
        if(typeof delta!=='string'||(this.outputLength=(this.outputLength||0)+delta.length)>24000)throw Error('English preview too long.');
        this.emit({type:'delta',delta});
      });
      if(this.closed)return;
      if(typeof text!=='string'||!text.trim()||text.length>24000)throw Error('Invalid English result');
      this.emit({type:'complete',rawText:source,text,outputLanguage:'en',demo:false,timings:{speechMs,rewriteMs:Math.round(this.now()-began),totalMs:Math.round(this.now()-this.stoppedAt)},speechProvider:'openai-live',speechModel:LIVE_MODEL});
      this.dispose();
    }catch(error){this.providerFailure(error);}
  }
  providerFailure(error){
    if(this.closed)return;const failure=safeProviderFailure(error);
    try{this.logger({event:'flowtype_live_error',stage:this.phase,code:failure.code,status:failure.status});}catch{}
    this.fail(failure.message,failure.code);
  }
  fail(message,code='live_interrupted'){if(this.closed)return;try{this.emit({type:'error',code,message});}finally{this.dispose();}}
  dispose(){
    if(this.closed)return;this.closed=true;this.controller.abort();this.items.clear();
    for(const timer of [this.deadline,this.setupDeadline,this.finishDeadline])if(timer!==undefined)this.unschedule(timer);
    try{this.upstream?.close();}catch{}try{this.close();}catch{}
  }
}
