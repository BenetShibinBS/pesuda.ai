package com.flowtype.app

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Looper
import android.provider.Settings as SystemSettings
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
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
import org.robolectric.shadows.ShadowSettings
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[28],qualifiers="w360dp-h800dp-mdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class AccessSetupActivityTest {
    private val app get()=RuntimeEnvironment.getApplication()
    @Before fun reset(){app.getSharedPreferences("flowtype_access_setup",Context.MODE_PRIVATE).edit().clear().commit();shadowOf(app).denyPermissions(Manifest.permission.RECORD_AUDIO);ShadowSettings.setCanDrawOverlays(false)}
    private fun labels(view:View):List<TextView>{val result=mutableListOf<TextView>();if(view is TextView)result.add(view);if(view is ViewGroup)for(i in 0 until view.childCount)result.addAll(labels(view.getChildAt(i)));return result}
    private fun button(activity:AccessSetupActivity,title:String)=labels(activity.findViewById(android.R.id.content)).first{it.text.toString()==title}
    @Test fun launcherRoutesFirstOpenToPermissionSetup(){val controller=Robolectric.buildActivity(MainActivity::class.java).create();assertEquals(AccessSetupActivity::class.java.name,shadowOf(controller.get()).nextStartedActivity.component!!.className);controller.destroy()}
    @Test fun returningUserGoesStraightToMain(){AccessSetupPreferences(app).seen=true;val controller=Robolectric.buildActivity(MainActivity::class.java).create();assertNull(shadowOf(controller.get()).nextStartedActivity);assertFalse(controller.get().isFinishing);controller.destroy()}
    @Test fun welcomeDoesNotPromptOrStartAnyRecording(){val controller=Robolectric.buildActivity(AccessSetupActivity::class.java).setup();try{val activity=controller.get();shadowOf(Looper.getMainLooper()).idle();assertNull(shadowOf(activity).lastRequestedPermission);assertNull(shadowOf(activity).nextStartedActivity);assertFalse(AccessSetupPreferences(app).seen)
        val content=activity.findViewById<ViewGroup>(android.R.id.content);content.measure(View.MeasureSpec.makeMeasureSpec(360,View.MeasureSpec.EXACTLY),View.MeasureSpec.makeMeasureSpec(800,View.MeasureSpec.EXACTLY));content.layout(0,0,360,800);val bitmap=Bitmap.createBitmap(360,800,Bitmap.Config.ARGB_8888);content.draw(Canvas(bitmap));val dir=File("build/reports/voice-ui");dir.mkdirs();File(dir,"permissions-setup.png").outputStream().use{bitmap.compress(Bitmap.CompressFormat.PNG,100,it)};bitmap.recycle()
        }finally{controller.pause().stop().destroy()}}
    @Test fun oneSetupTapRequestsMicrophoneOnAndroid28(){val controller=Robolectric.buildActivity(AccessSetupActivity::class.java).setup();try{val activity=controller.get();button(activity,"Set up access").performClick();assertArrayEquals(arrayOf(Manifest.permission.RECORD_AUDIO),shadowOf(activity).lastRequestedPermission.requestedPermissions);assertFalse(button(activity,"Open app settings").isEnabled)}finally{controller.pause().stop().destroy()}}
    @Test fun notNowSkipsWithoutRequestingAccess(){val controller=Robolectric.buildActivity(AccessSetupActivity::class.java).setup();try{val activity=controller.get();button(activity,"Not now").performClick();assertTrue(AccessSetupPreferences(app).seen);assertNull(shadowOf(activity).lastRequestedPermission);assertEquals(MainActivity::class.java.name,shadowOf(activity).nextStartedActivity.component!!.className)}finally{controller.pause().stop().destroy()}}
    @Test fun deniedMicStaysWithoutOpeningOverlayOrAnotherPrompt(){val controller=Robolectric.buildActivity(AccessSetupActivity::class.java).setup();try{val activity=controller.get();button(activity,"Set up access").performClick();val request=shadowOf(activity).lastRequestedPermission;assertEquals("android.content.pm.action.REQUEST_PERMISSIONS",shadowOf(activity).nextStartedActivity.action);activity.onRequestPermissionsResult(request.requestCode,request.requestedPermissions,intArrayOf(PackageManager.PERMISSION_DENIED));shadowOf(Looper.getMainLooper()).idle();assertNull(shadowOf(activity).nextStartedActivity);assertSame(request,shadowOf(activity).lastRequestedPermission);assertFalse(AccessSetupPreferences(app).seen)}finally{controller.pause().stop().destroy()}}
    @Test fun overlaySettingsReturnRechecksGrantThenContinues(){shadowOf(app).grantPermissions(Manifest.permission.RECORD_AUDIO);val controller=Robolectric.buildActivity(AccessSetupActivity::class.java).setup();try{val activity=controller.get();button(activity,"Set up access").performClick();val intent=shadowOf(activity).nextStartedActivity;assertEquals(SystemSettings.ACTION_MANAGE_OVERLAY_PERMISSION,intent.action);assertEquals("package:com.flowtype.app",intent.dataString);ShadowSettings.setCanDrawOverlays(true);controller.pause().resume();shadowOf(Looper.getMainLooper()).idle();assertTrue(AccessSetupPreferences(app).seen);assertEquals(MainActivity::class.java.name,shadowOf(activity).nextStartedActivity.component!!.className)}finally{controller.pause().stop().destroy()}}
    @Test fun overlayDenialStaysAndDoesNotReopenSettings(){shadowOf(app).grantPermissions(Manifest.permission.RECORD_AUDIO);val controller=Robolectric.buildActivity(AccessSetupActivity::class.java).setup();try{val activity=controller.get();button(activity,"Set up access").performClick();assertEquals(SystemSettings.ACTION_MANAGE_OVERLAY_PERMISSION,shadowOf(activity).nextStartedActivity.action);controller.pause().resume();shadowOf(Looper.getMainLooper()).idle();assertNull(shadowOf(activity).nextStartedActivity);assertFalse(AccessSetupPreferences(app).seen);assertTrue(button(activity,"Set up access").isEnabled)}finally{controller.pause().stop().destroy()}}
}
