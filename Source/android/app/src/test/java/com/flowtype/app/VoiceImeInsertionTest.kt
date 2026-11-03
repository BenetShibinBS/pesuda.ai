package com.flowtype.app

import android.text.InputType
import android.inputmethodservice.InputMethodService
import android.view.View
import android.view.inputmethod.BaseInputConnection
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputConnection
import android.widget.TextView
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.Implementation
import org.robolectric.annotation.Implements
import org.robolectric.shadow.api.Shadow
import org.robolectric.shadows.ShadowService

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[28],shadows=[VoiceImeInsertionTest.InputShadow::class])
class VoiceImeInsertionTest {
    @Implements(InputMethodService::class)
    class InputShadow:ShadowService() {
        var connection:InputConnection?=null
        var shown=true
        @Implementation fun getCurrentInputConnection()=connection
        @Implementation fun isInputViewShown()=shown
    }
    private class Connection(view:View):BaseInputConnection(view,true) {
        val commits=mutableListOf<Pair<String,Int>>()
        var succeeds=true
        var submissions=0
        override fun commitText(text:CharSequence?,newCursorPosition:Int):Boolean {commits.add((text?.toString()?:"") to newCursorPosition);return succeeds}
        override fun performEditorAction(actionCode:Int):Boolean{submissions++;return true}
    }
    private fun field(name:String)=VoiceImeService::class.java.getDeclaredField(name).apply{isAccessible=true}
    private fun withIme(check:(VoiceImeService,Connection)->Unit){
        val controller=Robolectric.buildService(VoiceImeService::class.java).create()
        val service=controller.get()
        try {
            service.onCreateInputView()
            service.onStartInput(EditorInfo().apply{inputType=InputType.TYPE_CLASS_TEXT},false)
            val connection=Connection(TextView(service));Shadow.extract<InputShadow>(service).connection=connection
            check(service,connection)
        }finally{controller.destroy()}
    }
    private fun ready(service:VoiceImeService,text:String){field("selectedText").set(service,text);VoiceImeService::class.java.getDeclaredMethod("updateControls").apply{isAccessible=true}.invoke(service)}
    private fun insert(service:VoiceImeService)=field("insert").get(service)as TextView
    @Test fun insertCommitsExactTextOnlyOnExplicitClickAndCannotRepeat()=withIme{service,connection->
        val text="  English\nதமிழ் 😀  ";ready(service,text)
        assertTrue(connection.commits.isEmpty());assertTrue(insert(service).isEnabled)
        insert(service).performClick()
        assertEquals(listOf(text to 1),connection.commits);assertEquals(0,connection.submissions)
        assertEquals("",field("selectedText").get(service));assertFalse(insert(service).isEnabled)
        insert(service).performClick();assertEquals(1,connection.commits.size)
    }
    @Test fun failedCommitKeepsTextForRetry()=withIme{service,connection->
        ready(service,"Keep this");connection.succeeds=false;insert(service).performClick()
        assertEquals("Keep this",field("selectedText").get(service))
        assertEquals("Tap a text field and try again.",(field("status").get(service)as TextView).text.toString())
        connection.succeeds=true;insert(service).performClick();assertEquals("",field("selectedText").get(service))
    }
    @Test fun passwordAndPrivateFieldsBlockInsert()=withIme{service,connection->
        for(info in listOf(EditorInfo().apply{inputType=InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD},EditorInfo().apply{inputType=InputType.TYPE_CLASS_TEXT;imeOptions=EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING})){
            service.onStartInput(info,false);ready(service,"Must not insert")
            assertFalse(insert(service).isEnabled);insert(service).performClick()
        }
        assertTrue(connection.commits.isEmpty())
    }
    @Test fun hiddenKeyboardDoesNotCommit()=withIme{service,connection->
        ready(service,"Not now");Shadow.extract<InputShadow>(service).shown=false;insert(service).performClick();assertTrue(connection.commits.isEmpty())
    }
    @Test fun finishingInputClearsStaleText()=withIme{service,connection->
        ready(service,"Old field");service.onFinishInput();insert(service).performClick()
        assertTrue(connection.commits.isEmpty());assertEquals("",field("selectedText").get(service))
    }
}
