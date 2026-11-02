package com.flowtype.app

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.os.*
import android.provider.Settings as SystemSettings
import android.text.InputFilter
import android.text.InputType
import android.view.*
import android.view.inputmethod.*
import android.widget.*
import java.util.concurrent.Executors

class MainActivity:Activity(){
    private val io=Executors.newSingleThreadExecutor()
    private var refreshAccount:(()->Unit)?=null
    private var googleClient:SupabaseVoiceClient?=null
    private var foreground=false
    override fun onCreate(state:Bundle?){
        super.onCreate(state);if(!AccessSetupPreferences(this).seen){startActivity(Intent(this,AccessSetupActivity::class.java));finish();return};window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        val settings=Settings(this);applyVoiceSystemBars(this)
        cacheDir.listFiles()?.filter{it.name.startsWith("dictation-")||it.name.startsWith("overlay-dictation-")}?.forEach{it.delete()}
        val root=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL;setPadding(dip(22),dip(24),dip(22),dip(24));background=SageBackdrop()}
        fun label(parent:LinearLayout,value:String,size:Float=14f)=TextView(this).apply{text=value;textSize=size;setTextColor(VoiceColors.ink);setPadding(0,dip(8),0,dip(8));parent.addView(this)}
        fun addButton(parent:LinearLayout,value:String,primary:Boolean=false,action:()->Unit)=voiceButton(this,value,primary,action).also{parent.addView(it,LinearLayout.LayoutParams(-1,dip(50)).apply{setMargins(0,dip(7),0,0)})}
        fun secret(value:String)=EditText(this).apply{hint=value;setHintTextColor(VoiceColors.muted);setTextColor(VoiceColors.ink);inputType=InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD;setSingleLine();importantForAutofill=View.IMPORTANT_FOR_AUTOFILL_NO;imeOptions=EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING or EditorInfo.IME_FLAG_NO_EXTRACT_UI;filters=arrayOf(InputFilter.LengthFilter(2048))}
        val header=LinearLayout(this).apply{gravity=Gravity.CENTER_VERTICAL}
        header.addView(ImageView(this).apply{setImageResource(R.drawable.flowtype_brand);contentDescription="PESUDA.AI icon"},LinearLayout.LayoutParams(dip(36),dip(36)).apply{marginEnd=dip(8)})
        label(header,"PESUDA.AI",21f).text=pesudaWordmark();root.addView(header)
        root.addView(SageHero(this),LinearLayout.LayoutParams(-1,dip(88)))
        label(root,"Your voice.",25f).apply{gravity=Gravity.CENTER;setTextColor(VoiceColors.muted);setPadding(0,0,0,0)}
        label(root,"Clear English.",28f).apply{gravity=Gravity.CENTER;typeface=android.graphics.Typeface.create("sans-serif-medium",android.graphics.Typeface.NORMAL);setPadding(0,0,0,dip(4))}
        label(root,"Speak in your own language.").apply{gravity=Gravity.CENTER;setTextColor(VoiceColors.muted)}
        label(root,getString(R.string.brand_tagline),13f).apply{gravity=Gravity.CENTER;setTextColor(VoiceColors.accent);setPadding(0,dip(4),0,dip(12))}
        val start=addButton(root,"Start recording",true){}
        val account=label(root,"",12f).apply{setTextColor(VoiceColors.muted);gravity=Gravity.CENTER}
        val google=addButton(root,"Continue with Google",true){}
        val consent=CheckBox(this).apply{isChecked=settings.consent;setTextColor(VoiceColors.muted);buttonTintList=android.content.res.ColorStateList.valueOf(VoiceColors.accent)};root.addView(consent)
        val message=label(root,"").apply{visibility=View.GONE}
        message.addTextChangedListener(object:android.text.TextWatcher{
            override fun beforeTextChanged(s:CharSequence?,start:Int,count:Int,after:Int){}
            override fun onTextChanged(s:CharSequence?,start:Int,before:Int,count:Int){message.visibility=if(s.isNullOrBlank())View.GONE else View.VISIBLE}
            override fun afterTextChanged(s:android.text.Editable?){}
        })
        val save=addButton(root,"Save setup"){}
        val permissions=addButton(root,"Set up app permissions"){startActivity(Intent(this,AccessSetupActivity::class.java))}
        fun enable(show:Boolean){
            if(!SystemSettings.canDrawOverlays(this)||checkSelfPermission(Manifest.permission.RECORD_AUDIO)!=PackageManager.PERMISSION_GRANTED){message.text="Finish app permissions first.";startActivity(Intent(this,AccessSetupActivity::class.java));return}
            if(!settings.credentialReady||!settings.consent){message.text="Sign in and accept voice processing first.";return}
            try{startForegroundService(Intent(this,ShakeOverlayService::class.java).apply{if(show)action=ShakeOverlayService.SHOW});message.text="Shortcut is on. Tap the small side mic to record."}catch(_:Exception){message.text="Could not enable the shortcut. Try opening PESUDA.AI again."}
        }
        addButton(root,"Enable shake shortcut",false){enable(false)}
        val more=addButton(root,"More settings"){}
        val advanced=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL;visibility=View.GONE;setPadding(0,dip(14),0,0)};root.addView(advanced)
        addButton(advanced,"Show mic now"){enable(true)}
        addButton(advanced,"Turn off shortcut"){ShakeOverlayService.disable(this);message.text="Shake shortcut is off."}
        label(advanced,"Floating APPLY (optional)",17f)
        label(advanced,"Enable field access only if you want APPLY in the floating result. COPY works without it. Text is inserted only after you press APPLY.",12f)
        addButton(advanced,"Set up floating APPLY"){
            android.app.AlertDialog.Builder(this).setTitle("Optional floating APPLY")
                .setMessage(getString(R.string.floating_apply_description))
                .setNegativeButton("Not now",null)
                .setPositiveButton("Open Android settings"){_,_->try{startActivity(Intent(SystemSettings.ACTION_ACCESSIBILITY_SETTINGS))}catch(_:Exception){message.text="Open Android Settings → Accessibility → PESUDA.AI floating APPLY."}}.show()
        }
        start.setOnClickListener{
            if(!settings.credentialReady||!settings.consent){message.text="Sign in and accept voice processing first.";return@setOnClickListener}
            if(checkSelfPermission(Manifest.permission.RECORD_AUDIO)!=PackageManager.PERMISSION_GRANTED){startActivity(Intent(this,AccessSetupActivity::class.java));return@setOnClickListener}
            if(!ShakeOverlayService.startFromApp())startActivity(Intent(this,CaptureActivity::class.java).putExtra(CaptureActivity.INSERTION_SESSION,FloatingInsertion.begin()))
        }
        val ownKey=Switch(this).apply{text="Use my own OpenAI key";setTextColor(VoiceColors.muted);isChecked=!settings.cloudMode};advanced.addView(ownKey)
        val liveOption=Switch(this).apply{text="Live transcription while speaking";setTextColor(VoiceColors.muted);isChecked=settings.liveMode;setOnCheckedChangeListener{_,enabled->settings.liveMode=enabled}};advanced.addView(liveOption)
        val liveNote=label(advanced,"Live speech: $0.017/min; English rewrite extra. Turn off to use recorded speech.",12f)
        val personal=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL};advanced.addView(personal)
        label(personal,"Personal API key")
        val apiKey=secret("Your own OpenAI API key").apply{setText(settings.apiKey)};personal.addView(apiKey)
        val emailPanel=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL};advanced.addView(emailPanel)
        label(emailPanel,"Email sign-in (optional)",17f)
        val email=EditText(this).apply{hint="Email";setText(settings.cloudEmail);setTextColor(VoiceColors.ink);setHintTextColor(VoiceColors.muted);inputType=InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS;setSingleLine()};emailPanel.addView(email)
        val password=secret("Password");emailPanel.addView(password)
        val login=addButton(emailPanel,"Sign in with email"){}
        val signup=addButton(emailPanel,"Create cloud account"){}
        val signout=addButton(advanced,"Sign out"){settings.clearCloudSession();ShakeOverlayService.disable(this);CaptureActivity.stopActive();message.text="Signed out on this phone.";refreshAccount?.invoke()}
        label(advanced,"Keyboard insertion (optional)",17f)
        addButton(advanced,"Enable PESUDA.AI keyboard"){startActivity(Intent(SystemSettings.ACTION_INPUT_METHOD_SETTINGS))}
        addButton(advanced,"Choose keyboard"){(getSystemService(INPUT_METHOD_SERVICE)as InputMethodManager).showInputMethodPicker()}
        addButton(advanced,"Preview design (microphone off)"){startActivity(Intent(this,VoicePreviewActivity::class.java))}
        addButton(advanced,"Delete saved keys and sign-in"){settings.clearCloudSession();settings.apiKey="";settings.token="";settings.consent=false;apiKey.setText("");password.setText("");consent.isChecked=false;ShakeOverlayService.disable(this);CaptureActivity.stopActive();message.text="Local keys, sign-in and current processing consent removed.";refreshAccount?.invoke()}
        label(root,"Mic hides after 30 seconds idle. Shake to show it again. Long press the mic for Close. Screen-off and locked states pause the shortcut.",12f).apply{setTextColor(VoiceColors.muted);setLineSpacing(dip(2).toFloat(),1f);setPadding(dip(14),dip(12),dip(14),dip(12));background=voiceBackground(this@MainActivity,VoiceColors.body,18,true);(layoutParams as LinearLayout.LayoutParams).topMargin=dip(12)}
        fun refresh(){
            val cloud=settings.cloudMode;val ready=settings.credentialReady
            liveOption.visibility=if(cloud)View.VISIBLE else View.GONE;liveNote.visibility=liveOption.visibility
            personal.visibility=if(cloud)View.GONE else View.VISIBLE
            emailPanel.visibility=if(cloud)View.VISIBLE else View.GONE
            google.visibility=if(cloud&&!ready)View.VISIBLE else View.GONE
            account.text=if(ready){if(cloud)"Signed in"else"Personal voice mode"}else"Sign in to get started"
            account.visibility=if(ready&&settings.consent)View.GONE else View.VISIBLE
            start.isEnabled=ready&&settings.consent;start.alpha=if(start.isEnabled)1f else .45f
            permissions.visibility=if(SystemSettings.canDrawOverlays(this)&&checkSelfPermission(Manifest.permission.RECORD_AUDIO)==PackageManager.PERMISSION_GRANTED)View.GONE else View.VISIBLE
            consent.visibility=if((ready||!cloud)&&(!settings.consent||advanced.visibility==View.VISIBLE))View.VISIBLE else View.GONE
            save.visibility=if(consent.visibility==View.VISIBLE||advanced.visibility==View.VISIBLE)View.VISIBLE else View.GONE
            consent.text=if(cloud)"I agree to cloud speech recognition by OpenAI or Groq and English conversion by OpenAI. I will review the result."else"I agree to send my recordings directly to OpenAI using my own API credits. I will review the result."
            signout.visibility=if(cloud&&ready)View.VISIBLE else View.GONE
        }
        refreshAccount={
            if(settings.googleSignInNotice.isNotBlank()){message.text=settings.googleSignInNotice;settings.googleSignInNotice="";email.setText(settings.cloudEmail);password.setText("")}
            refresh()
        }
        more.setOnClickListener{val open=advanced.visibility!=View.VISIBLE;advanced.visibility=if(open)View.VISIBLE else View.GONE;more.text=if(open)"Fewer settings"else"More settings";refresh()}
        ownKey.setOnCheckedChangeListener{_,selected->settings.cloudMode=!selected;settings.directMode=true;consent.isChecked=settings.consent;refresh()}
        google.setOnClickListener{
            google.isEnabled=false;message.text="Opening Google sign-inâ€¦";val request=SupabaseVoiceClient(settings);googleClient=request
            io.execute{try{val enabled=request.googleEnabled();runOnUiThread{if(!isFinishing&&!isDestroyed){google.isEnabled=true
                if(!enabled)message.text="Google sign-in is not available yet."
                else if(!foreground)message.text="Tap Continue with Google again when you are ready."
                else if(settings.cloudMode){try{ShakeOverlayService.disable(this);CaptureActivity.stopActive();val address=GoogleSignInFlow(settings).begin();password.setText("");startActivity(Intent(Intent.ACTION_VIEW,android.net.Uri.parse(address)).addCategory(Intent.CATEGORY_BROWSABLE));message.text="Finish signing in with Google in your browser, then return here."}catch(_:Exception){settings.clearGoogleSignIn();message.text="Could not open Google sign-in. Check that a browser is installed."}}
            }}}catch(_:Exception){runOnUiThread{if(!isFinishing&&!isDestroyed){google.isEnabled=true;message.text="Google sign-in could not open. Check your connection and try again."}}}}
        }
        login.setOnClickListener{val user=email.text.toString().trim();val pass=password.text.toString();if(user.isBlank()||pass.isBlank()){message.text="Enter your email and password.";return@setOnClickListener};login.isEnabled=false;message.text="Signing inâ€¦"
            io.execute{try{SupabaseVoiceClient(settings).signIn(user,pass);settings.cloudEmail=user;runOnUiThread{if(!isFinishing){password.setText("");message.text="Signed in. Accept voice processing and tap Save setup.";refresh()}}}catch(e:Exception){runOnUiThread{if(!isFinishing)message.text=e.message?:"Could not sign in."}}finally{runOnUiThread{if(!isFinishing)login.isEnabled=true}}}
        }
        signup.setOnClickListener{val user=email.text.toString().trim();val pass=password.text.toString();if(user.isBlank()||pass.length<8){message.text="Enter your email and a password with at least 8 characters.";return@setOnClickListener};signup.isEnabled=false;message.text="Creating your accountâ€¦"
            io.execute{try{val signedIn=SupabaseVoiceClient(settings).signUp(user,pass);settings.cloudEmail=user;runOnUiThread{if(!isFinishing){password.setText("");message.text=if(signedIn)"Account created. Accept voice processing and save setup."else"Confirm this account using your email, then return and sign in.";refresh()}}}catch(e:Exception){runOnUiThread{if(!isFinishing)message.text=e.message?:"Could not create the account."}}finally{runOnUiThread{if(!isFinishing)signup.isEnabled=true}}}
        }
        save.setOnClickListener{
            try{if(!settings.cloudMode){val value=apiKey.text.toString().trim();require(value.length in 20..2048&&value.none{it.isWhitespace()}){"Enter your own OpenAI API key."};settings.apiKey=value}else require(settings.credentialReady){"Sign in to PESUDA.AI first."};settings.directMode=true;settings.consent=consent.isChecked;message.text=if(settings.consent)"Saved. Enable the shake shortcut when you are ready."else"Saved. Accept voice processing before recording.";refresh()}catch(e:Exception){message.text=e.message?:"Could not save setup."}
        }
        refresh()
        val scroll=ScrollView(this).apply{addView(root)};if(Build.VERSION.SDK_INT>=35)scroll.setOnApplyWindowInsetsListener{view,insets->val bars=insets.getInsets(WindowInsets.Type.systemBars());view.setPadding(0,bars.top,0,bars.bottom);insets};setContentView(scroll)
    }
    override fun onResume(){super.onResume();foreground=true;refreshAccount?.invoke();if(Settings(this).credentialReady&&Settings(this).consent)ShakeOverlayService.resumeIfEnabled(this)}
    override fun onPause(){foreground=false;super.onPause()}
    override fun onDestroy(){googleClient?.cancel();io.shutdownNow();refreshAccount=null;super.onDestroy()}
}
