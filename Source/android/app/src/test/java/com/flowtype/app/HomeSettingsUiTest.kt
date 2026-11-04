package com.flowtype.app

import android.app.Activity
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Insets
import android.os.Bundle
import android.provider.Settings as SystemSettings
import android.view.View
import android.view.ViewGroup
import android.view.WindowInsets
import android.view.WindowManager
import android.widget.*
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
import org.robolectric.android.controller.ActivityController
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[28],qualifiers="w360dp-h800dp-mdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class HomeSettingsUiTest {
    private val app get()=RuntimeEnvironment.getApplication()
    @Before fun reset(){app.getSharedPreferences("flowtype",Context.MODE_PRIVATE).edit().clear().commit();AccessSetupPreferences(app).seen=true}
    private fun all(view:View):List<View> = listOf(view)+(if(view is ViewGroup)(0 until view.childCount).flatMap{all(view.getChildAt(it))}else emptyList())
    private fun root(activity:Activity)=activity.findViewById<ViewGroup>(android.R.id.content)
    private fun text(activity:Activity,value:String)=all(root(activity)).filterIsInstance<TextView>().first{it.text.toString()==value}
    private fun field(activity:Activity,hint:String)=all(root(activity)).filterIsInstance<EditText>().first{it.hint.toString()==hint}
    private fun scroll(activity:Activity)=root(activity).getChildAt(0)as ScrollView
    private fun layout(activity:Activity,heightDp:Int=app.resources.configuration.screenHeightDp){
        val metrics=activity.resources.displayMetrics
        val width=activity.resources.configuration.screenWidthDp*metrics.density
        val height=heightDp*metrics.density
        root(activity).measure(View.MeasureSpec.makeMeasureSpec(width.toInt(),View.MeasureSpec.EXACTLY),View.MeasureSpec.makeMeasureSpec(height.toInt(),View.MeasureSpec.EXACTLY))
        root(activity).layout(0,0,width.toInt(),height.toInt())
    }
    private fun render(activity:Activity,name:String){
        val view=root(activity);val bitmap=Bitmap.createBitmap(view.width,view.height,Bitmap.Config.ARGB_8888)
        view.draw(Canvas(bitmap));val file=File("build/reports/home-settings/$name.png");file.parentFile!!.mkdirs()
        file.outputStream().use{bitmap.compress(Bitmap.CompressFormat.PNG,100,it)};bitmap.recycle()
    }
    private fun running(check:(MainActivity,ActivityController<MainActivity>)->Unit){
        val controller=Robolectric.buildActivity(MainActivity::class.java).setup()
        try{layout(controller.get());check(controller.get(),controller)}finally{controller.pause().stop().destroy()}
    }
    private fun settings(activity:MainActivity){text(activity,"More settings").performClick();layout(activity)}
    private fun usable(activity:MainActivity){
        val width=root(activity).width
        val views=all(root(activity)).filter{it.isShown}
        for(view in views.filter{it is Button||it is ImageButton||it is Switch||it is CheckBox}){
            val label=(view as? TextView)?.text?:view.contentDescription
            assertTrue("$label touch height ${view.height}",view.height>=activity.dip(48))
            val rect=android.graphics.Rect(0,0,view.width,view.height);root(activity).offsetDescendantRectToMyCoords(view,rect)
            assertTrue("$label within horizontal bounds $rect / $width",rect.left>=0&&rect.right<=width)
            if(view is TextView&&view.layout!=null){
                assertTrue("$label vertical text bounds",view.layout.height<=view.height-view.compoundPaddingTop-view.compoundPaddingBottom)
                for(line in 0 until view.layout.lineCount){
                    assertEquals("$label must not ellipsize",0,view.layout.getEllipsisCount(line))
                    assertTrue("$label line fits",view.layout.getLineWidth(line)<=view.layout.width+1)
                }
            }
        }
    }
    private fun captureBoth(activity:MainActivity,prefix:String){
        usable(activity);render(activity,"$prefix-home")
        settings(activity);usable(activity);render(activity,"$prefix-settings")
        scroll(activity).scrollTo(0,scroll(activity).getChildAt(0).height);render(activity,"$prefix-settings-bottom")
        assertTrue(scroll(activity).scrollY>0)
    }
    @Test fun phoneScreensKeepExistingActionsAndRender(){running{activity,_->
        assertFalse(text(activity,"Start recording").isEnabled)
        assertTrue(text(activity,"Continue with Google").isShown)
        assertEquals("Setup needed",(root(activity).findViewWithTag<View>("home-status")as TextView).text.toString())
        captureBoth(activity,"phone")
        for(value in listOf("Use my own OpenAI key","Live transcription while speaking","Sign in with email","Create cloud account","Show mic now","Turn off shortcut","Enable PESUDA.AI keyboard","Choose keyboard","Preview design (microphone off)","Delete saved keys and sign-in"))assertTrue("Retain $value",text(activity,value).isShown)
        assertNull(shadowOf(activity).nextStartedActivity)
        assertTrue(activity.window.attributes.flags and WindowManager.LayoutParams.FLAG_SECURE!=0)
    }}
    @Test @Config(qualifiers="w320dp-h568dp-mdpi") fun smallPhoneAtLargeFontScrollsWithoutClippedControls(){
        RuntimeEnvironment.setFontScale(1.6f)
        running{activity,_->assertEquals(1.6f,activity.resources.configuration.fontScale,.01f);captureBoth(activity,"small-large-text")}
    }
    @Test @Config(qualifiers="w800dp-h1280dp-xhdpi") fun tabletAtHighDensityUsesBoundedColumn(){running{activity,_->
        val start=text(activity,"Start recording");val recording=root(activity).findViewWithTag<View>("home-recording")
        assertEquals((recording.width-start.width)/2f,start.left.toFloat(),1f)
        captureBoth(activity,"tablet")
        val column=scroll(activity).getChildAt(0)
        assertTrue(column.width-column.paddingLeft-column.paddingRight<=activity.dip(560))
    }}
    @Test @Config(qualifiers="w360dp-h800dp-night-mdpi") fun darkModeKeepsNativeSageControlsReadable(){running{activity,_->
        assertTrue(VoiceColors.dark);captureBoth(activity,"night")
    }}
    @Test fun navigationKeepsUnsavedInputWithoutPersistingItOrStartingOtherActivities(){running{activity,_->
        settings(activity);field(activity,"Email").setText("draft@example.test");field(activity,"Password").setText("not-a-real-password")
        text(activity,"Fewer settings").performClick();layout(activity)
        assertTrue(root(activity).findViewWithTag<View>("home-screen").isShown)
        assertFalse(root(activity).findViewWithTag<View>("settings-screen").isShown)
        settings(activity)
        assertEquals("draft@example.test",field(activity,"Email").text.toString())
        assertEquals("not-a-real-password",field(activity,"Password").text.toString())
        assertEquals("",Settings(activity).cloudEmail)
        activity.onBackPressed();assertFalse(activity.isFinishing)
        assertTrue(root(activity).findViewWithTag<View>("home-screen").isShown)
        assertNull(shadowOf(activity).nextStartedActivity)
    }}
    @Test fun settingsPageRestoresAfterActivityRecreationWithoutAutoRecording(){
        val first=Robolectric.buildActivity(MainActivity::class.java).setup();settings(first.get())
        val state=Bundle();first.saveInstanceState(state).pause().stop().destroy()
        val second=Robolectric.buildActivity(MainActivity::class.java).setup(state)
        try{layout(second.get());assertTrue(root(second.get()).findViewWithTag<View>("settings-screen").isShown);assertNull(shadowOf(second.get()).nextStartedActivity)}finally{second.pause().stop().destroy()}
    }
    @Test fun switchesRetainExistingModeAndLivePreferences(){running{activity,_->
        settings(activity)
        val live=text(activity,"Live transcription while speaking")as Switch
        live.isChecked=false;assertFalse(Settings(activity).liveMode)
        val own=text(activity,"Use my own OpenAI key")as Switch
        own.isChecked=true;layout(activity)
        assertFalse(Settings(activity).cloudMode);assertTrue(Settings(activity).directMode)
        assertFalse(live.isShown);assertTrue(field(activity,"Your own OpenAI API key").isShown)
        assertFalse(text(activity,"Sign in with email").isShown)
        usable(activity);render(activity,"personal-settings")
        own.isChecked=false;assertTrue(Settings(activity).cloudMode);assertFalse(Settings(activity).liveMode)
        assertFalse(Settings(activity).consent)
    }}
    @Test fun existingPermissionAndKeyboardSetupRoutesStayIntact(){running{activity,_->
        text(activity,"Set up app permissions").performClick()
        assertEquals(AccessSetupActivity::class.java.name,shadowOf(activity).nextStartedActivity.component!!.className)
        settings(activity);text(activity,"Enable PESUDA.AI keyboard").performClick()
        assertEquals(SystemSettings.ACTION_INPUT_METHOD_SETTINGS,shadowOf(activity).nextStartedActivity.action)
    }}
    @Test fun setupAndLoginValidationDoNotStartNetworkOrRecording(){running{activity,_->
        settings(activity);text(activity,"Save setup").performClick()
        assertEquals("Sign in to PESUDA.AI first.",(root(activity).findViewWithTag<View>("setup-message")as TextView).text.toString())
        text(activity,"Sign in with email").performClick()
        assertEquals("Enter your email and password.",(root(activity).findViewWithTag<View>("setup-message")as TextView).text.toString())
        assertFalse(Settings(activity).consent);assertNull(shadowOf(activity).nextStartedActivity)
    }}
    @Test @Config(sdk=[35]) fun systemAndKeyboardInsetsKeepSettingsScrollable(){running{activity,_->
        settings(activity)
        val insets=WindowInsets.Builder().setInsets(WindowInsets.Type.systemBars(),Insets.of(0,24,0,24)).setInsets(WindowInsets.Type.ime(),Insets.of(0,0,0,300)).build()
        scroll(activity).dispatchApplyWindowInsets(insets)
        assertEquals(24,scroll(activity).paddingTop);assertEquals(300,scroll(activity).paddingBottom)
        assertEquals(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE,activity.window.attributes.softInputMode and WindowManager.LayoutParams.SOFT_INPUT_MASK_ADJUST)
        layout(activity,480);usable(activity)
        scroll(activity).scrollTo(0,scroll(activity).getChildAt(0).height)
        assertTrue(scroll(activity).scrollY>0)
    }}
    @Test @Config(sdk=[35]) fun modernBackCallbackOnlyInterceptsSettings(){
        org.robolectric.shadows.ShadowWindowOnBackInvokedDispatcher::class.java.getDeclaredMethod("setEnablePredictiveBack",Boolean::class.javaPrimitiveType).apply{isAccessible=true}.invoke(null,true)
        // Robolectric's manifest adapter does not populate the native back opt-in flag.
        // Model enabled platform metadata in this VM; production declares it on MainActivity.
        app.applicationInfo.javaClass.getMethod("setEnableOnBackInvokedCallback",Boolean::class.javaPrimitiveType).invoke(app.applicationInfo,true)
        running{activity,_->
        val dispatcher=activity.onBackInvokedDispatcher
        val list=dispatcher.javaClass.getDeclaredField("mCallbacks").apply{isAccessible=true}
        @Suppress("UNCHECKED_CAST") fun callbacks()=(list.get(dispatcher)as List<android.util.Pair<android.window.OnBackInvokedCallback,Int>>).map{it.first}
        val original=callbacks()
        settings(activity)
        val callback=callbacks().single{it !in original}
        callback.onBackInvoked()
        assertTrue(root(activity).findViewWithTag<View>("home-screen").isShown)
        assertFalse(activity.isFinishing)
        assertEquals(original,callbacks())
    }}
    private fun contrast(a:Int,b:Int):Double{
        fun luminance(c:Int):Double{fun linear(v:Int):Double{val n=v/255.0;return if(n<=.04045)n/12.92 else Math.pow((n+.055)/1.055,2.4)};return .2126*linear(android.graphics.Color.red(c))+.7152*linear(android.graphics.Color.green(c))+.0722*linear(android.graphics.Color.blue(c))}
        val x=luminance(a);val y=luminance(b);return (maxOf(x,y)+.05)/(minOf(x,y)+.05)
    }
    @Test fun homeAndSettingsTextContrastMeetsNormalTextMinimum(){
        val ui=HomeSettingsUi(app)
        assertTrue(contrast(ui.muted,VoiceColors.secondary)>=4.5)
        assertTrue(contrast(ui.muted,ui.background)>=4.5)
        assertTrue(contrast(ui.muted,ui.cornerTone)>=4.5)
        assertTrue(contrast(ui.muted,ui.recordingSurface)>=4.5)
        assertTrue(contrast(VoiceColors.ink,ui.cornerTone)>=7)
        assertTrue(contrast(VoiceColors.ink,ui.recordingSurface)>=7)
        assertTrue(contrast(ui.danger,ui.background)>=4.5)
    }
    @Test @Config(qualifiers="w360dp-h800dp-night-mdpi") fun nightTextContrastMeetsNormalTextMinimum(){homeAndSettingsTextContrastMeetsNormalTextMinimum()}
    @Test @Config(qualifiers="ar-rEG-ldrtl-w360dp-h800dp-mdpi") fun rtlDeviceKeepsExistingEnglishLabelsAndMirrorsNavigation(){running{activity,_->
        assertEquals(View.LAYOUT_DIRECTION_RTL,root(activity).findViewWithTag<View>("home-screen").layoutDirection)
        captureBoth(activity,"rtl")
        assertTrue(text(activity,"Use my own OpenAI key").isShown)
        val arrow=text(activity,"Fewer settings").compoundDrawablesRelative[0]
        assertTrue(arrow.isAutoMirrored);assertEquals(View.LAYOUT_DIRECTION_RTL,arrow.layoutDirection)
    }}
}
