package com.flowtype.app

import android.Manifest
import android.app.*
import android.content.*
import android.content.pm.PackageManager
import android.media.MediaRecorder
import android.os.*
import android.view.*
import android.widget.*
import java.io.File
import java.lang.ref.WeakReference
import java.util.concurrent.Executors

class CaptureActivity: Activity() {
    private val main=Handler(Looper.getMainLooper());private val executor=Executors.newSingleThreadExecutor();private val gate=CaptureGate()
    private var recorder:MediaRecorder?=null;private var audio:File?=null;private var client:DictationClient?=null;private var rewriter:DirectOpenAiClient?=null;private var cloudRewriter:SupabaseVoiceClient?=null
    private var live:LiveDictationCapture?=null;private var liveToken:Int?=null;private var liveText=""
    private lateinit var pill:RecordingPill;private var card:VoiceResultCard?=null
    private lateinit var panelHost:FloatingPanelHost
    private var anchor=FloatingAnchor()
    private var restoreIcon=false
    private var restoreGeneration=-1
    private var source="";private var result="";private var tone="clean";private var began=0L;private var resumed=false
    private var insertionSession=-1L
    private val refreshApply=object:Runnable{override fun run(){if(gate.state==CaptureState.RESULT&&!isFinishing){card?.applyAvailability(FloatingInsertion.status(insertionSession));main.postDelayed(this,1000)}}}
    private val tick=object:Runnable {override fun run(){if(gate.state==CaptureState.RECORDING){val elapsed=SystemClock.elapsedRealtime()-began;pill.caption.text=if(live!=null&&liveText.isNotBlank())liveText else if(live?.isReady==false)"${elapsed/1000}s · connecting" else "${elapsed/1000}s / 60s";pill.wave.amplitude=live?.amplitude?:try{(recorder?.maxAmplitude?:0)/32767f}catch(_:Exception){0f};if(elapsed>=60000)stopRecording() else main.postDelayed(this,80)}}}
    override fun onCreate(savedInstanceState:Bundle?){super.onCreate(savedInstanceState);active=WeakReference(this)
        window.setBackgroundDrawable(android.graphics.drawable.ColorDrawable(android.graphics.Color.TRANSPARENT));window.clearFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);window.addFlags(WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL)
        setFinishOnTouchOutside(false)
        insertionSession=intent.getLongExtra(INSERTION_SESSION,-1L)
        if(savedInstanceState!=null)FloatingInsertion.end(insertionSession)
        cacheDir.listFiles()?.filter{it.name.startsWith("overlay-dictation-")}?.forEach{it.delete()}
        anchor=FloatingAnchor(intent.getFloatExtra(ANCHOR_X,.92f),intent.getFloatExtra(ANCHOR_Y,.5f)).safe();restoreIcon=intent.getBooleanExtra(RESTORE_ICON,false);restoreGeneration=intent.getIntExtra(ShakeOverlayService.CAPTURE_GENERATION,-1);panelHost=FloatingPanelHost(this,anchor)
        showPill()
    }
    private fun showPill(){pill=RecordingPill(this,{closeCapture()},{stopRecording()});panelHost.show(pill,FloatingSizes.recorderWidth)}
    override fun onConfigurationChanged(config:android.content.res.Configuration){super.onConfigurationChanged(config);FloatingInsertion.invalidate(insertionSession,"The screen rotated. Select the field and record again, or use COPY.");window.decorView.post{panelHost.position()}}
    override fun onResume(){super.onResume();resumed=true;window.decorView.post{if(resumed&&hasWindowFocus()&&gate.state==CaptureState.IDLE)startRecording()}}
    override fun onWindowFocusChanged(hasFocus:Boolean){super.onWindowFocusChanged(hasFocus);if(hasFocus&&resumed&&gate.state==CaptureState.IDLE)startRecording()}
    private fun startRecording(){
        val settings=Settings(this)
        if(!settings.consent||!settings.credentialReady||checkSelfPermission(Manifest.permission.RECORD_AUDIO)!=PackageManager.PERMISSION_GRANTED){Toast.makeText(this,"Open PESUDA.AI to finish setup and microphone permission.",Toast.LENGTH_LONG).show();startActivity(Intent(this,MainActivity::class.java));closeCapture();return}
        if(!gate.start())return
        if(settings.cloudMode&&settings.liveMode){startLive(settings);return}
        try{
            audio?.delete();val file=File.createTempFile("overlay-dictation-",".m4a",cacheDir);audio=file
            @Suppress("DEPRECATION") val capture=if(Build.VERSION.SDK_INT>=31)MediaRecorder(this)else MediaRecorder()
            recorder=capture;capture.setAudioSource(MediaRecorder.AudioSource.MIC);capture.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4);capture.setAudioEncoder(MediaRecorder.AudioEncoder.AAC);capture.setAudioSamplingRate(44100);capture.setAudioEncodingBitRate(64000);capture.setOutputFile(file.absolutePath);capture.prepare();capture.start();began=SystemClock.elapsedRealtime();main.post(tick)
        }catch(_:Exception){releaseRecorder();gate.process()?.let{gate.fail(it)};error("Microphone unavailable. Check permission or another recording app.")}
    }
    private fun releaseRecorder():Boolean{main.removeCallbacks(tick);val capture=recorder?:return false;recorder=null;var valid=true;try{capture.stop()}catch(_:Exception){valid=false}finally{capture.release()};return valid}
    private fun startLive(settings:Settings){
        liveText="";liveToken=null;pill.caption.text="Connecting live…"
        lateinit var request:LiveDictationCapture
        request=LiveDictationCapture(this,settings,tone,{main.post{if(live===request&&gate.state==CaptureState.RECORDING){began=SystemClock.elapsedRealtime();main.post(tick)}}},{stage,delta->main.post{if(live===request){if(stage=="transcript"&&gate.state==CaptureState.RECORDING)liveText=delta?:"" else liveToken?.let{progress(it,stage,delta)}}}},{response->main.post{if(live===request){liveToken?.let{if(gate.complete(it)){source=response.raw;result=response.text;live=null;showCard(result,false)}}}}},{message->main.post{if(live===request){main.removeCallbacks(tick);live=null;val token=liveToken?:gate.process();if(token!=null&&gate.fail(token))error(message)}}})
        live=request;request.start()
    }
    private fun stopRecording(){if(gate.state!=CaptureState.RECORDING)return
        live?.let{request->main.removeCallbacks(tick);liveToken=gate.process()?:return;showCard("",true);request.finish();return}
        val valid=releaseRecorder();val token=gate.process()?:return;val file=audio
        if(!valid||file==null||file.length()<16){gate.fail(token);error("Recording too short. Please try again.");return}
        showCard("",true);val request=DictationClient();client=request
        executor.execute{try{val response=request.transcribe(file,Settings(this),tone){stage,delta->progress(token,stage,delta)};main.post{if(gate.complete(token)){source=response.raw;result=response.text;if(result.isBlank())error(response.warning.ifBlank{"No speech detected. Try again."})else showCard(result,false)}}}catch(e:Exception){main.post{if(gate.fail(token))error(e.message?:"Could not process this recording.")}}finally{if(Settings(this).directMode||Settings(this).cloudMode)file.delete()}}
    }
    private fun progress(token:Int,stage:String,delta:String?){main.post{if(gate.current(token)){card?.caption?.text=if(stage=="transcribing")"Recognizing speech…" else if(stage=="writing")"Writing English…" else "English preview · finishing…";if(stage=="delta")card?.text?.append(delta?:"")}}}
    private fun showCard(value:String,busy:Boolean){
        val view=VoiceResultCard(this,{closeCapture()},{editResult()},{copyResult()},{selected->changeTone(selected)},editable=true,apply={applyResult()});card=view;view.selectTone(tone);view.text.text=value;view.busy(busy);view.caption.text=if(busy)"Recognizing speech…"else"English · review before applying or copying"
        view.text.addTextChangedListener(object:android.text.TextWatcher{
            override fun beforeTextChanged(s:CharSequence?,start:Int,count:Int,after:Int){}
            override fun onTextChanged(s:CharSequence?,start:Int,before:Int,count:Int){if(gate.state==CaptureState.RESULT){result=s?.toString()?:"";source=result}}
            override fun afterTextChanged(s:android.text.Editable?){}
        })
        if(!busy)view.applyAvailability(FloatingInsertion.status(insertionSession))
        panelHost.show(view,FloatingSizes.resultWidth);main.removeCallbacks(refreshApply);if(!busy)main.postDelayed(refreshApply,1000)
    }
    private fun changeTone(selected:String){if(selected==tone||gate.state!=CaptureState.RESULT)return
        val settings=Settings(this);if(!settings.directMode&&!settings.cloudMode){Toast.makeText(this,"Tone changes currently need phone-only mode. Record again to use another server style.",Toast.LENGTH_LONG).show();return}
        val token=gate.revise()?:return;tone=selected;showCard("",true);val request=DirectOpenAiClient();rewriter=request;val cloud=SupabaseVoiceClient(settings);cloudRewriter=cloud
        executor.execute{try{val english=if(settings.cloudMode)cloud.rewrite(source,selected){stage,delta->progress(token,stage,delta)}else request.rewrite(source,DirectConfig(settings.apiKey,selected)){stage,delta->progress(token,stage,delta)};main.post{if(gate.complete(token)){result=english;showCard(result,false)}}}catch(e:Exception){main.post{if(gate.fail(token))error(e.message?:"Could not change the tone.")}}}
    }
    private fun editResult(){if(gate.state!=CaptureState.RESULT)return;val input=EditText(this).apply{setText(result);filters=arrayOf(android.text.InputFilter.LengthFilter(20000));minLines=3;maxLines=8;inputType=android.text.InputType.TYPE_CLASS_TEXT or android.text.InputType.TYPE_TEXT_FLAG_MULTI_LINE}
        AlertDialog.Builder(this).setTitle("Edit English").setView(input).setNegativeButton("Cancel",null).setPositiveButton("Apply"){_,_->result=input.text.toString();source=result;card?.text?.text=result}.show()
    }
    private fun copyResult(){if(gate.state!=CaptureState.RESULT)return;result=card?.text?.text?.toString()?:result;val clip=ClipData.newPlainText("PESUDA.AI",result);clip.description.extras=PersistableBundle().apply{putBoolean("android.content.extra.IS_SENSITIVE",true)};(getSystemService(CLIPBOARD_SERVICE)as ClipboardManager).setPrimaryClip(clip);Toast.makeText(this,"Copied",Toast.LENGTH_SHORT).show()}
    private fun applyResult(){
        if(gate.state!=CaptureState.RESULT)return
        result=card?.text?.text?.toString()?:result
        val outcome=FloatingInsertion.apply(insertionSession,result)
        if(outcome.success){Toast.makeText(this,"Applied",Toast.LENGTH_SHORT).show();closeCapture()}
        else{card?.applyAvailability(ApplyAvailability(false,outcome.message));Toast.makeText(this,outcome.message,Toast.LENGTH_LONG).show()}
    }
    private fun error(message:String){FloatingInsertion.end(insertionSession);val root=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL;setPadding(dip(20),dip(20),dip(20),dip(16));background=voiceBackground(this@CaptureActivity,VoiceColors.body,24,true)};root.addView(TextView(this).apply{text=message;textSize=16f;setTextColor(VoiceColors.ink)});root.addView(voiceButton(this,"Try again",true){insertionSession=FloatingInsertion.begin();source="";result="";showPill();if(gate.state==CaptureState.RESULT||gate.state==CaptureState.ERROR)startRecording()});root.addView(voiceButton(this,"Close",false){closeCapture()});panelHost.show(root,FloatingSizes.errorWidth)}
    private fun closeCapture(){FloatingInsertion.end(insertionSession);gate.cancel();live?.cancel();live=null;releaseRecorder();client?.cancel();rewriter?.cancel();cloudRewriter?.cancel();audio?.delete();audio=null;finish()}
    override fun onPause(){super.onPause();resumed=false;if(!isFinishing)closeCapture()}
    override fun onDestroy(){FloatingInsertion.end(insertionSession);gate.cancel();live?.cancel();live=null;releaseRecorder();client?.cancel();rewriter?.cancel();cloudRewriter?.cancel();audio?.delete();executor.shutdownNow();main.removeCallbacksAndMessages(null);if(active?.get()===this)active=null;source="";result="";if(restoreIcon)ShakeOverlayService.restoreAfterCapture(restoreGeneration);super.onDestroy()}
    companion object{const val INSERTION_SESSION="floating_insertion_session";const val ANCHOR_X="mic_anchor_x";const val ANCHOR_Y="mic_anchor_y";const val RESTORE_ICON="restore_mic_icon";fun isOpen()=active?.get()?.isFinishing==false;private var active:WeakReference<CaptureActivity>?=null;fun stopActive(){active?.get()?.let{activity->activity.runOnUiThread{activity.closeCapture()}}}}
}
