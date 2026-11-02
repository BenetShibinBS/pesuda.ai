package com.flowtype.app

import android.app.KeyguardManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.hardware.Sensor
import android.hardware.SensorManager
import android.os.Looper
import android.os.PowerManager
import android.os.SystemClock
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.ViewGroup
import android.view.WindowManager
import android.widget.Button
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadow.api.Shadow
import org.robolectric.shadows.ShadowSensor
import org.robolectric.shadows.ShadowSettings
import org.robolectric.shadows.ShadowWindowManagerImpl
import java.io.File
import java.time.Duration

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[28],qualifiers="w360dp-h800dp-mdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ShortcutCloseMenuTest {
    private val app get()=RuntimeEnvironment.getApplication()
    @Before fun prepare(){
        ShadowSettings.setCanDrawOverlays(true)
        shadowOf(app.getSystemService(Context.POWER_SERVICE)as PowerManager).setIsInteractive(true)
        shadowOf(app.getSystemService(Context.KEYGUARD_SERVICE)as KeyguardManager).setKeyguardLocked(false)
        shadowOf(app.getSystemService(Context.SENSOR_SERVICE)as SensorManager).addSensor(ShadowSensor.newInstance(Sensor.TYPE_ACCELEROMETER))
    }
    private fun roots(service:ShakeOverlayService)=Shadow.extract<ShadowWindowManagerImpl>(service.getSystemService(Context.WINDOW_SERVICE)as WindowManager).views
    private fun icon(service:ShakeOverlayService)=roots(service).filterIsInstance<RoundVoiceAction>().single()
    private fun menu(service:ShakeOverlayService)=roots(service).firstOrNull{it.tag=="pesuda-shortcut-menu"}
    private fun button(root:View,text:String):Button?{
        if(root is Button&&root.text.toString()==text)return root
        if(root is ViewGroup)for(i in 0 until root.childCount)button(root.getChildAt(i),text)?.let{return it}
        return null
    }
    private fun waitMs(ms:Long)=shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(ms))
    private fun touch(view:View,action:Int,x:Float=24f,y:Float=24f){
        val event=MotionEvent.obtain(SystemClock.uptimeMillis(),SystemClock.uptimeMillis(),action,x,y,0)
        try{assertTrue(view.dispatchTouchEvent(event))}finally{event.recycle()}
    }
    private fun hold(view:View){touch(view,MotionEvent.ACTION_DOWN);waitMs(ViewConfiguration.getLongPressTimeout().toLong()+1)}
    private fun running(check:(ShakeOverlayService)->Unit){
        val controller=Robolectric.buildService(ShakeOverlayService::class.java).create();val service=controller.get()
        try{service.onStartCommand(Intent(app,ShakeOverlayService::class.java),0,1);check(service)}finally{controller.destroy()}
    }
    @Test fun longPressAndReleaseOpensMenuWithoutRecording()=running{service->
        val mic=icon(service);hold(mic);touch(mic,MotionEvent.ACTION_UP)
        val popup=menu(service)!!;assertNotNull(button(popup,"Close"));assertNotNull(button(popup,"Cancel"))
        assertNull(shadowOf(service).nextStartedActivity);assertSame(mic,icon(service))
        assertTrue(mic.contentDescription.toString().contains("Long press"))
    }
    @Test fun shortTapStillStartsCaptureAndRestoresMic()=running{service->
        val mic=icon(service);touch(mic,MotionEvent.ACTION_DOWN);waitMs(40);touch(mic,MotionEvent.ACTION_UP)
        val intent=shadowOf(service).nextStartedActivity!!;assertEquals(CaptureActivity::class.java.name,intent.component!!.className)
        assertTrue(roots(service).isEmpty());assertNull(menu(service))
        ShakeOverlayService.restoreAfterCapture(intent.getIntExtra(ShakeOverlayService.CAPTURE_GENERATION,-1));waitMs(1)
        assertEquals(1,roots(service).filterIsInstance<RoundVoiceAction>().size)
    }
    @Test fun draggingCancelsHoldAndNeverRecords()=running{service->
        val mic=icon(service);touch(mic,MotionEvent.ACTION_DOWN);touch(mic,MotionEvent.ACTION_MOVE,-80f,90f)
        waitMs(ViewConfiguration.getLongPressTimeout().toLong()+1);touch(mic,MotionEvent.ACTION_UP,-80f,90f)
        assertNull(menu(service));assertNull(shadowOf(service).nextStartedActivity)
        val params=mic.layoutParams as WindowManager.LayoutParams
        assertTrue(params.x==service.dip(8)||params.x+params.width==app.resources.displayMetrics.widthPixels-service.dip(8))
    }
    @Test fun cancelledTouchDoesNotOpenMenuOrRecorder()=running{service->
        val mic=icon(service);touch(mic,MotionEvent.ACTION_DOWN);touch(mic,MotionEvent.ACTION_CANCEL);waitMs(1000)
        assertNull(menu(service));assertNull(shadowOf(service).nextStartedActivity);assertSame(mic,icon(service))
    }
    @Test fun cancelKeepsShortcutEnabledAndRestartsIdleTimeout()=running{service->
        val mic=icon(service);hold(mic);touch(mic,MotionEvent.ACTION_UP);waitMs(31000)
        assertNotNull(menu(service));assertSame(mic,icon(service))
        button(menu(service)!!,"Cancel")!!.performClick();assertNull(menu(service))
        assertTrue(app.getSharedPreferences("flowtype_overlay",Context.MODE_PRIVATE).getBoolean("enabled",false))
        waitMs(29999);assertSame(mic,icon(service));waitMs(1);assertTrue(roots(service).isEmpty())
    }
    @Test fun outsideTouchDismissesMenuWithoutRecording()=running{service->
        hold(icon(service));touch(icon(service),MotionEvent.ACTION_UP)
        touch(menu(service)!!,MotionEvent.ACTION_OUTSIDE)
        assertNull(menu(service));assertNull(shadowOf(service).nextStartedActivity);assertNotNull(icon(service))
    }
    @Test fun closeStopsSensorAndCannotBeResurrectedByWakeOrCaptureCallback()=running{service->
        val sensors=shadowOf(app.getSystemService(Context.SENSOR_SERVICE)as SensorManager);assertTrue(sensors.hasListener(service))
        hold(icon(service));touch(icon(service),MotionEvent.ACTION_UP);button(menu(service)!!,"Close")!!.performClick()
        assertTrue(roots(service).isEmpty());assertFalse(sensors.hasListener(service))
        assertFalse(app.getSharedPreferences("flowtype_overlay",Context.MODE_PRIVATE).getBoolean("enabled",true))
        ShakeOverlayService.restoreAfterCapture(0);app.sendBroadcast(Intent(Intent.ACTION_USER_PRESENT));waitMs(32000)
        ShakeOverlayService.resumeIfEnabled(app);assertFalse(ShakeOverlayService.startFromApp())
        assertTrue(roots(service).isEmpty());assertFalse(sensors.hasListener(service));assertNull(shadowOf(service).nextStartedActivity)
        assertEquals(Service.START_NOT_STICKY,service.onStartCommand(null,0,2))
    }
    @Test fun explicitEnableAfterCloseRestoresNormalTap()=running{service->
        icon(service).performLongClick();button(menu(service)!!,"Close")!!.performClick()
        service.onStartCommand(Intent(app,ShakeOverlayService::class.java),0,2)
        assertTrue(app.getSharedPreferences("flowtype_overlay",Context.MODE_PRIVATE).getBoolean("enabled",false))
        icon(service).performClick();assertEquals(CaptureActivity::class.java.name,shadowOf(service).nextStartedActivity!!.component!!.className)
    }
    @Test fun screenOffRemovesBothOverlaysAndPendingHold()=running{service->
        hold(icon(service));assertNotNull(menu(service))
        shadowOf(app.getSystemService(Context.POWER_SERVICE)as PowerManager).setIsInteractive(false)
        app.sendBroadcast(Intent(Intent.ACTION_SCREEN_OFF));waitMs(1000)
        assertTrue(roots(service).isEmpty());assertNull(shadowOf(service).nextStartedActivity)
    }
    @Test fun rotationDismissesMenuAndAllowsAnotherHold()=running{service->
        hold(icon(service));touch(icon(service),MotionEvent.ACTION_UP)
        service.onConfigurationChanged(android.content.res.Configuration(app.resources.configuration));assertNull(menu(service))
        hold(icon(service));touch(icon(service),MotionEvent.ACTION_UP);assertNotNull(menu(service))
        assertNull(shadowOf(service).nextStartedActivity)
    }
    @Test fun accessibleLongClickHasReachableButtonsAndRendersSageMenu()=running{service->
        assertTrue(icon(service).performLongClick());val popup=menu(service)!!
        popup.measure(View.MeasureSpec.makeMeasureSpec(200,View.MeasureSpec.EXACTLY),View.MeasureSpec.makeMeasureSpec(700,View.MeasureSpec.AT_MOST));popup.layout(0,0,popup.measuredWidth,popup.measuredHeight)
        for(label in listOf("Close","Cancel")){val action=button(popup,label)!!;assertTrue(action.isEnabled);assertTrue(action.height>=48);assertTrue(action.right<=popup.width);assertTrue(action.bottom<=popup.height)}
        val image=Bitmap.createBitmap(popup.width,popup.height,Bitmap.Config.ARGB_8888);popup.draw(Canvas(image))
        val file=File("build/reports/voice-ui/android-close-menu.png");file.parentFile!!.mkdirs();file.outputStream().use{image.compress(Bitmap.CompressFormat.PNG,100,it)};image.recycle()
    }
}
