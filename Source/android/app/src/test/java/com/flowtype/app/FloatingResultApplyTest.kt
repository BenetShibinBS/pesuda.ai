package com.flowtype.app

import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.TextView
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[28],qualifiers="w360dp-h800dp-mdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class FloatingResultApplyTest {
    private val app get()=RuntimeEnvironment.getApplication()
    private fun labels(root:View):List<TextView> = (if(root is TextView)listOf(root)else emptyList())+(if(root is ViewGroup)(0 until root.childCount).flatMap{labels(root.getChildAt(it))}else emptyList())
    private fun action(root:View,text:String)=labels(root).first{it.text.toString()==text}
    private fun layout(view:View){view.measure(View.MeasureSpec.makeMeasureSpec(264,View.MeasureSpec.EXACTLY),View.MeasureSpec.makeMeasureSpec(700,View.MeasureSpec.AT_MOST));view.layout(0,0,view.measuredWidth,view.measuredHeight)}
    private class Target(var available:Boolean=true,var succeeds:Boolean=true):InsertionTarget {
        var value="";var calls=0;var released=false
        override fun validate()=ApplyAvailability(available,"Field unavailable. Use COPY.")
        override fun insert(text:String):ApplyOutcome{calls++;value=text;return ApplyOutcome(succeeds,if(succeeds)"Applied"else"Insertion failed. Your text is kept for COPY.")}
        override fun release(){released=true}
    }
    private fun result(target:Target?,check:(CaptureActivity,VoiceResultCard,Long)->Unit){
        val id=FloatingInsertion.sessions.begin(target)
        val controller=Robolectric.buildActivity(CaptureActivity::class.java,Intent(app,CaptureActivity::class.java).putExtra(CaptureActivity.INSERTION_SESSION,id)).create()
        val activity=controller.get()
        try{
            val gate=CaptureActivity::class.java.getDeclaredField("gate").apply{isAccessible=true}.get(activity)as CaptureGate
            gate.start();gate.complete(gate.process()!!)
            CaptureActivity::class.java.getDeclaredMethod("showCard",String::class.java,Boolean::class.javaPrimitiveType).apply{isAccessible=true}.invoke(activity,"Initial English",false)
            val card=CaptureActivity::class.java.getDeclaredField("card").apply{isAccessible=true}.get(activity)as VoiceResultCard
            check(activity,card,id)
        }finally{controller.destroy();FloatingInsertion.end(id)}
    }
    @Test fun safeTargetShowsApplyAndCopyWithEditablePreview(){result(Target()){_,card,_->assertTrue(card.text is EditText);assertEquals(View.VISIBLE,action(card,"APPLY").visibility);assertTrue(action(card,"APPLY").isEnabled);assertTrue(action(card,"COPY").isEnabled);layout(card);assertTrue(action(card,"APPLY").height>=48);assertTrue(action(card,"COPY").height>=48)}}
    @Test fun missingTargetShowsCopyOnlyAndHelpfulMessage(){result(null){_,card,_->assertEquals(View.GONE,action(card,"APPLY").visibility);assertTrue(action(card,"COPY").isEnabled);assertTrue(labels(card).any{it.text.toString()==InsertionSessionStore.NO_TARGET})}}
    @Test fun editingAndPreviewOpeningNeverApply(){val target=Target();result(target){_,card,_->card.text.text="Edited preview";assertEquals(0,target.calls);assertEquals("Edited preview",card.text.text.toString())}}
    @Test fun copyUsesExactEditedTextPreservesPreviewAndNeverApplies(){val target=Target();result(target){activity,card,_->val value="  Edited English\nதமிழ் 😀  ";card.text.text=value;action(card,"COPY").performClick();assertEquals(value,(activity.getSystemService(Context.CLIPBOARD_SERVICE)as ClipboardManager).primaryClip!!.getItemAt(0).text.toString());assertEquals(value,card.text.text.toString());assertFalse(activity.isFinishing);assertEquals(0,target.calls)}}
    @Test fun copyWorksWithoutFieldAccess(){result(null){activity,card,_->card.text.text="Copy fallback";action(card,"COPY").performClick();assertEquals("Copy fallback",(activity.getSystemService(Context.CLIPBOARD_SERVICE)as ClipboardManager).primaryClip!!.getItemAt(0).text.toString());assertFalse(activity.isFinishing)}}
    @Test fun applyUsesEditedTextOnlyAfterExplicitClickAndClosesOnSuccess(){val target=Target();result(target){activity,card,_->card.text.text="Exact edited English";assertEquals(0,target.calls);action(card,"APPLY").performClick();assertEquals("Exact edited English",target.value);assertEquals(1,target.calls);assertTrue(target.released);assertTrue(activity.isFinishing);action(card,"APPLY").performClick();assertEquals(1,target.calls)}}
    @Test fun failedApplyKeepsEditedPreviewAndCopyAvailable(){val target=Target(succeeds=false);result(target){activity,card,_->card.text.text="Keep every word";action(card,"APPLY").performClick();assertEquals("Keep every word",card.text.text.toString());assertFalse(activity.isFinishing);assertTrue(action(card,"COPY").isEnabled);assertEquals(View.GONE,action(card,"APPLY").visibility);action(card,"COPY").performClick();assertEquals("Keep every word",(activity.getSystemService(Context.CLIPBOARD_SERVICE)as ClipboardManager).primaryClip!!.getItemAt(0).text.toString())}}
    @Test fun targetRecheckedAtClickEvenBeforeAvailabilityRefresh(){val target=Target();result(target){activity,card,_->target.available=false;action(card,"APPLY").performClick();assertEquals(0,target.calls);assertEquals("Initial English",card.text.text.toString());assertTrue(action(card,"COPY").isEnabled);assertFalse(activity.isFinishing)}}
    @Test fun closingPreviewReleasesTarget(){val target=Target();result(target){_,card,id->labels(card).first{it.contentDescription=="Close PESUDA.AI result"}.performClick();assertTrue(target.released);assertFalse(FloatingInsertion.status(id).available)}}
    @Test fun recorderCancelInvalidatesTarget(){val target=Target();val id=FloatingInsertion.sessions.begin(target);val controller=Robolectric.buildActivity(CaptureActivity::class.java,Intent(app,CaptureActivity::class.java).putExtra(CaptureActivity.INSERTION_SESSION,id)).create();try{val pill=controller.get().findViewById<ViewGroup>(android.R.id.content).getChildAt(0)as android.widget.ScrollView;val recorder=pill.getChildAt(0)as RecordingPill;recorder.getChildAt(0).performClick();assertTrue(target.released);assertFalse(FloatingInsertion.status(id).available)}finally{controller.destroy()}}
    @Test fun busyPreviewCannotEditCopyOrApply(){val card=VoiceResultCard(app,{},{},{},{},editable=true,apply={fail("No apply while busy")});card.applyAvailability(ApplyAvailability(true));card.busy(true);assertFalse(card.text.isEnabled);assertFalse(action(card,"COPY").isEnabled);assertEquals(View.GONE,action(card,"APPLY").visibility)}
    @Test fun serviceInterruptionReleasesPendingFieldWithoutLosingPreview(){val target=Target();result(target){_,card,id->val controller=Robolectric.buildService(FloatingApplyService::class.java).create();try{controller.get().onInterrupt();card.applyAvailability(FloatingInsertion.status(id));assertTrue(target.released);assertEquals(View.GONE,action(card,"APPLY").visibility);assertEquals("Initial English",card.text.text.toString());assertTrue(action(card,"COPY").isEnabled)}finally{controller.destroy()}}}
    @Test fun editableApplyAndCopyFallbackRenderWithoutChangingSagePalette(){
        val folder=File("build/reports/voice-ui");folder.mkdirs()
        for(available in listOf(true,false)){
            val card=VoiceResultCard(app,{},{},{},{},editable=true,apply={});card.text.text="Please send Maya the code again.";card.applyAvailability(ApplyAvailability(available,if(available)"Review and edit before APPLY."else InsertionSessionStore.NO_TARGET));layout(card)
            val image=Bitmap.createBitmap(card.width,card.height,Bitmap.Config.ARGB_8888);card.draw(Canvas(image));File(folder,if(available)"floating-apply.png"else"floating-copy-only.png").outputStream().use{image.compress(Bitmap.CompressFormat.PNG,100,it)};image.recycle()
        }
    }
    @Test @Config(qualifiers="w360dp-h800dp-night-mdpi") fun editableNightPreviewKeepsSageContrastAndActions(){
        assertTrue(VoiceColors.dark);val card=VoiceResultCard(app,{},{},{},{},editable=true,apply={});card.text.text="Review before applying.";card.applyAvailability(ApplyAvailability(true));layout(card)
        assertTrue(action(card,"APPLY").height>=48);assertTrue(action(card,"COPY").height>=48)
        val image=Bitmap.createBitmap(card.width,card.height,Bitmap.Config.ARGB_8888);card.draw(Canvas(image));val file=File("build/reports/voice-ui/floating-apply-night.png");file.parentFile!!.mkdirs();file.outputStream().use{image.compress(Bitmap.CompressFormat.PNG,100,it)};image.recycle()
    }
    @Test fun largeTextNarrowPreviewKeepsBothActionsReachable(){
        val config=android.content.res.Configuration(app.resources.configuration).apply{fontScale=1.6f;screenWidthDp=280;screenHeightDp=480}
        val context=app.createConfigurationContext(config);val card=VoiceResultCard(context,{},{},{},{},editable=true,apply={});card.text.text="Edited English";card.applyAvailability(ApplyAvailability(true));card.adaptToArea(350)
        card.measure(View.MeasureSpec.makeMeasureSpec(208,View.MeasureSpec.EXACTLY),View.MeasureSpec.makeMeasureSpec(350,View.MeasureSpec.AT_MOST));card.layout(0,0,208,card.measuredHeight)
        for(label in listOf("APPLY","COPY")){val button=action(card,label);assertTrue(button.height>=48);assertTrue(button.width>=button.paint.measureText(label)+button.paddingLeft+button.paddingRight)}
    }
    @Test fun rotationBlocksApplyAndPreservesEveryEditedWord(){val target=Target();result(target){activity,card,id->card.text.text="Keep this edited result";activity.onConfigurationChanged(android.content.res.Configuration(app.resources.configuration));assertFalse(FloatingInsertion.status(id).available);action(card,"APPLY").performClick();assertEquals(0,target.calls);assertEquals("Keep this edited result",card.text.text.toString());assertTrue(action(card,"COPY").isEnabled)}}
    @Test fun externalWindowChangeInvalidatesRatherThanRedirecting(){val target=Target();result(target){_,card,id->val controller=Robolectric.buildService(FloatingApplyService::class.java).create();try{val event=android.view.accessibility.AccessibilityEvent.obtain(android.view.accessibility.AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED);event.packageName="another.application";controller.get().onAccessibilityEvent(event);event.recycle();assertFalse(FloatingInsertion.status(id).available);action(card,"APPLY").performClick();assertEquals(0,target.calls);assertEquals("Initial English",card.text.text.toString())}finally{controller.destroy()}}}
    @Test fun recreatedRecorderDoesNotResumeAnOldApplyTarget(){val target=Target();val id=FloatingInsertion.sessions.begin(target);val controller=Robolectric.buildActivity(CaptureActivity::class.java,Intent(app,CaptureActivity::class.java).putExtra(CaptureActivity.INSERTION_SESSION,id)).create(android.os.Bundle());try{assertTrue(target.released);assertFalse(FloatingInsertion.status(id).available);assertEquals(0,target.calls)}finally{controller.destroy()}}
}
