package com.flowtype.app

import org.json.JSONObject
import java.io.File
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URL
import java.util.Base64

object SupabaseConfig {
    const val url="https://xaachcvncuuruxjgooik.supabase.co"
    const val publishableKey="sb_publishable_k8FSaW1f27F-ZwhHzoEEnw_WyV96IsJ"
}
interface CloudSessionStore {
    val cloudAccess:String
    val cloudRefresh:String
    val cloudEpoch:Int
    fun saveCloudSession(access:String,refresh:String,epoch:Int)
    fun clearCloudSession()
}
object CloudTokenClock {
    fun needsRefresh(token:String,now:Long=System.currentTimeMillis()/1000):Boolean=try{JSONObject(String(Base64.getUrlDecoder().decode(token.split('.')[1]),Charsets.UTF_8)).optLong("exp",0)<=now+60}catch(_:Exception){true}
}
class SupabaseVoiceClient(private val store:CloudSessionStore,private val open:(URL)->HttpURLConnection={it.openConnection()as HttpURLConnection}) {
    @Volatile private var connection:HttpURLConnection?=null
    @Volatile private var cancelled=false
    fun cancel(){cancelled=true;connection?.disconnect()}
    private fun active(){check(!cancelled){"Cancelled."}}
    fun signIn(email:String,password:String){store.clearCloudSession();val epoch=store.cloudEpoch
        val response=json("/auth/v1/token?grant_type=password",JSONObject().put("email",email.trim()).put("password",password),null)
        active();store.saveCloudSession(response.getString("access_token"),response.getString("refresh_token"),epoch)
    }
    fun signUp(email:String,password:String):Boolean {
        require(password.length>=8) { "Choose a password with at least 8 characters." }
        store.clearCloudSession();val epoch=store.cloudEpoch
        val response=json("/auth/v1/signup",JSONObject().put("email",email.trim()).put("password",password),null)
        active();val access=response.optString("access_token");val refresh=response.optString("refresh_token")
        if(access.isNotBlank()&&refresh.isNotBlank()){store.saveCloudSession(access,refresh,epoch);return true}
        return false
    }
    fun googleEnabled():Boolean=request("/auth/v1/settings",null,null,"GET"){input->JSONObject(input.readBounded(262144).toString(Charsets.UTF_8)).optJSONObject("external")?.optBoolean("google",false)==true}
    fun exchangeGoogle(exchange:GoogleCodeExchange):String {
        active();check(store.cloudEpoch==exchange.epoch){"Cloud account changed. Start Google sign-in again."}
        require(exchange.code.length in 1..2048&&exchange.verifier.matches(Regex("[A-Za-z0-9_-]{43,128}"))){"Invalid Google sign-in response."}
        val response=json("/auth/v1/token?grant_type=pkce",JSONObject().put("auth_code",exchange.code).put("code_verifier",exchange.verifier),null)
        active();val access=response.getString("access_token");val refresh=response.getString("refresh_token");require(access.isNotBlank()&&refresh.isNotBlank()){"Google did not return a cloud session."};store.saveCloudSession(access,refresh,exchange.epoch)
        return response.optJSONObject("user")?.optString("email")?:""
    }
    internal fun liveAccess():String=access()
    private fun access(force:Boolean=false):String=synchronized(authLock){
        active();val token=store.cloudAccess
        if(!force&&token.isNotBlank()&&!CloudTokenClock.needsRefresh(token))return@synchronized token
        val refresh=store.cloudRefresh;require(refresh.isNotBlank()){ "Sign in to PESUDA.AI cloud first." };val epoch=store.cloudEpoch
        val response=json("/auth/v1/token?grant_type=refresh_token",JSONObject().put("refresh_token",refresh),null)
        active();val access=response.getString("access_token");store.saveCloudSession(access,response.getString("refresh_token"),epoch);access
    }
    private fun <T> request(path:String,body:JSONObject?,token:String?,method:String="POST",read:(InputStream)->T):T{
        active();val conn=open(URL(SupabaseConfig.url+path));connection=conn;val bytes=body?.toString()?.toByteArray(Charsets.UTF_8)
        try{conn.requestMethod=method;conn.instanceFollowRedirects=false;conn.connectTimeout=15000;conn.readTimeout=100000;conn.doOutput=bytes!=null
            conn.setRequestProperty("apikey",SupabaseConfig.publishableKey);conn.setRequestProperty("Content-Type","application/json");conn.setRequestProperty("Accept","application/x-ndjson, application/json")
            if(token!=null)conn.setRequestProperty("Authorization","Bearer $token")
            if(bytes!=null){conn.setFixedLengthStreamingMode(bytes.size);conn.outputStream.use{active();it.write(bytes)}};active()
            val code=conn.responseCode
            if(code !in 200..299)throw CloudHttpError(code,when(code){401->"Cloud sign-in expired or invalid. Sign in again.";403->"Your cloud account is not enabled for voice yet. Ask the project owner to enable it.";404->"The Supabase voice function is not deployed yet.";429->"Cloud usage limit reached. Please wait before trying again.";400->"Cloud sign-in or request failed. Check your details.";else->"Cloud voice is unavailable. Check backend setup and try again."})
            return conn.inputStream.use{read(LimitedInput(it,4*1024*1024))}
        }finally{bytes?.fill(0);conn.disconnect();connection=null}
    }
    private fun json(path:String,body:JSONObject,token:String?):JSONObject=request(path,body,token){input->JSONObject(input.readBounded(262144).toString(Charsets.UTF_8))}
    fun transcribe(file:File,style:String,progress:(String,String?)->Unit):Dictation{
        require(file.length()in 16..(8L*1024*1024)){"Empty recording or recording too large."};val bytes=file.readBytes()
        val body=try{JSONObject().put("action","dictate").put("audioBase64",Base64.getEncoder().encodeToString(bytes)).put("mimeType","audio/mp4").put("style",style)}finally{bytes.fill(0)}
        return voice(body,progress)
    }
    fun rewrite(source:String,style:String,progress:(String,String?)->Unit):String{
        require(source.isNotBlank()&&source.length<=20000){"No source text to rewrite."};return voice(JSONObject().put("action","rewrite").put("sourceText",source).put("style",style),progress).text
    }
    private fun voice(body:JSONObject,progress:(String,String?)->Unit):Dictation{
        val epoch=store.cloudEpoch
        fun call(token:String):Dictation=request("/functions/v1/flowtype",body,token){input->
            var received=0;var complete:Dictation?=null
            input.bufferedReader(Charsets.UTF_8).use{reader->while(true){active();check(store.cloudEpoch==epoch){"Cloud account changed. Please record again."};val line=reader.readLine()?:break;received+=line.length;require(received<=4*1024*1024&&line.length<=262144){"Cloud response too large."};if(line.isBlank())continue;val item=JSONObject(line)
                when(item.optString("type")){"status"->progress(item.optString("stage"),null);"delta"->progress("delta",item.optString("delta"));"error"->throw IllegalStateException("Cloud transcription or English rewriting failed. Try again or check backend setup.");"complete"->{complete=Dictation(item.optString("rawText"),item.getString("text"),"",false);break}}
            }}
            active();complete?.let{require(it.text.isNotBlank()&&it.text.length<=24000&&it.raw.length<=20000){"Invalid cloud result."}};complete?:throw IllegalStateException("Cloud response interrupted. Please record again.")
        }
        val token=access();return try{call(token)}catch(error:CloudHttpError){if(error.status==401)call(access(true))else throw error}
    }
    private fun InputStream.readBounded(limit:Int):ByteArray{val output=java.io.ByteArrayOutputStream();val buffer=ByteArray(8192);while(true){val size=read(buffer);if(size<0)break;require(output.size()+size<=limit){"Cloud response too large."};output.write(buffer,0,size)};return output.toByteArray()}
    companion object{private val authLock=Any()}
}
class CloudHttpError(val status:Int,message:String):IllegalStateException(message)
