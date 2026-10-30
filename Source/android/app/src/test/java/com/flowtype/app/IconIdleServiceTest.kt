package com.flowtype.app

import android.app.KeyguardManager
import android.content.Context
import android.content.Intent
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorManager
import android.os.Looper
import android.os.PowerManager
import android.view.WindowManager
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadow.api.Shadow
import org.robolectric.shadows.ShadowSettings
import org.robolectric.shadows.ShadowWindowManagerImpl
import org.robolectric.shadows.ShadowSensor
import java.time.Duration

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[28],qualifiers="w360dp-h800dp-mdpi")
class IconIdleServiceTest {
    private val app get()=RuntimeEnvironment.getApplication()
    @Before fun unlocked(){ShadowSettings.setCanDrawOverlays(true);shadowOf(app.getSystemService(Context.POWER_SERVICE)as PowerManager).setIsInteractive(true);shadowOf(app.getSystemService(Context.KEYGUARD_SERVICE)as KeyguardManager).setKeyguardLocked(false)}
    private fun icons(service:ShakeOverlayService)=Shadow.extract<ShadowWindowManagerImpl>(service.getSystemService(Context.WINDOW_SERVICE)as WindowManager).views.filterIsInstance<RoundVoiceAction>()
    private fun waitMs(ms:Long)=shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(ms))
    @Test fun idleIconHidesAtThirtySecondsThenShakeRevealsIt(){
        val sensor=ShadowSensor.newInstance(Sensor.TYPE_ACCELEROMETER);shadowOf(app.getSystemService(Context.SENSOR_SERVICE)as SensorManager).addSensor(sensor)
        val controller=Robolectric.buildService(ShakeOverlayService::class.java).create();val service=controller.get()
        try{service.onStartCommand(Intent(app,ShakeOverlayService::class.java),0,1);assertEquals(1,icons(service).size);waitMs(29999);assertEquals(1,icons(service).size);waitMs(1);assertTrue(icons(service).isEmpty())
            fun sample(x:Float,time:Long){val event=SensorEvent::class.java.getDeclaredConstructor(Int::class.javaPrimitiveType).apply{isAccessible=true}.newInstance(3);event.sensor=sensor;event.timestamp=time*1000000L;event.values[0]=x;event.values[2]=9.8f;service.onSensorChanged(event)}
            sample(0f,31000);sample(15f,31100);sample(-15f,31280);assertEquals(1,icons(service).size)
        }finally{controller.destroy()}
    }
    @Test fun explicitShowRefreshesTimeoutAndHidingDoesNotStopService(){val controller=Robolectric.buildService(ShakeOverlayService::class.java).create();val service=controller.get();try{service.onStartCommand(Intent(app,ShakeOverlayService::class.java),0,1);waitMs(29000);service.onStartCommand(Intent(app,ShakeOverlayService::class.java).setAction(ShakeOverlayService.SHOW),0,2);waitMs(29999);assertEquals(1,icons(service).size);waitMs(1);assertTrue(icons(service).isEmpty());service.onStartCommand(Intent(app,ShakeOverlayService::class.java),0,3);assertEquals(1,icons(service).size)}finally{controller.destroy()}}
    @Test fun unlockDoesNotResurrectAnIdleHiddenIcon(){val controller=Robolectric.buildService(ShakeOverlayService::class.java).create();val service=controller.get();try{service.onStartCommand(Intent(app,ShakeOverlayService::class.java),0,1);waitMs(30000);assertTrue(icons(service).isEmpty());app.sendBroadcast(Intent(Intent.ACTION_USER_PRESENT));shadowOf(Looper.getMainLooper()).idle();assertTrue(icons(service).isEmpty())}finally{controller.destroy()}}
    @Test fun stoppedServiceCannotBeBroughtBackByOldIdleTimer(){val controller=Robolectric.buildService(ShakeOverlayService::class.java).create();val service=controller.get();service.onStartCommand(Intent(app,ShakeOverlayService::class.java),0,1);assertEquals(1,icons(service).size);controller.destroy();waitMs(60000);assertTrue(icons(service).isEmpty())}
    @Test fun mainStartReusesHiddenShortcutAndRestoresIconAfterCapture(){
        val controller=Robolectric.buildService(ShakeOverlayService::class.java).create();val service=controller.get()
        try{service.onStartCommand(Intent(app,ShakeOverlayService::class.java),0,1);waitMs(30000);assertTrue(icons(service).isEmpty());assertTrue(ShakeOverlayService.startFromApp());val intent=shadowOf(service).nextStartedActivity;assertEquals(CaptureActivity::class.java.name,intent.component!!.className);assertTrue(intent.getBooleanExtra(CaptureActivity.RESTORE_ICON,false));assertTrue(icons(service).isEmpty());ShakeOverlayService.restoreAfterCapture(intent.getIntExtra(ShakeOverlayService.CAPTURE_GENERATION,-1));shadowOf(Looper.getMainLooper()).idle();assertEquals(1,icons(service).size)}finally{controller.destroy()}
        assertFalse(ShakeOverlayService.startFromApp())
    }

    private fun sensor():Sensor=ShadowSensor.newInstance(Sensor.TYPE_ACCELEROMETER).also{shadowOf(app.getSystemService(Context.SENSOR_SERVICE)as SensorManager).addSensor(it)}
    private fun sample(service:ShakeOverlayService,sensor:Sensor,x:Float,time:Long){val event=SensorEvent::class.java.getDeclaredConstructor(Int::class.javaPrimitiveType).apply{isAccessible=true}.newInstance(3);event.sensor=sensor;event.timestamp=time*1000000L;event.values[0]=x;event.values[2]=9.8f;service.onSensorChanged(event)}
    @Test fun enabledMonitorCanRestartWithoutAutomaticallyShowingMicOrRecording(){
        val sensor=sensor();val first=Robolectric.buildService(ShakeOverlayService::class.java).create();first.get().onStartCommand(Intent(app,ShakeOverlayService::class.java),0,1);first.destroy()
        val restarted=Robolectric.buildService(ShakeOverlayService::class.java).create();val service=restarted.get()
        try{assertEquals(android.app.Service.START_STICKY,service.onStartCommand(null,0,2));assertTrue(icons(service).isEmpty());sample(service,sensor,0f,1000);sample(service,sensor,10f,1100);sample(service,sensor,-10f,1250);assertEquals(1,icons(service).size);assertNull(shadowOf(service).nextStartedActivity)}finally{restarted.destroy()}
    }
    @Test fun disabledMonitorIsNotRestoredBySystemRestart(){
        sensor();app.getSharedPreferences("flowtype_overlay",Context.MODE_PRIVATE).edit().putBoolean("enabled",false).commit();val controller=Robolectric.buildService(ShakeOverlayService::class.java).create();val service=controller.get()
        try{assertEquals(android.app.Service.START_NOT_STICKY,service.onStartCommand(null,0,1));assertTrue(icons(service).isEmpty());assertFalse(shadowOf(app.getSystemService(Context.SENSOR_SERVICE)as SensorManager).hasListener(service))}finally{controller.destroy()}
    }
    @Test fun sensorDeliveryFailureIsRetriedAndExplicitStopCancelsRecovery(){
        sensor();val sensors=shadowOf(app.getSystemService(Context.SENSOR_SERVICE)as SensorManager);sensors.setForceListenersToFail(true)
        val controller=Robolectric.buildService(ShakeOverlayService::class.java).create();val service=controller.get()
        try{service.onStartCommand(Intent(app,ShakeOverlayService::class.java),0,1);assertFalse(sensors.hasListener(service));sensors.setForceListenersToFail(false);waitMs(6000);assertTrue(sensors.hasListener(service));service.onStartCommand(Intent(app,ShakeOverlayService::class.java).setAction(ShakeOverlayService.STOP),0,2);assertFalse(sensors.hasListener(service));waitMs(12000);assertFalse(sensors.hasListener(service));assertFalse(app.getSharedPreferences("flowtype_overlay",Context.MODE_PRIVATE).getBoolean("enabled",true))}finally{controller.destroy()}
    }
    @Test fun staleRegisteredSensorIsReattachedAfterDeliveryStops(){
        val sensor=sensor();val manager=app.getSystemService(Context.SENSOR_SERVICE)as SensorManager;val sensors=shadowOf(manager)
        val controller=Robolectric.buildService(ShakeOverlayService::class.java).create();val service=controller.get()
        try{service.onStartCommand(Intent(app,ShakeOverlayService::class.java),0,1);assertTrue(sensors.hasListener(service));manager.unregisterListener(service);assertFalse(sensors.hasListener(service));waitMs(6000);assertTrue(sensors.hasListener(service));waitMs(24000);assertTrue(icons(service).isEmpty());sample(service,sensor,0f,31000);sample(service,sensor,10f,31100);sample(service,sensor,-10f,31250);assertEquals(1,icons(service).size)}finally{controller.destroy()}
    }
    @Test fun screenWakeResumesSensorButNeedsShakeToRevealHiddenIcon(){
        val sensor=sensor();val power=shadowOf(app.getSystemService(Context.POWER_SERVICE)as PowerManager);val sensors=shadowOf(app.getSystemService(Context.SENSOR_SERVICE)as SensorManager)
        val controller=Robolectric.buildService(ShakeOverlayService::class.java).create();val service=controller.get()
        try{service.onStartCommand(Intent(app,ShakeOverlayService::class.java),0,1);power.setIsInteractive(false);app.sendBroadcast(Intent(Intent.ACTION_SCREEN_OFF));shadowOf(Looper.getMainLooper()).idle();assertFalse(sensors.hasListener(service));assertTrue(icons(service).isEmpty());power.setIsInteractive(true);app.sendBroadcast(Intent(Intent.ACTION_USER_PRESENT));shadowOf(Looper.getMainLooper()).idle();assertTrue(sensors.hasListener(service));assertTrue(icons(service).isEmpty());sample(service,sensor,0f,1000);sample(service,sensor,10f,1100);sample(service,sensor,-10f,1250);assertEquals(1,icons(service).size)}finally{controller.destroy()}
    }
    @Test fun configurationChangeMovesStaleOffscreenIconBackInsideDisplay(){
        val controller=Robolectric.buildService(ShakeOverlayService::class.java).create();val service=controller.get()
        try{service.onStartCommand(Intent(app,ShakeOverlayService::class.java),0,1);val icon=icons(service).single();val params=icon.layoutParams as WindowManager.LayoutParams;params.x=9999;params.y=9999;service.onConfigurationChanged(android.content.res.Configuration(app.resources.configuration));val adjusted=icon.layoutParams as WindowManager.LayoutParams;assertTrue(adjusted.x>=service.dip(8));assertTrue(adjusted.x+adjusted.width<=app.resources.displayMetrics.widthPixels-service.dip(8));assertTrue(adjusted.y<9999)}finally{controller.destroy()}
    }


    @Test fun delayedUnlockAfterWakeBroadcastStillResumesShake(){
        val sensor=sensor();val power=shadowOf(app.getSystemService(Context.POWER_SERVICE)as PowerManager);val keyguard=shadowOf(app.getSystemService(Context.KEYGUARD_SERVICE)as KeyguardManager);val sensors=shadowOf(app.getSystemService(Context.SENSOR_SERVICE)as SensorManager)
        val controller=Robolectric.buildService(ShakeOverlayService::class.java).create();val service=controller.get()
        try{
            service.onStartCommand(Intent(app,ShakeOverlayService::class.java),0,1)
            power.setIsInteractive(false);keyguard.setKeyguardLocked(true);app.sendBroadcast(Intent(Intent.ACTION_SCREEN_OFF));waitMs(1)
            power.setIsInteractive(true);app.sendBroadcast(Intent(Intent.ACTION_SCREEN_ON));app.sendBroadcast(Intent(Intent.ACTION_USER_PRESENT));waitMs(1)
            assertFalse(sensors.hasListener(service));waitMs(7000);assertFalse(sensors.hasListener(service))
            keyguard.setKeyguardLocked(false);waitMs(2000)
            assertTrue("Late unlock must resume without another broadcast",sensors.hasListener(service));assertTrue(icons(service).isEmpty())
            sample(service,sensor,0f,10000);sample(service,sensor,10f,10100);sample(service,sensor,-10f,10250)
            assertEquals(1,icons(service).size);assertNull(shadowOf(service).nextStartedActivity)
        }finally{controller.destroy()}
    }
    @Test fun screenStateRecoverySurvivesMissingBroadcasts(){
        sensor();val power=shadowOf(app.getSystemService(Context.POWER_SERVICE)as PowerManager);val sensors=shadowOf(app.getSystemService(Context.SENSOR_SERVICE)as SensorManager)
        val controller=Robolectric.buildService(ShakeOverlayService::class.java).create();val service=controller.get()
        try{
            service.onStartCommand(Intent(app,ShakeOverlayService::class.java),0,1)
            power.setIsInteractive(false);waitMs(2000);assertFalse(sensors.hasListener(service));assertTrue(icons(service).isEmpty())
            power.setIsInteractive(true);waitMs(2000);assertTrue(sensors.hasListener(service));assertTrue(icons(service).isEmpty())
            service.onStartCommand(Intent(app,ShakeOverlayService::class.java).setAction(ShakeOverlayService.STOP),0,2)
            app.sendBroadcast(Intent(Intent.ACTION_USER_PRESENT));waitMs(12000);assertFalse(sensors.hasListener(service));assertTrue(icons(service).isEmpty())
        }finally{controller.destroy()}
    }
    @Test fun repeatedIdleAndWakeCyclesKeepShakeAvailable(){
        val sensor=sensor();val power=shadowOf(app.getSystemService(Context.POWER_SERVICE)as PowerManager)
        val controller=Robolectric.buildService(ShakeOverlayService::class.java).create();val service=controller.get()
        try{
            service.onStartCommand(Intent(app,ShakeOverlayService::class.java),0,1)
            for(cycle in 1..8){
                waitMs(30000);assertTrue(icons(service).isEmpty())
                power.setIsInteractive(false);app.sendBroadcast(Intent(Intent.ACTION_SCREEN_OFF));waitMs(1)
                power.setIsInteractive(true);app.sendBroadcast(Intent(Intent.ACTION_USER_PRESENT));waitMs(1)
                val time=cycle*40000L;sample(service,sensor,0f,time);sample(service,sensor,10f,time+100);sample(service,sensor,-10f,time+250)
                assertEquals("cycle $cycle",1,icons(service).size);assertNull(shadowOf(service).nextStartedActivity)
            }
        }finally{controller.destroy()}
    }

}
