package com.flowtype.app

import android.content.Context
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import okhttp3.*
import okio.ByteString.Companion.toByteString
import org.json.JSONObject
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.abs

// The app sends PCM only to its authenticated relay. Provider keys never enter the APK.
class LiveDictationCapture(
    context:Context,private val settings:Settings,private val style:String,
    private val onStarted:()->Unit,private val onProgress:(String,String?)->Unit,
    private val onComplete:(Dictation)->Unit,private val onError:(String)->Unit
) {
    private val executor=Executors.newFixedThreadPool(3)
    private val pending=LiveAudioBuffer()
    private val timers=Executors.newSingleThreadScheduledExecutor()
    private val terminal=AtomicBoolean(false);private val stopping=AtomicBoolean(false);private val lock=Any()
    private val cloud=SupabaseVoiceClient(settings);private val epoch=settings.cloudEpoch
    private val http=OkHttpClient.Builder().connectTimeout(15,TimeUnit.SECONDS).readTimeout(0,TimeUnit.SECONDS).pingInterval(10,TimeUnit.SECONDS).retryOnConnectionFailure(false).followRedirects(false).followSslRedirects(false).build()
    @Volatile private var socket:WebSocket?=null
    @Volatile private var recorder:AudioRecord?=null
    @Volatile private var started=false
    @Volatile var isReady=false;private set
    @Volatile var amplitude=0f;private set
    private var received=0;private var previewLength=0
    private val setupDeadline=timers.schedule({fail("Live speech could not connect. Please try again.")},15,TimeUnit.SECONDS)
    init { timers.schedule({fail("Live recording timed out. Please try again.")},110,TimeUnit.SECONDS) }
    fun start(){
        if(!settings.cloudMode||!settings.consent||!settings.credentialReady){fail("Sign in and accept cloud processing first.");return}
        executor.execute{capture()};executor.execute{sendAudio()}
        executor.execute{try{
            require(settings.cloudMode&&settings.consent&&settings.credentialReady){"Sign in and accept cloud processing first."}
            val token=cloud.liveAccess();if(terminal.get())return@execute
            val url=SupabaseConfig.url.replace("https://","wss://")+"/functions/v1/flowtype-live?style="+java.net.URLEncoder.encode(style,"UTF-8")
            val request=Request.Builder().url(url).header("Authorization","Bearer $token").header("apikey",SupabaseConfig.publishableKey).build()
            socket=http.newWebSocket(request,object:WebSocketListener(){
                override fun onMessage(webSocket:WebSocket,text:String){
                    if(terminal.get())return
                    try{
                        check(settings.cloudEpoch==epoch){"Cloud account changed. Please record again."}
                        received+=text.length;require(received<=4*1024*1024&&text.length<=262144){"Live response too large."}
                        val item=JSONObject(text)
                        when(item.optString("type")){
                            "ready"->{check(!isReady);setupDeadline.cancel(false);isReady=true;pending.ready();onProgress("connected",null)}
                            "transcript"->{val value=item.optString("text");require(value.length<=20000);onProgress("transcript",value)}
                            "status"->onProgress(item.optString("stage"),null)
                            "delta"->{val delta=item.optString("delta");previewLength+=delta.length;require(previewLength<=24000);onProgress("delta",delta)}
                            "error"->fail(item.optString("message","Live speech failed. Please try again."))
                            "complete"->{check(stopping.get());val result=Dictation(item.optString("rawText"),item.getString("text"),"",false);require(result.text.isNotBlank()&&result.text.length<=24000&&result.raw.length<=20000);if(terminal.compareAndSet(false,true)){try{onComplete(result)}finally{release()}}}
                        }
                    }catch(_:Exception){fail("Live speech was interrupted. Please record again.")}
                }
                override fun onFailure(webSocket:WebSocket,t:Throwable,response:Response?){fail(if(response?.code==401)"Cloud sign-in expired. Sign in again."else "Live speech connection failed. Please try again.")}
                override fun onClosed(webSocket:WebSocket,code:Int,reason:String){if(!terminal.get())fail("Live connection ended. Please record again.")}
            })
            if(terminal.get())socket?.cancel()
        }catch(_:Exception){fail("Live speech could not connect. Check cloud sign-in and internet.")}}
    }
    @Suppress("MissingPermission")
    private fun capture(){
        var capture:AudioRecord?=null
        try{
            val size=AudioRecord.getMinBufferSize(24000,AudioFormat.CHANNEL_IN_MONO,AudioFormat.ENCODING_PCM_16BIT)
            require(size>0){"Live microphone format unavailable."}
            capture=AudioRecord.Builder().setAudioSource(MediaRecorder.AudioSource.VOICE_RECOGNITION).setAudioFormat(AudioFormat.Builder().setSampleRate(24000).setChannelMask(AudioFormat.CHANNEL_IN_MONO).setEncoding(AudioFormat.ENCODING_PCM_16BIT).build()).setBufferSizeInBytes(maxOf(size*2,9600)).build()
            check(capture.state==AudioRecord.STATE_INITIALIZED)
            synchronized(lock){if(terminal.get()||stopping.get())return;recorder=capture;capture.startRecording();started=true}
            onStarted();val buffer=ByteArray(4800);var total=0
            try{
                while(!terminal.get()&&!stopping.get()){
                    val count=capture.read(buffer,0,buffer.size,AudioRecord.READ_BLOCKING)
                    if(terminal.get())break
                    if(count<=0&&stopping.get())break
                    check(count>0&&count%2==0&&settings.cloudEpoch==epoch)
                    total+=count;require(total<=24000*2*60)
                    var peak=0;for(i in 0 until count step 2){val sample=((buffer[i].toInt()and 255)or(buffer[i+1].toInt()shl 8)).toShort().toInt();peak=maxOf(peak,abs(sample))};amplitude=peak/32768f
                    pending.append(buffer,count)
                }
            }finally{buffer.fill(0)}
            if(stopping.get()&&!terminal.get()){
                check(total>=4800){"Recording too short."}
                pending.finish()
            }
        }catch(_:Exception){if(!terminal.get())fail("Live recording failed. Check your microphone or turn off live mode to use recorded speech.")}
        finally{synchronized(lock){try{capture?.stop()}catch(_:Exception){};capture?.release();if(recorder===capture)recorder=null};amplitude=0f}
    }
    private fun sendAudio(){
        try{
            while(!terminal.get()){
                val bytes=pending.take()
                if(bytes==null){check(socket?.send("{\"type\":\"finish\"}")==true);return}
                try{val active=socket?:error("Live socket missing");while(!terminal.get()&&active.queueSize()>96000)Thread.sleep(10);if(terminal.get())return;check(active.send(bytes.toByteString()))}finally{bytes.fill(0)}
            }
        }catch(_:Exception){if(!terminal.get())fail("Live audio connection failed. Please try again.")}
    }
    fun finish(){
        if(terminal.get()||!stopping.compareAndSet(false,true))return
        if(!started){fail("Live microphone is still connecting. Please try again.");return}
        synchronized(lock){try{recorder?.stop()}catch(_:Exception){}}
        if(!terminal.get())try{timers.schedule({fail("Live speech did not finish. Please try again.")},30,TimeUnit.SECONDS)}catch(_:java.util.concurrent.RejectedExecutionException){}
    }
    private fun fail(message:String){if(terminal.compareAndSet(false,true)){try{onError(message)}finally{release()}}}
    private fun release(){stopping.set(true);pending.cancel();cloud.cancel();synchronized(lock){try{recorder?.stop()}catch(_:Exception){}};socket?.cancel();timers.shutdownNow();executor.shutdownNow();http.dispatcher.executorService.shutdown();http.connectionPool.evictAll()}
    fun cancel(){if(terminal.compareAndSet(false,true))release()}
}
