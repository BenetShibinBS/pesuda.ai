package com.flowtype.app

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.view.WindowManager
import android.widget.LinearLayout
import android.widget.TextView
import java.util.concurrent.Executors

/** Exported only for the narrow browser callback; it never accepts a token from an Intent. */
class GoogleSignInActivity:Activity() {
    private val io=Executors.newSingleThreadExecutor()
    private var client:SupabaseVoiceClient?=null
    private var attempt:GoogleCodeExchange?=null
    private var done=false
    override fun onCreate(savedInstanceState:Bundle?){
        super.onCreate(savedInstanceState);window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        val settings=Settings(this)
        val root=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL;setPadding(dip(24),dip(40),dip(24),dip(24));setBackgroundColor(VoiceColors.body)}
        root.addView(TextView(this).apply{text="Finishing Google sign-in…";textSize=22f;setTextColor(VoiceColors.ink)})
        root.addView(voiceButton(this,"Cancel",false){cancelAttempt();backToSetup("Google sign-in cancelled.")})
        setContentView(root)
        val callback=intent?.dataString;intent=Intent() // do not retain the authorization code in the Activity's Intent
        val exchange=try{check(settings.cloudMode){"Select cloud mode and start Google sign-in again."};GoogleSignInFlow(settings).consume(callback?:"")}
            catch(e:Exception){backToSetup(e.message?:"Google sign-in could not be completed.");return}
        attempt=exchange
        val request=SupabaseVoiceClient(settings);client=request
        io.execute{try{
            val email=request.exchangeGoogle(exchange)
            runOnUiThread{if(!isFinishing){settings.cloudEmail=email;backToSetup("Signed in with Google. Accept cloud processing and tap Save setup.")}}
        }catch(_:Exception){runOnUiThread{if(!isFinishing)backToSetup("Google sign-in could not be completed. Please try again.")}}}
    }
    private fun cancelAttempt(){client?.cancel();val settings=Settings(this);attempt?.let{if(settings.cloudEpoch==it.epoch)settings.clearCloudSession()}}
    private fun backToSetup(message:String){done=true;Settings(this).googleSignInNotice=message;startActivity(Intent(this,MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP));finish()}
    @Deprecated("Deprecated in Android") override fun onBackPressed(){cancelAttempt();backToSetup("Google sign-in cancelled.")}
    override fun onDestroy(){if(!done)cancelAttempt();client?.cancel();io.shutdownNow();super.onDestroy()}
}
