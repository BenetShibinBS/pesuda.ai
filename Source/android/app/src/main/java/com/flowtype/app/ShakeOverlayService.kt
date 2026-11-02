package com.flowtype.app

import android.app.*
import android.content.*
import android.content.pm.ServiceInfo
import android.graphics.PixelFormat
import android.hardware.*
import android.os.*
import android.provider.Settings as SystemSettings
import android.util.DisplayMetrics
import android.view.*
import android.widget.*
import java.lang.ref.WeakReference

class ShakeOverlayService:Service(),SensorEventListener{
    private lateinit var sensors:SensorManager
    private lateinit var windows:WindowManager
    private val shake=ShakeGate()
    private val visibility=ShortcutGate()
    private val main=Handler(Looper.getMainLooper())
    private val idle=IconIdleState()
    private val idleTimeout=Runnable{val remaining=idle.remaining(SystemClock.elapsedRealtime());if(bubble!=null&&remaining!=null){if(remaining==0L)hideBubble()else scheduleIdle()}}
    private var bubble:RoundVoiceAction?=null
    private var shortcutMenu:View?=null
    private var longPressAction:Runnable?=null
    private var position:WindowManager.LayoutParams?=null
    private var anchor=FloatingAnchor()
    private var listening=false
    private var foreground=false
    private var lastSensorAt=0L
    private var sensorNoticeShown=false
    private val sensorHealth=Runnable{checkSensorHealth()}
    // Keep a lightweight retry scheduled even if a wake broadcast arrives before
    // KeyguardManager updates. Handler callbacks do not wake a sleeping device.
    private fun checkSensorHealth(){
        if(!foreground)return
        if(unlocked()){
            if(!listening||SystemClock.elapsedRealtime()-lastSensorAt>=6000){stopSensor();startSensor()}
        }else{
            if(listening)stopSensor()
            hideBubble()
        }
        scheduleSensorHealth()
    }
    private fun scheduleSensorHealth(){main.removeCallbacks(sensorHealth);if(foreground)main.postDelayed(sensorHealth,1500)}
    private fun savedEnabled()=getSharedPreferences("flowtype_overlay",MODE_PRIVATE).getBoolean("enabled",false)
    private fun saveEnabled(value:Boolean){getSharedPreferences("flowtype_overlay",MODE_PRIVATE).edit().putBoolean("enabled",value).apply()}
    private val screen=object:BroadcastReceiver(){override fun onReceive(context:Context?,intent:Intent?){when(intent?.action){
        Intent.ACTION_SCREEN_OFF->{stopSensor();hideBubble();CaptureActivity.stopActive();scheduleSensorHealth()}
        else->{startSensor()}
    }}}
    override fun onCreate(){
        super.onCreate();activeService=WeakReference(this);sensors=getSystemService(SENSOR_SERVICE)as SensorManager;windows=getSystemService(WINDOW_SERVICE)as WindowManager
        val saved=getSharedPreferences("flowtype_overlay",MODE_PRIVATE);anchor=FloatingAnchor(saved.getFloat("x",.92f),saved.getFloat("y",.5f)).safe()
        val filter=IntentFilter().apply{addAction(Intent.ACTION_SCREEN_OFF);addAction(Intent.ACTION_SCREEN_ON);addAction(Intent.ACTION_USER_PRESENT)}
        if(Build.VERSION.SDK_INT>=33)registerReceiver(screen,filter,RECEIVER_NOT_EXPORTED)else registerReceiver(screen,filter)
    }
    override fun onBind(intent:Intent?)=null
    override fun onStartCommand(intent:Intent?,flags:Int,startId:Int):Int{
        if(intent?.action==STOP){closeShortcut();return START_NOT_STICKY}
        // A system restart may restore an explicitly enabled monitor, never a disabled one.
        if(intent==null&&!savedEnabled()){stopSelf();return START_NOT_STICKY}
        if(!SystemSettings.canDrawOverlays(this)){saveEnabled(false);Toast.makeText(this,"Allow PESUDA.AI to display over other apps first.",Toast.LENGTH_LONG).show();stopSelf();return START_NOT_STICKY}
        saveEnabled(true)
        val first=!foreground
        if(first){
            val manager=getSystemService(NOTIFICATION_SERVICE)as NotificationManager
            manager.createNotificationChannel(NotificationChannel(CHANNEL,"Voice shortcut",NotificationManager.IMPORTANCE_LOW).apply{description="Visible while your voice shortcut is enabled";setSound(null,null);enableVibration(false)})
            val open=PendingIntent.getActivity(this,1,Intent(this,MainActivity::class.java),PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
            val stop=PendingIntent.getService(this,2,Intent(this,ShakeOverlayService::class.java).setAction(STOP),PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
            val show=PendingIntent.getService(this,3,Intent(this,ShakeOverlayService::class.java).setAction(SHOW),PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
            val note=Notification.Builder(this,CHANNEL).setSmallIcon(R.drawable.ic_flowtype).setContentTitle("PESUDA.AI voice shortcut is on").setContentText("Shake to show the mic. It hides after 30 seconds idle.").setContentIntent(open).setOngoing(true).setOnlyAlertOnce(true).setCategory(Notification.CATEGORY_SERVICE).addAction(Notification.Action.Builder(null,"Show icon",show).build()).addAction(Notification.Action.Builder(null,"Turn off",stop).build()).build()
            try{if(Build.VERSION.SDK_INT>=34)startForeground(41,note,ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)else startForeground(41,note);foreground=true;visibility.enable();startSensor()}
            catch(_:Exception){Toast.makeText(this,"Open PESUDA.AI and enable the shortcut again.",Toast.LENGTH_LONG).show();stopSelf();return START_NOT_STICKY}
        }
        startSensor()
        if(intent!=null&&intent.action!=RESUME)showBubble()
        return START_STICKY
    }
    private fun unlocked()=(getSystemService(POWER_SERVICE)as PowerManager).isInteractive&&!(getSystemService(KEYGUARD_SERVICE)as KeyguardManager).isKeyguardLocked
    private fun startSensor(){
        if(!foreground)return
        if(!unlocked()){scheduleSensorHealth();return}
        if(!listening){
            val sensor=sensors.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
            // No batching: deliver motion to the main handler as it occurs.
            if(sensor!=null){try{listening=sensors.registerListener(this,sensor,SensorManager.SENSOR_DELAY_GAME,0,main)}catch(_:Exception){listening=false}}
            lastSensorAt=SystemClock.elapsedRealtime();shake.reset()
            if(!listening&&!sensorNoticeShown){sensorNoticeShown=true;Toast.makeText(this,"Shake sensing is unavailable. Use Show icon in the PESUDA.AI notification.",Toast.LENGTH_SHORT).show()}
        }
        scheduleSensorHealth()
    }
    private fun stopSensor(){main.removeCallbacks(sensorHealth);if(listening)sensors.unregisterListener(this);listening=false;shake.reset()}
    override fun onSensorChanged(event:SensorEvent){
        if(event.sensor.type!=Sensor.TYPE_ACCELEROMETER||event.values.size<3||!foreground||!listening)return
        lastSensorAt=SystemClock.elapsedRealtime()
        if(unlocked()&&shake.sample(event.values[0].toDouble(),event.values[1].toDouble(),event.values[2].toDouble(),event.timestamp/1000000L))showBubble()
    }
    override fun onAccuracyChanged(sensor:Sensor?,accuracy:Int){}
    @Suppress("DEPRECATION") private fun screenSize()=DisplayMetrics().also{windows.defaultDisplay.getRealMetrics(it)}
    private fun remember(view:View){
        val metrics=screenSize();val location=IntArray(2);view.getLocationOnScreen(location)
        anchor=FloatingAnchor((location[0]+view.width/2f)/metrics.widthPixels.coerceAtLeast(1),(location[1]+view.height/2f)/metrics.heightPixels.coerceAtLeast(1)).safe()
        getSharedPreferences("flowtype_overlay",MODE_PRIVATE).edit().putFloat("x",anchor.x).putFloat("y",anchor.y).apply()
    }
    private fun scheduleIdle(){main.removeCallbacks(idleTimeout);idle.remaining(SystemClock.elapsedRealtime())?.let{main.postDelayed(idleTimeout,it)}}
    private fun cancelLongPress(){longPressAction?.let{main.removeCallbacks(it)};longPressAction=null}
    private fun closeShortcut(){saveEnabled(false);foreground=false;visibility.stop();stopSensor();hideBubble();CaptureActivity.stopActive();stopForeground(STOP_FOREGROUND_REMOVE);stopSelf()}
    private fun dismissShortcutMenu(resumeIdle:Boolean=true){
        val menu=shortcutMenu;shortcutMenu=null;if(menu!=null)try{windows.removeView(menu)}catch(_:Exception){}
        if(resumeIdle&&bubble!=null){idle.touchEnded(SystemClock.elapsedRealtime());scheduleIdle()}
    }
    private fun showShortcutMenu(view:View){
        if(bubble!==view||!foreground||!unlocked()||CaptureActivity.isOpen())return
        val icon=position?:return
        idle.touchStarted(SystemClock.elapsedRealtime());main.removeCallbacks(idleTimeout)
        if(shortcutMenu!=null)return
        val metrics=screenSize();val width=dip(200).coerceAtMost(metrics.widthPixels-dip(16))
        val menu=LinearLayout(this).apply{tag="pesuda-shortcut-menu";orientation=LinearLayout.VERTICAL;setPadding(dip(12),dip(12),dip(12),dip(10));background=voiceBackground(this@ShakeOverlayService,VoiceColors.body,18,true)}
        menu.addView(TextView(this).apply{text="Voice shortcut";textSize=14f;setTextColor(VoiceColors.ink);typeface=android.graphics.Typeface.create("sans-serif-medium",android.graphics.Typeface.NORMAL)})
        menu.addView(TextView(this).apply{text="Close turns off the floating mic and shake shortcut.";textSize=12f;setTextColor(VoiceColors.muted);setPadding(0,dip(4),0,dip(8))})
        menu.addView(voiceButton(this,"Close",true){closeShortcut()}.apply{minimumHeight=dip(48);contentDescription="Close floating mic and turn off shake shortcut"},LinearLayout.LayoutParams(-1,-2))
        menu.addView(voiceButton(this,"Cancel",false){dismissShortcutMenu()}.apply{minimumHeight=dip(48)},LinearLayout.LayoutParams(-1,-2).apply{topMargin=dip(4)})
        menu.measure(View.MeasureSpec.makeMeasureSpec(width,View.MeasureSpec.EXACTLY),View.MeasureSpec.makeMeasureSpec((metrics.heightPixels-dip(76)).coerceAtLeast(dip(100)),View.MeasureSpec.AT_MOST))
        val layout=WindowManager.LayoutParams(width,WindowManager.LayoutParams.WRAP_CONTENT,WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,PixelFormat.TRANSLUCENT).apply{
            gravity=Gravity.TOP or Gravity.LEFT;x=(icon.x+dip(24)-width/2).coerceIn(dip(8),(metrics.widthPixels-width-dip(8)).coerceAtLeast(dip(8)))
            val above=icon.y-menu.measuredHeight-dip(8);y=(if(above>=dip(28))above else icon.y+dip(56)).coerceIn(dip(28),(metrics.heightPixels-menu.measuredHeight-dip(48)).coerceAtLeast(dip(28)))
        }
        menu.setOnTouchListener{_,event->if(event.actionMasked==MotionEvent.ACTION_OUTSIDE){dismissShortcutMenu();true}else false}
        try{windows.addView(menu,layout);shortcutMenu=menu}catch(_:Exception){idle.touchEnded(SystemClock.elapsedRealtime());scheduleIdle();Toast.makeText(this,"Use Turn off in the PESUDA.AI notification to close the shortcut.",Toast.LENGTH_LONG).show()}
    }
    private fun showBubble(){
        if(bubble!=null){repositionBubble();idle.interaction(SystemClock.elapsedRealtime());scheduleIdle();return}
        if(!visibility.mayShow(unlocked(),CaptureActivity.isOpen())||!SystemSettings.canDrawOverlays(this))return
        val metrics=screenSize();val size=dip(48);val margin=dip(8)
        val view=RoundVoiceAction(this,"mic",true,4)
        val layout=WindowManager.LayoutParams(size,size,WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,PixelFormat.TRANSLUCENT).apply{
            gravity=Gravity.TOP or Gravity.LEFT;x=(anchor.x*metrics.widthPixels-size/2).toInt().coerceIn(margin,(metrics.widthPixels-size-margin).coerceAtLeast(margin));y=(anchor.y*metrics.heightPixels-size/2).toInt().coerceIn(dip(28),(metrics.heightPixels-size-dip(48)).coerceAtLeast(dip(28)))
        }
        var downX=0f;var downY=0f;var startX=0;var startY=0;var moved=false;var longPressed=false
        view.contentDescription="Start voice dictation. Long press for Close."
        view.tooltipText="Tap to record · Hold for Close"
        view.setOnLongClickListener{longPressed=true;cancelLongPress();view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS);showShortcutMenu(view);true}
        view.setOnClickListener{
            if(shortcutMenu!=null){dismissShortcutMenu();return@setOnClickListener}
            if(!unlocked()||!visibility.beginCapture())return@setOnClickListener
            remember(view);val generation=visibility.generation
            val insertionSession=FloatingInsertion.begin()
            try{
                startActivity(Intent(this,CaptureActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_EXCLUDE_FROM_RECENTS).putExtra(CaptureActivity.ANCHOR_X,anchor.x).putExtra(CaptureActivity.ANCHOR_Y,anchor.y).putExtra(CaptureActivity.RESTORE_ICON,true).putExtra(CAPTURE_GENERATION,generation).putExtra(CaptureActivity.INSERTION_SESSION,insertionSession))
                hideBubble()
                main.postDelayed({if(foreground&&visibility.generation==generation&&!CaptureActivity.isOpen()){visibility.captureEnded(generation);showBubble()}},1500)
            }catch(_:Exception){FloatingInsertion.end(insertionSession);visibility.captureEnded();Toast.makeText(this,"Open PESUDA.AI to start the recorder on this device.",Toast.LENGTH_LONG).show()}
        }
        view.setOnTouchListener{_,event->when(event.actionMasked){
            MotionEvent.ACTION_DOWN->{cancelLongPress();idle.touchStarted(SystemClock.elapsedRealtime());scheduleIdle();downX=event.rawX;downY=event.rawY;startX=layout.x;startY=layout.y;moved=false;longPressed=false;if(shortcutMenu==null){val action=Runnable{longPressAction=null;if(bubble===view&&!moved)view.performLongClick()};longPressAction=action;main.postDelayed(action,ViewConfiguration.getLongPressTimeout().toLong())};true}
            MotionEvent.ACTION_MOVE->{val dx=event.rawX-downX;val dy=event.rawY-downY;if(kotlin.math.abs(dx)+kotlin.math.abs(dy)>ViewConfiguration.get(this).scaledTouchSlop){moved=true;cancelLongPress()};if(moved&&!longPressed){layout.x=(startX+dx.toInt()).coerceIn(margin,(metrics.widthPixels-size-margin).coerceAtLeast(margin));layout.y=(startY+dy.toInt()).coerceIn(dip(28),(metrics.heightPixels-size-dip(48)).coerceAtLeast(dip(28)));try{windows.updateViewLayout(view,layout)}catch(_:Exception){hideBubble()}};true}
            MotionEvent.ACTION_UP->{cancelLongPress();if(shortcutMenu==null){idle.touchEnded(SystemClock.elapsedRealtime());scheduleIdle()};if(!longPressed){if(moved){layout.x=if(layout.x<metrics.widthPixels/2)margin else metrics.widthPixels-size-margin;try{windows.updateViewLayout(view,layout);view.post{if(bubble===view)remember(view)}}catch(_:Exception){hideBubble()}}else view.performClick()};true}
            MotionEvent.ACTION_CANCEL->{cancelLongPress();if(shortcutMenu==null){idle.touchEnded(SystemClock.elapsedRealtime());scheduleIdle()};true}
            else->false
        }}
        try{windows.addView(view,layout);bubble=view;position=layout;idle.shown(SystemClock.elapsedRealtime());scheduleIdle()}catch(_:Exception){Toast.makeText(this,"Floating icon could not open. Check overlay permission.",Toast.LENGTH_SHORT).show()}
    }
    override fun onConfigurationChanged(config:android.content.res.Configuration){super.onConfigurationChanged(config);cancelLongPress();dismissShortcutMenu();repositionBubble()}
    private fun repositionBubble(){
        val view=bubble?:return;val layout=position?:return;val metrics=screenSize();val size=dip(48);val margin=dip(8)
        layout.x=(anchor.x*metrics.widthPixels-size/2).toInt().coerceIn(margin,(metrics.widthPixels-size-margin).coerceAtLeast(margin))
        layout.y=(anchor.y*metrics.heightPixels-size/2).toInt().coerceIn(dip(28),(metrics.heightPixels-size-dip(48)).coerceAtLeast(dip(28)))
        try{windows.updateViewLayout(view,layout)}catch(_:Exception){hideBubble()}
    }
    private fun hideBubble(){cancelLongPress();dismissShortcutMenu(false);main.removeCallbacks(idleTimeout);idle.hidden();bubble?.let{try{remember(it)}catch(_:Exception){};try{windows.removeView(it)}catch(_:Exception){}};bubble=null;position=null}
    override fun onDestroy(){if(activeService?.get()===this)activeService=null;foreground=false;visibility.stop();main.removeCallbacksAndMessages(null);stopSensor();hideBubble();CaptureActivity.stopActive();try{unregisterReceiver(screen)}catch(_:Exception){};stopForeground(STOP_FOREGROUND_REMOVE);super.onDestroy()}
    companion object{
        fun disable(context:Context){context.getSharedPreferences("flowtype_overlay",MODE_PRIVATE).edit().putBoolean("enabled",false).apply();context.stopService(Intent(context,ShakeOverlayService::class.java))}
        fun resumeIfEnabled(context:Context){
            activeService?.get()?.let{service->if(service.foreground){service.checkSensorHealth();return}}
            if(context.getSharedPreferences("flowtype_overlay",MODE_PRIVATE).getBoolean("enabled",false)&&SystemSettings.canDrawOverlays(context)){
                try{context.startForegroundService(Intent(context,ShakeOverlayService::class.java).setAction(RESUME))}catch(_:Exception){}
            }
        }
        private const val RESUME="com.flowtype.app.RESUME_SHAKE"
        const val STOP="com.flowtype.app.STOP_SHAKE";const val SHOW="com.flowtype.app.SHOW_ICON";const val CAPTURE_GENERATION="capture_generation";private const val CHANNEL="flowtype-shake";private var activeService:WeakReference<ShakeOverlayService>?=null
        fun startFromApp():Boolean{
            val service=activeService?.get()?:return false
            if(!service.foreground||!service.unlocked()||CaptureActivity.isOpen())return false
            service.showBubble()
            return service.bubble?.performClick()?:false
        }
        fun restoreAfterCapture(generation:Int){activeService?.get()?.let{service->service.main.post{if(service.foreground&&service.visibility.captureEnded(generation))service.showBubble()}}}
    }
}
