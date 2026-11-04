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
    private var settingsOpen=false
    private var navigateHome:(()->Unit)?=null
    override fun onCreate(state:Bundle?){
        super.onCreate(state);if(!AccessSetupPreferences(this).seen){startActivity(Intent(this,AccessSetupActivity::class.java));finish();return};window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        val settings=Settings(this);applyVoiceSystemBars(this)
        cacheDir.listFiles()?.filter{it.name.startsWith("dictation-")||it.name.startsWith("overlay-dictation-")}?.forEach{it.delete()}
        val ui=HomeSettingsUi(this)
        val root=HomeSettingsColumn(this).apply{background=HomeAmbientBackdrop(this@MainActivity);isFocusableInTouchMode=true}
        fun label(parent:LinearLayout,value:String,size:Float=14f)=ui.text(value,size).also{parent.addView(it,LinearLayout.LayoutParams(-1,-2))}
        fun addButton(parent:LinearLayout,value:String,primary:Boolean=false,settingsRow:Boolean=true,action:()->Unit)=(if(primary)ui.primary(value,action)else ui.row(value,action,settingsRow)).also{parent.addView(it,LinearLayout.LayoutParams(-1,-2))}
        fun secret(value:String)=EditText(this).apply{hint=value;setHintTextColor(ui.muted);setTextColor(VoiceColors.ink);inputType=InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD;setSingleLine();importantForAutofill=View.IMPORTANT_FOR_AUTOFILL_NO;imeOptions=EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING or EditorInfo.IME_FLAG_NO_EXTRACT_UI;filters=arrayOf(InputFilter.LengthFilter(2048));ui.field(this)}
        val header=LinearLayout(this).apply{gravity=Gravity.CENTER_VERTICAL;setPadding(0,0,0,dip(16))}
        header.addView(ImageView(this).apply{setImageResource(R.drawable.flowtype_brand);importantForAccessibility=View.IMPORTANT_FOR_ACCESSIBILITY_NO},LinearLayout.LayoutParams(dip(30),dip(30)).apply{marginEnd=dip(9)})
        header.addView(ui.title("PESUDA.AI",19f).apply{text=pesudaWordmark();maxLines=1;ellipsize=android.text.TextUtils.TruncateAt.END},LinearLayout.LayoutParams(0,-2,1f))
        val settingsIcon=ui.iconButton("settings","More settings"){};header.addView(settingsIcon,LinearLayout.LayoutParams(dip(48),dip(48)))
        root.addView(header)
        val message=label(root,"").apply{visibility=View.GONE;textSize=13f;setTextColor(VoiceColors.ink);setPadding(dip(14),dip(12),dip(14),dip(12));background=voiceBackground(this@MainActivity,VoiceColors.secondary,12);accessibilityLiveRegion=View.ACCESSIBILITY_LIVE_REGION_POLITE;tag="setup-message"}
        message.addTextChangedListener(object:android.text.TextWatcher{
            override fun beforeTextChanged(s:CharSequence?,start:Int,count:Int,after:Int){}
            override fun onTextChanged(s:CharSequence?,start:Int,before:Int,count:Int){message.visibility=if(s.isNullOrBlank())View.GONE else View.VISIBLE}
            override fun afterTextChanged(s:android.text.Editable?){if(!s.isNullOrBlank())message.post{message.requestRectangleOnScreen(android.graphics.Rect(0,0,message.width,message.height),true)}}
        })
        val home=ui.column().apply{tag="home-screen"};root.addView(home)
        val advanced=ui.column().apply{visibility=View.GONE;tag="settings-screen"};root.addView(advanced)
        val back=addButton(advanced,"Fewer settings",settingsRow=false){}
        back.setCompoundDrawablesRelativeWithIntrinsicBounds(HomeSettingsIcon("back",dip(20),ui.muted),null,null,null)
        advanced.addView(ui.title("Settings").apply{setPadding(dip(4),dip(8),0,dip(4))})
        label(advanced,"Make PESUDA.AI work your way.",14f).setTextColor(ui.muted)
        home.addView(ui.text("Your voice.",28f,true).apply{setPadding(dip(4),dip(20),0,dip(3))})
        home.addView(ui.title("Clear English.",30f).apply{setPadding(dip(4),0,0,dip(10))})
        home.addView(ui.text(getString(R.string.brand_tagline),13f,true).apply{setPadding(dip(4),0,0,dip(24))})
        val recording=ui.column().apply{gravity=Gravity.CENTER_HORIZONTAL;setPadding(dip(20),dip(20),dip(20),dip(20));background=voiceBackground(this@MainActivity,ui.recordingSurface,24,true);tag="home-recording"}
        home.addView(recording,LinearLayout.LayoutParams(-1,-2))
        val statusHeader=LinearLayout(this).apply{gravity=Gravity.CENTER_VERTICAL}
        statusHeader.addView(ui.text("VOICE TO ENGLISH",10f,true).apply{letterSpacing=.10f},LinearLayout.LayoutParams(0,-2,1f))
        val readyStatus=ui.text("",11f).apply{tag="home-status";setPadding(dip(9),dip(6),dip(9),dip(6));background=voiceBackground(this@MainActivity,ui.surface,20)};statusHeader.addView(readyStatus)
        recording.addView(statusHeader)
        recording.addView(ImageView(this).apply{setImageResource(R.drawable.pesuda_voice_illustration);scaleType=ImageView.ScaleType.FIT_CENTER;importantForAccessibility=View.IMPORTANT_FOR_ACCESSIBILITY_NO;setPadding(0,dip(8),0,dip(8))},LinearLayout.LayoutParams(-1,dip(84)))
        label(recording,"Speak in your own language.",16f).apply{gravity=Gravity.CENTER;setPadding(0,dip(6),0,dip(8))}
        label(recording,"Review your English before copying.",12f).apply{gravity=Gravity.CENTER;setTextColor(ui.muted);setPadding(0,0,0,dip(20))}
        val start=addButton(recording,"Start recording",true){}.apply{textSize=17f;minHeight=dip(54);minimumHeight=dip(54)}
        val homeAccount=ui.column();home.addView(homeAccount)
        val homeProcessing=ui.column();home.addView(homeProcessing)
        val accountBlock=ui.column().apply{gravity=Gravity.CENTER_HORIZONTAL;setPadding(0,dip(12),0,dip(8))};homeAccount.addView(accountBlock)
        val account=label(accountBlock,"",13f).apply{setTextColor(ui.muted);gravity=Gravity.CENTER;setPadding(0,dip(6),0,dip(10))}
        val google=ui.outline("Continue with Google"){};accountBlock.addView(google,LinearLayout.LayoutParams(-1,-2))
        val processingBlock=ui.column();homeProcessing.addView(processingBlock)
        val consent=CheckBox(this).apply{isChecked=settings.consent;setTextColor(ui.muted);textSize=13f;minHeight=dip(48);setPadding(0,dip(12),0,dip(12));buttonTintList=android.content.res.ColorStateList.valueOf(VoiceColors.accent)};processingBlock.addView(consent)
        val save=ui.outline("Save setup"){};processingBlock.addView(save,LinearLayout.LayoutParams(-2,-2).apply{gravity=Gravity.END;topMargin=dip(12);bottomMargin=dip(8);marginEnd=dip(4)})
        ui.section(home,"Shortcuts")
        val permissions=addButton(home,"Set up app permissions",settingsRow=false){startActivity(Intent(this,AccessSetupActivity::class.java))}
        fun enable(show:Boolean){
            if(!SystemSettings.canDrawOverlays(this)||checkSelfPermission(Manifest.permission.RECORD_AUDIO)!=PackageManager.PERMISSION_GRANTED){message.text="Finish app permissions first.";startActivity(Intent(this,AccessSetupActivity::class.java));return}
            if(!settings.credentialReady||!settings.consent){message.text="Sign in and accept voice processing first.";return}
            try{startForegroundService(Intent(this,ShakeOverlayService::class.java).apply{if(show)action=ShakeOverlayService.SHOW});message.text="Shortcut is on. Tap the small side mic to record."}catch(_:Exception){message.text="Could not enable the shortcut. Try opening PESUDA.AI again."}
        }
        val shortcut=addButton(home,"Enable shake shortcut",false,settingsRow=false){enable(false)}
        ui.separator(home)
        val more=addButton(home,"More settings",settingsRow=false){}
        label(home,"Mic hides after 30 seconds idle. Shake to show it again. Long press the mic for Close. Screen-off and locked states pause the shortcut.",12f).apply{setTextColor(ui.muted);setPadding(dip(4),dip(20),dip(4),dip(8))}
        ui.section(advanced,"Account",icon="account")
        val settingsAccount=ui.column();advanced.addView(settingsAccount)
        ui.section(advanced,"Voice processing",icon="wave")
        start.setOnClickListener{
            if(!settings.credentialReady||!settings.consent){message.text="Sign in and accept voice processing first.";return@setOnClickListener}
            if(checkSelfPermission(Manifest.permission.RECORD_AUDIO)!=PackageManager.PERMISSION_GRANTED){startActivity(Intent(this,AccessSetupActivity::class.java));return@setOnClickListener}
            if(!ShakeOverlayService.startFromApp())startActivity(Intent(this,CaptureActivity::class.java))
        }
        val ownKey=ui.switch("Use my own OpenAI key",!settings.cloudMode);advanced.addView(ownKey)
        ui.separator(advanced)
        val liveOption=ui.switch("Live transcription while speaking",settings.liveMode).apply{setOnCheckedChangeListener{_,enabled->settings.liveMode=enabled}};advanced.addView(liveOption)
        val liveNote=label(advanced,"Live speech: $0.017/min; English rewrite extra. Turn off to use recorded speech.",13f).apply{setTextColor(ui.muted);setPadding(dip(44),dip(2),dip(10),dip(12))}
        val personal=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL};advanced.addView(personal)
        label(personal,"Personal API key",13f).apply{setPadding(dip(4),dip(12),0,dip(10))}
        val apiKey=secret("Your own OpenAI API key").apply{setText(settings.apiKey)};personal.addView(apiKey,LinearLayout.LayoutParams(-1,-2))
        val settingsProcessing=ui.column();advanced.addView(settingsProcessing)
        val emailPanel=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL};advanced.addView(emailPanel)
        ui.section(emailPanel,"Email sign-in (optional)",icon="cloud")
        val email=EditText(this).apply{hint="Email";setText(settings.cloudEmail);setTextColor(VoiceColors.ink);setHintTextColor(ui.muted);inputType=InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS;setSingleLine();ui.field(this)};emailPanel.addView(email,LinearLayout.LayoutParams(-1,-2).apply{bottomMargin=dip(10)})
        val password=secret("Password");emailPanel.addView(password,LinearLayout.LayoutParams(-1,-2))
        val login=addButton(emailPanel,"Sign in with email"){}
        val signup=addButton(emailPanel,"Create cloud account"){}
        ui.section(advanced,"Floating microphone",icon="mic")
        addButton(advanced,"Show mic now"){enable(true)}
        ui.separator(advanced)
        addButton(advanced,"Turn off shortcut"){ShakeOverlayService.disable(this);message.text="Shake shortcut is off."}
        ui.section(advanced,"Keyboard insertion (optional)",icon="keyboard")
        addButton(advanced,"Enable PESUDA.AI keyboard"){startActivity(Intent(SystemSettings.ACTION_INPUT_METHOD_SETTINGS))}
        addButton(advanced,"Choose keyboard"){(getSystemService(INPUT_METHOD_SERVICE)as InputMethodManager).showInputMethodPicker()}
        ui.section(advanced,"App",icon="settings")
        addButton(advanced,"Preview design (microphone off)"){startActivity(Intent(this,VoicePreviewActivity::class.java))}
        ui.section(advanced,"On this phone",spaceBefore=32,icon="shield")
        val signout=addButton(advanced,"Sign out"){settings.clearCloudSession();ShakeOverlayService.disable(this);CaptureActivity.stopActive();message.text="Signed out on this phone.";refreshAccount?.invoke()}
        addButton(advanced,"Delete saved keys and sign-in"){settings.clearCloudSession();settings.apiKey="";settings.token="";settings.consent=false;apiKey.setText("");password.setText("");consent.isChecked=false;ShakeOverlayService.disable(this);CaptureActivity.stopActive();message.text="Local keys, sign-in and current processing consent removed.";refreshAccount?.invoke()}
        fun refresh(){
            val cloud=settings.cloudMode;val ready=settings.credentialReady
            val readyToRecord=ready&&settings.consent
            readyStatus.text=if(readyToRecord)"Ready"else"Setup needed"
            shortcut.contentDescription="Enable shake shortcut. "+if(getSharedPreferences("flowtype_overlay",MODE_PRIVATE).getBoolean("enabled",false))"Currently on."else"Currently off."
            liveOption.visibility=if(cloud)View.VISIBLE else View.GONE;liveNote.visibility=liveOption.visibility
            personal.visibility=if(cloud)View.GONE else View.VISIBLE
            emailPanel.visibility=if(cloud)View.VISIBLE else View.GONE
            google.visibility=if(cloud&&!ready)View.VISIBLE else View.GONE
            account.text=if(ready){if(cloud)"Signed in"else"Personal voice mode"}else"Sign in to get started"
            account.visibility=if(ready&&settings.consent&&advanced.visibility!=View.VISIBLE)View.GONE else View.VISIBLE
            start.isEnabled=ready&&settings.consent;start.alpha=if(start.isEnabled)1f else .60f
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
        val scroll=ScrollView(this).apply{isFillViewport=true;setBackgroundColor(ui.background);addView(root)}
        val modernBack=if(Build.VERSION.SDK_INT>=33)android.window.OnBackInvokedCallback{navigateHome?.invoke()}else null
        var backRegistered=false
        fun move(view:View,parent:LinearLayout){if(view.parent!==parent){(view.parent as? ViewGroup)?.removeView(view);parent.addView(view)}}
        fun page(open:Boolean){
            settingsOpen=open;advanced.visibility=if(open)View.VISIBLE else View.GONE;home.visibility=if(open)View.GONE else View.VISIBLE
            settingsIcon.visibility=if(open)View.GONE else View.VISIBLE
            if(Build.VERSION.SDK_INT>=33&&modernBack!=null){
                if(open&&!backRegistered)onBackInvokedDispatcher.registerOnBackInvokedCallback(android.window.OnBackInvokedDispatcher.PRIORITY_DEFAULT,modernBack)
                if(!open&&backRegistered)onBackInvokedDispatcher.unregisterOnBackInvokedCallback(modernBack)
                backRegistered=open
            }
            move(accountBlock,if(open)settingsAccount else homeAccount);move(processingBlock,if(open)settingsProcessing else homeProcessing)
            refresh();scroll.scrollTo(0,0)
            root.requestFocus();(getSystemService(INPUT_METHOD_SERVICE)as InputMethodManager).hideSoftInputFromWindow(scroll.windowToken,0)
        }
        more.setOnClickListener{page(true)};settingsIcon.setOnClickListener{page(true)};back.setOnClickListener{page(false)};navigateHome={page(false)}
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
        page(state?.getBoolean("settings_open",false)?:false)
        window.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE)
        if(Build.VERSION.SDK_INT>=35)scroll.setOnApplyWindowInsetsListener{view,insets->val bars=insets.getInsets(WindowInsets.Type.systemBars());val ime=insets.getInsets(WindowInsets.Type.ime());view.setPadding(0,bars.top,0,maxOf(bars.bottom,ime.bottom));insets};setContentView(scroll)
    }
    override fun onResume(){super.onResume();foreground=true;refreshAccount?.invoke();if(Settings(this).credentialReady&&Settings(this).consent)ShakeOverlayService.resumeIfEnabled(this)}
    override fun onPause(){foreground=false;super.onPause()}
    @Deprecated("Deprecated in Android") override fun onBackPressed(){if(settingsOpen)navigateHome?.invoke()else super.onBackPressed()}
    override fun onSaveInstanceState(state:Bundle){state.putBoolean("settings_open",settingsOpen);super.onSaveInstanceState(state)}
    override fun onDestroy(){googleClient?.cancel();io.shutdownNow();refreshAccount=null;navigateHome=null;super.onDestroy()}
}
