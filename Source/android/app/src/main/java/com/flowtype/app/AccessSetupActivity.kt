package com.flowtype.app

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings as SystemSettings
import android.view.Gravity
import android.view.View
import android.view.WindowInsets
import android.widget.*

class AccessSetupPreferences(context:Context) {
    private val prefs=context.getSharedPreferences("flowtype_access_setup",Context.MODE_PRIVATE)
    var seen:Boolean
        get()=prefs.getBoolean("intro_seen_v1",false)
        set(value){prefs.edit().putBoolean("intro_seen_v1",value).apply()}
    fun wasAsked(permission:String)=prefs.getBoolean(permission,false)
    fun markAsked(permissions:Array<String>){val editor=prefs.edit();permissions.forEach{editor.putBoolean(it,true)};editor.apply()}
}

class AccessSetupActivity:Activity() {
    private lateinit var preferences:AccessSetupPreferences
    private lateinit var rows:LinearLayout
    private lateinit var note:TextView
    private lateinit var primary:Button
    private var runtimeAttempted=false
    private var requesting=false
    private var waiting=""
    private var resumed=false
    private var queued=false
    private var finished=false
    override fun onCreate(state:Bundle?){
        super.onCreate(state);preferences=AccessSetupPreferences(this)
        runtimeAttempted=state?.getBoolean("runtime_attempted")?:false;requesting=state?.getBoolean("requesting")?:false;waiting=state?.getString("waiting")?:"";queued=state?.getBoolean("queued")?:false
        applyVoiceSystemBars(this)
        val root=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL;setPadding(dip(24),dip(30),dip(24),dip(24));background=SageBackdrop()}
        fun label(value:String,size:Float=15f)=TextView(this).apply{text=value;textSize=size;setTextColor(VoiceColors.ink);setPadding(0,dip(8),0,dip(8));root.addView(this)}
        label("PESUDA.AI",14f).setTextColor(VoiceColors.accent)
        label("A quick setup.\nThen just speak.",30f)
        label("Allow the access your voice shortcut needs. You stay in control.")
        rows=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL;setPadding(0,dip(12),0,dip(12))};root.addView(rows)
        note=label("Tap Set up access. Android will ask for microphone and, where needed, notifications. Then enable PESUDA.AI on the floating-icon settings page and come back.",14f)
        primary=voiceButton(this,"Set up access",true){runtimeAttempted=false;advance(false)}
        root.addView(primary,LinearLayout.LayoutParams(-1,dip(54)).apply{setMargins(0,dip(16),0,dip(10))})
        root.addView(voiceButton(this,"Not now",false){finishSetup()},LinearLayout.LayoutParams(-1,dip(48)))
        label("No recording starts during setup. Shaking reveals the mic; tapping it starts recording. Keyboard insertion is optional and can be enabled later.",12f).setTextColor(VoiceColors.muted)
        val scroll=ScrollView(this).apply{addView(root)}
        if(Build.VERSION.SDK_INT>=35)scroll.setOnApplyWindowInsetsListener{view,insets->val bars=insets.getInsets(WindowInsets.Type.systemBars());view.setPadding(0,bars.top,0,bars.bottom);insets}
        setContentView(scroll);render()
    }
    private fun allowed(permission:String)=checkSelfPermission(permission)==PackageManager.PERMISSION_GRANTED
    private fun snapshot():AccessSnapshot {
        val mic=allowed(Manifest.permission.RECORD_AUDIO)
        val notification=Build.VERSION.SDK_INT<33||allowed(Manifest.permission.POST_NOTIFICATIONS)
        return AccessSnapshot(Build.VERSION.SDK_INT,mic,notification,SystemSettings.canDrawOverlays(this),!mic&&preferences.wasAsked(Manifest.permission.RECORD_AUDIO)&&!shouldShowRequestPermissionRationale(Manifest.permission.RECORD_AUDIO),Build.VERSION.SDK_INT>=33&&!notification&&preferences.wasAsked(Manifest.permission.POST_NOTIFICATIONS)&&!shouldShowRequestPermissionRationale(Manifest.permission.POST_NOTIFICATIONS))
    }
    private fun render(){
        if(finished)return
        val access=snapshot();rows.removeAllViews()
        fun row(title:String,reason:String,granted:Boolean){
            val block=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL;setPadding(dip(18),dip(14),dip(18),dip(14));background=voiceBackground(this@AccessSetupActivity,VoiceColors.outer,18,true)}
            block.addView(TextView(this).apply{text=title+if(granted)"  ·  Allowed"else"  ·  Needed";textSize=17f;setTextColor(if(granted)VoiceColors.accent else VoiceColors.ink)})
            block.addView(TextView(this).apply{text=reason;textSize=13f;setTextColor(VoiceColors.muted);setPadding(0,dip(6),0,0)})
            rows.addView(block,LinearLayout.LayoutParams(-1,-2).apply{setMargins(0,0,0,dip(10))})
        }
        row("Microphone","Record your voice only when you tap the mic.",access.microphone)
        row("Floating icon","Show the small voice shortcut over your other apps.",access.overlay)
        if(access.notificationRequired)row("Notifications","Keep Show icon and Turn off within reach. Optional if you decline.",access.notifications)
        primary.isEnabled=!requesting&&waiting.isEmpty()
        primary.text=if(access.allGranted)"Continue to PESUDA.AI"else if(access.microphoneBlocked)"Open app settings"else"Set up access"
    }
    private fun advance(automatic:Boolean){
        if(finished||requesting||waiting.isNotEmpty())return
        val access=snapshot();render()
        when(AccessSetupPolicy.next(access,runtimeAttempted,automatic)){
            AccessStep.REQUEST_RUNTIME->{
                val permissions=mutableListOf<String>()
                if(!access.microphone)permissions.add(Manifest.permission.RECORD_AUDIO)
                if(access.notificationRequired&&!access.notifications&&!access.notificationsBlocked)permissions.add(Manifest.permission.POST_NOTIFICATIONS)
                if(permissions.isEmpty())return
                runtimeAttempted=true;requesting=true;preferences.markAsked(permissions.toTypedArray());note.text="Choose the access you want to allow in Android's prompt.";render()
                requestPermissions(permissions.toTypedArray(),RUNTIME)
            }
            AccessStep.APP_SETTINGS->{note.text="Enable Microphone in PESUDA.AI's app permissions, then come back. You can also continue with Not now.";openSettings("app",Intent(SystemSettings.ACTION_APPLICATION_DETAILS_SETTINGS,Uri.parse("package:$packageName")))}
            AccessStep.OVERLAY_SETTINGS->{note.text="Select PESUDA.AI and allow Display over other apps, then return here. Android requires this separate settings step.";openSettings("overlay",Intent(SystemSettings.ACTION_MANAGE_OVERLAY_PERMISSION,Uri.parse("package:$packageName")))}
            AccessStep.STAY->{note.text="Microphone access is still off. Tap Set up access to retry, or choose Not now. Nothing will record without your permission.";render()}
            AccessStep.FINISH->finishSetup()
        }
    }
    private fun openSettings(kind:String,intent:Intent){
        waiting=kind;render()
        try{startActivity(intent)}catch(_:Exception){waiting="";note.text="Could not open Android settings. Use Settings → Apps → PESUDA.AI to allow this access.";render()}
    }
    override fun onRequestPermissionsResult(requestCode:Int,permissions:Array<out String>,grantResults:IntArray){
        super.onRequestPermissionsResult(requestCode,permissions,grantResults)
        if(requestCode==RUNTIME){requesting=false;queued=true;render();if(resumed)window.decorView.post{resumeSetup()}}
    }
    private fun resumeSetup(){
        if(!resumed||finished)return
        if(waiting.isNotEmpty()){
            val returnedFrom=waiting;waiting="";val access=snapshot();render()
            if((returnedFrom=="overlay"&&!access.overlay)||(returnedFrom=="app"&&!access.microphone)){note.text="Access is still off. You can try again or choose Not now.";return}
            advance(true)
        }else if(queued&&!requesting){queued=false;advance(true)}else render()
    }
    override fun onResume(){super.onResume();resumed=true;window.decorView.post{resumeSetup()}}
    override fun onPause(){resumed=false;super.onPause()}
    override fun onSaveInstanceState(state:Bundle){state.putBoolean("runtime_attempted",runtimeAttempted);state.putBoolean("requesting",requesting);state.putString("waiting",waiting);state.putBoolean("queued",queued);super.onSaveInstanceState(state)}
    private fun finishSetup(){if(finished)return;finished=true;preferences.seen=true;startActivity(Intent(this,MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP));finish()}
    companion object{private const val RUNTIME=420}
}
