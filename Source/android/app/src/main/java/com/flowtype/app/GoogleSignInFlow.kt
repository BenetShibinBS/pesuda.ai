package com.flowtype.app

import java.net.URI
import java.net.URLEncoder
import java.net.URLDecoder
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64

data class PendingGoogleSignIn(val verifier:String,val state:String,val created:Long,val epoch:Int,val project:String)
data class GoogleCodeExchange(val code:String,val verifier:String,val epoch:Int)
interface GoogleSignInStore:CloudSessionStore {
    fun pendingGoogleSignIn():PendingGoogleSignIn?
    fun saveGoogleSignIn(flow:PendingGoogleSignIn)
    fun clearGoogleSignIn()
}

/** Only an app-initiated, unexpired PKCE transaction may accept a callback. */
class GoogleSignInFlow(private val store:GoogleSignInStore,private val now:()->Long={System.currentTimeMillis()},private val random:SecureRandom=SecureRandom()) {
    fun begin():String=synchronized(lock){
        store.clearCloudSession()
        val flow=PendingGoogleSignIn(secret(),secret(),now(),store.cloudEpoch,SupabaseConfig.url)
        store.saveGoogleSignIn(flow)
        val redirect=callback+"?flow_state="+flow.state
        SupabaseConfig.url+"/auth/v1/authorize?provider=google&redirect_to="+encode(redirect)+"&code_challenge="+challenge(flow.verifier)+"&code_challenge_method=s256&prompt=select_account"
    }
    fun consume(callbackUrl:String):GoogleCodeExchange=synchronized(lock){
        require(callbackUrl.length<=8192){invalid}
        val uri=try{URI(callbackUrl)}catch(_:Exception){throw IllegalArgumentException(invalid)}
        require(uri.scheme=="com.flowtype.app"&&uri.rawAuthority=="auth"&&uri.rawPath=="/google"&&uri.userInfo==null&&uri.port==-1){invalid}
        val flow=store.pendingGoogleSignIn()?:throw IllegalStateException("Google sign-in was not started on this phone. Tap Continue with Google again.")
        if(flow.project!=SupabaseConfig.url||flow.epoch!=store.cloudEpoch||now()<flow.created||now()-flow.created>600000){store.clearGoogleSignIn();throw IllegalStateException("Google sign-in expired. Please try again.")}
        val query=parameters(uri.rawQuery)
        require(query["flow_state"]?.let{MessageDigest.isEqual(it.toByteArray(Charsets.UTF_8),flow.state.toByteArray(Charsets.UTF_8))}==true){invalid}
        val fragment=parameters(uri.rawFragment)
        require(!query.containsKey("access_token")&&!query.containsKey("refresh_token")&&!fragment.containsKey("access_token")&&!fragment.containsKey("refresh_token")){invalid}
        if(query.containsKey("error")||fragment.containsKey("error")){store.clearGoogleSignIn();throw IllegalStateException("Google sign-in was cancelled or declined. Please try again.")}
        require(uri.rawFragment.isNullOrEmpty()){invalid}
        val code=query["code"]?:throw IllegalArgumentException(invalid)
        require(code.length in 1..2048&&code.none{it.isWhitespace()||it.code<32||it.code==127}){invalid}
        store.clearGoogleSignIn() // single use, even if the subsequent network exchange fails
        GoogleCodeExchange(code,flow.verifier,flow.epoch)
    }
    private fun secret():String=ByteArray(32).also{random.nextBytes(it)}.let{Base64.getUrlEncoder().withoutPadding().encodeToString(it)}
    private fun parameters(raw:String?):Map<String,String>{
        if(raw.isNullOrEmpty())return emptyMap()
        val values=linkedMapOf<String,String>()
        for(part in raw.split('&')){val pair=part.split('=',limit=2);val key=decode(pair[0]);require(!values.containsKey(key)){invalid};values[key]=decode(pair.getOrElse(1){""})}
        return values
    }
    private fun decode(value:String):String=try{URLDecoder.decode(value,"UTF-8")}catch(_:Exception){throw IllegalArgumentException(invalid)}
    companion object {
        const val callback="com.flowtype.app://auth/google"
        private const val invalid="Invalid Google sign-in response. Please start again from PESUDA.AI."
        private val lock=Any()
        private fun encode(value:String)=URLEncoder.encode(value,"UTF-8")
        fun challenge(verifier:String):String=Base64.getUrlEncoder().withoutPadding().encodeToString(MessageDigest.getInstance("SHA-256").digest(verifier.toByteArray(Charsets.US_ASCII)))
    }
}
