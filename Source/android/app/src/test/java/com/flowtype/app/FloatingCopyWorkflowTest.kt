package com.flowtype.app

import android.app.AlertDialog
import android.content.ClipboardManager
import android.content.Context
import android.os.Looper
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.TextView
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowAlertDialog

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[28], qualifiers="w360dp-h800dp-mdpi")
class FloatingCopyWorkflowTest {
    private fun labels(view:View):List<TextView> = (if(view is TextView)listOf(view)else emptyList()) +
        (if(view is ViewGroup)(0 until view.childCount).flatMap{labels(view.getChildAt(it))}else emptyList())
    private fun field(activity:CaptureActivity,name:String)=CaptureActivity::class.java.getDeclaredField(name).apply{isAccessible=true}
    private fun result(busy:Boolean=false,check:(CaptureActivity,VoiceResultCard)->Unit){
        val controller=Robolectric.buildActivity(CaptureActivity::class.java).create()
        val activity=controller.get()
        try {
            val gate=field(activity,"gate").get(activity)as CaptureGate
            gate.start();val token=gate.process()!!;if(!busy)gate.complete(token)
            field(activity,"result").set(activity,"Initial English")
            CaptureActivity::class.java.getDeclaredMethod("showCard",String::class.java,Boolean::class.javaPrimitiveType).apply{isAccessible=true}.invoke(activity,"Initial English",busy)
            check(activity,field(activity,"card").get(activity)as VoiceResultCard)
        } finally {controller.destroy()}
    }
    @Test fun resultShowsEditCopyToneAndCloseWithoutApplyOrAutomaticClipboardWrite()=result{activity,card->
        val clipboard=activity.getSystemService(Context.CLIPBOARD_SERVICE)as ClipboardManager
        assertFalse(clipboard.hasPrimaryClip())
        assertEquals("Initial English",card.text.text.toString())
        val labels=labels(card)
        assertTrue(labels.any{it.text.toString()=="Edit"});assertTrue(labels.any{it.text.toString()=="Copy"})
        assertFalse(labels.any{it.text.toString().equals("apply",true)})
        assertTrue(labels.any{it.contentDescription=="Choose writing tone"})
        assertTrue(labels.any{it.contentDescription=="Close PESUDA.AI result"})
        assertNull(shadowOf(activity).nextStartedActivity)
    }
    @Test fun editSaveThenCopyPreservesExactTextAndClosesPreview()=result{activity,card->
        labels(card).first{it.text.toString()=="Edit"}.performClick()
        val dialog=ShadowAlertDialog.getLatestAlertDialog()
        val editor=labels(dialog.window!!.decorView).filterIsInstance<EditText>().single()
        val text="  Edited English\nதமிழ் 😀  "
        editor.setText(text)
        assertEquals("Save",dialog.getButton(AlertDialog.BUTTON_POSITIVE).text.toString())
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).performClick()
        shadowOf(Looper.getMainLooper()).idle()
        assertEquals(text,card.text.text.toString())
        labels(card).first{it.text.toString()=="Copy"}.performClick()
        val clip=(activity.getSystemService(Context.CLIPBOARD_SERVICE)as ClipboardManager).primaryClip!!
        assertEquals(text,clip.getItemAt(0).text.toString())
        assertTrue(clip.description.extras!!.getBoolean("android.content.extra.IS_SENSITIVE"))
        assertTrue(activity.isFinishing)
        assertNull(shadowOf(activity).nextStartedActivity)
    }
    @Test fun cancelEditKeepsOriginalResult()=result{_,card->
        labels(card).first{it.text.toString()=="Edit"}.performClick()
        val dialog=ShadowAlertDialog.getLatestAlertDialog()
        labels(dialog.window!!.decorView).filterIsInstance<EditText>().single().setText("Discard this")
        dialog.getButton(AlertDialog.BUTTON_NEGATIVE).performClick()
        shadowOf(Looper.getMainLooper()).idle()
        assertEquals("Initial English",card.text.text.toString())
    }
    @Test fun provisionalPreviewCannotBeCopiedOrEdited()=result(busy=true){activity,card->
        assertFalse(labels(card).first{it.text.toString()=="Copy"}.isEnabled)
        assertFalse(labels(card).first{it.text.toString()=="Edit"}.isEnabled)
        CaptureActivity::class.java.getDeclaredMethod("copyResult").apply{isAccessible=true}.invoke(activity)
        assertFalse((activity.getSystemService(Context.CLIPBOARD_SERVICE)as ClipboardManager).hasPrimaryClip())
        assertFalse(activity.isFinishing)
    }
    @Test fun closingResultDoesNotCopy()=result{activity,card->
        labels(card).first{it.contentDescription=="Close PESUDA.AI result"}.performClick()
        assertTrue(activity.isFinishing)
        assertFalse((activity.getSystemService(Context.CLIPBOARD_SERVICE)as ClipboardManager).hasPrimaryClip())
    }
    @Test fun recordingCancelClosesWithoutLaunchingAnotherApp(){
        val controller=Robolectric.buildActivity(CaptureActivity::class.java).create()
        try {
            val activity=controller.get()
            val pill=field(activity,"pill").get(activity)as RecordingPill
            pill.getChildAt(0).performClick()
            assertTrue(activity.isFinishing)
            assertEquals(CaptureState.CLOSED,(field(activity,"gate").get(activity)as CaptureGate).state)
            assertNull(shadowOf(activity).nextStartedActivity)
        }finally{controller.destroy()}
    }
}
