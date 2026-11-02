package com.flowtype.app

import android.os.Bundle
import android.text.InputType
import android.view.accessibility.AccessibilityNodeInfo
import android.view.accessibility.AccessibilityWindowInfo
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[28])
@Suppress("DEPRECATION")
class FloatingInsertionTest {
    private fun node(text:String="Hello world",start:Int=6,end:Int=6):AccessibilityNodeInfo {
        val window=AccessibilityWindowInfo.obtain();shadowOf(window).setId(12);shadowOf(window).setType(AccessibilityWindowInfo.TYPE_APPLICATION)
        return AccessibilityNodeInfo.obtain().apply{
            packageName="example.editor";className="android.widget.EditText";viewIdResourceName="example.editor:id/message"
            isEditable=true;isEnabled=true;isVisibleToUser=true;isFocused=true;inputType=InputType.TYPE_CLASS_TEXT
            this.text=text;setTextSelection(start,end);addAction(AccessibilityNodeInfo.AccessibilityAction.ACTION_SET_TEXT);addAction(AccessibilityNodeInfo.AccessibilityAction.ACTION_SET_SELECTION)
            shadowOf(this).setAccessibilityWindowInfo(window);shadowOf(this).setRefreshReturnValue(true)
        }
    }
    private class Environment(var focused:AccessibilityNodeInfo?,var enabled:Boolean=true):InsertionEnvironment {
        override fun available()=enabled
        override fun originalFocus(windowId:Int,owner:String)=focused?.let{AccessibilityNodeInfo.obtain(it)}
    }
    private fun installWriter(field:AccessibilityNodeInfo,accepted:Boolean=true,updates:Boolean=true){
        shadowOf(field).setOnPerformActionListener{action,args->
            if(action==AccessibilityNodeInfo.ACTION_SET_TEXT&&accepted&&updates)field.text=args.getCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE)
            if(action==AccessibilityNodeInfo.ACTION_SET_SELECTION)field.setTextSelection(args.getInt(AccessibilityNodeInfo.ACTION_ARGUMENT_SELECTION_START_INT),args.getInt(AccessibilityNodeInfo.ACTION_ARGUMENT_SELECTION_END_INT))
            accepted
        }
    }
    @Test fun validTargetDoesNotInsertUntilExplicitApply(){
        val field=node();installWriter(field);val store=InsertionSessionStore{10};val id=store.begin(AccessibilityInsertionTarget(Environment(field),field))
        assertTrue(store.status(id).available);assertTrue(shadowOf(field).performedActions.isEmpty())
        assertTrue(store.apply(id,"bright ").success);assertEquals("Hello bright world",field.text.toString())
        assertEquals(13,field.textSelectionStart);assertFalse(store.status(id).available)
    }
    @Test fun readOnlyDisabledHiddenAndUnfocusedFieldsAreBlocked(){
        for(change in listOf<(AccessibilityNodeInfo)->Unit>({it.isEditable=false},{it.isEnabled=false},{it.isVisibleToUser=false},{it.isFocused=false})){
            val field=node();change(field);val target=AccessibilityInsertionTarget(Environment(field),field)
            assertFalse(target.validate().available);assertTrue(shadowOf(field).performedActions.isEmpty());target.release()
        }
    }
    @Test fun passwordAndUnknownInputMetadataAreBlocked(){
        for(type in listOf(InputType.TYPE_NULL,InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD,InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD,InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_WEB_PASSWORD,InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_VARIATION_PASSWORD)){
            val field=node();field.inputType=type;assertTrue(AccessibilityInsertionTarget.protectedField(field));assertFalse(AccessibilityInsertionTarget(Environment(field),field).validate().available)
        }
        val field=node();field.isPassword=true;assertTrue(AccessibilityInsertionTarget.protectedField(field))
    }
    @Test fun staleRemoteNodeIsBlocked(){val field=node();val target=AccessibilityInsertionTarget(Environment(field),field);shadowOf(field).setRefreshReturnValue(false);assertFalse(target.validate().available);assertFalse(target.insert("wrong").success);assertTrue(shadowOf(field).performedActions.isEmpty())}
    @Test fun changedApplicationOrMissingOriginalWindowIsBlocked(){val field=node();val env=Environment(field);val target=AccessibilityInsertionTarget(env,field);env.focused=null;assertFalse(target.validate().available);assertFalse(target.insert("wrong").success)}
    @Test fun samePackageDifferentFieldIsNeverReidentifiedByItsLabelOrViewId(){val field=node();val env=Environment(field);val target=AccessibilityInsertionTarget(env,field);env.focused=node();assertFalse(target.validate().available);assertTrue(shadowOf(field).performedActions.isEmpty())}
    @Test fun changedTextOrCursorPreventsOverwrite(){
        val field=node();val target=AccessibilityInsertionTarget(Environment(field),field);field.text="Someone else changed this";assertFalse(target.validate().available)
        val second=node();val secondTarget=AccessibilityInsertionTarget(Environment(second),second);second.setTextSelection(0,0);assertFalse(secondTarget.validate().available)
    }
    @Test fun unavailableServiceOrLockedScreenUsesCopyFallback(){val field=node();val env=Environment(field);val target=AccessibilityInsertionTarget(env,field);env.enabled=false;assertFalse(target.validate().available);assertTrue(shadowOf(field).performedActions.isEmpty())}
    @Test fun unsupportedSetTextNeverAttemptsPasteOrGlobalActions(){val field=node();field.removeAction(AccessibilityNodeInfo.AccessibilityAction.ACTION_SET_TEXT);field.addAction(AccessibilityNodeInfo.AccessibilityAction.ACTION_PASTE);val target=AccessibilityInsertionTarget(Environment(field),field);assertFalse(target.validate().available);assertFalse(target.insert("text").success);assertTrue(shadowOf(field).performedActions.isEmpty())}
    @Test fun exactEditedUnicodeAndNewlinesReplaceOnlyOriginalSelection(){
        val field=node("Before [old] after",7,12);installWriter(field);val target=AccessibilityInsertionTarget(Environment(field),field)
        val edited="Edited ✨\nதமிழ் 42";assertTrue(target.insert(edited).success);assertEquals("Before "+edited+" after",field.text.toString())
        val args=shadowOf(field).performedActionsWithArgs.first{it.first==AccessibilityNodeInfo.ACTION_SET_TEXT}.second
        assertEquals("Before "+edited+" after",args.getCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE).toString())
        assertFalse(shadowOf(field).performedActions.contains(AccessibilityNodeInfo.ACTION_PASTE))
    }
    @Test fun failedAndUnconfirmedActionsCannotBeRetried(){
        for(accepted in listOf(false,true)){
            val field=node();installWriter(field,accepted,updates=false);val store=InsertionSessionStore{0};val id=store.begin(AccessibilityInsertionTarget(Environment(field),field))
            assertFalse(store.apply(id,"edited").success);assertFalse(store.apply(id,"edited").success)
            assertEquals(1,shadowOf(field).performedActions.count{it==AccessibilityNodeInfo.ACTION_SET_TEXT});assertEquals("Hello world",field.text.toString())
        }
    }
    @Test fun doubleApplyCannotDuplicateSuccessfulInsertion(){val field=node();installWriter(field);val store=InsertionSessionStore{0};val id=store.begin(AccessibilityInsertionTarget(Environment(field),field));assertTrue(store.apply(id,"once ").success);assertFalse(store.apply(id,"once ").success);assertEquals("Hello once world",field.text.toString());assertEquals(1,shadowOf(field).performedActions.count{it==AccessibilityNodeInfo.ACTION_SET_TEXT})}
    @Test fun expirationCancelAndPreviewCloseReleaseTheirTarget(){
        var clock=0L;val store=InsertionSessionStore{clock};val field=node();val target=AccessibilityInsertionTarget(Environment(field),field);val id=store.begin(target)
        clock=300001;assertFalse(store.status(id).available);assertFalse(target.validate().available)
        val next=node();val nextTarget=AccessibilityInsertionTarget(Environment(next),next);val nextId=store.begin(nextTarget);store.end(nextId);assertFalse(nextTarget.validate().available);assertFalse(store.status(nextId).available)
    }
    @Test fun oldSessionCannotInsertOrCloseNewerTarget(){
        val first=node();val second=node();installWriter(first);installWriter(second);val store=InsertionSessionStore{0}
        val old=store.begin(AccessibilityInsertionTarget(Environment(first),first));val fresh=store.begin(AccessibilityInsertionTarget(Environment(second),second))
        store.end(old);store.invalidate(old,"Late old rotation");assertFalse(store.apply(old,"old").success);assertTrue(store.status(fresh).available);assertTrue(store.apply(fresh,"new ").success)
        assertTrue(shadowOf(first).performedActions.isEmpty());assertEquals("Hello new world",second.text.toString())
    }
    @Test fun unavailableTargetHasHelpfulCopyOnlyStatus(){val store=InsertionSessionStore{0};val id=store.begin(null);assertFalse(store.status(id).available);assertEquals(InsertionSessionStore.NO_TARGET,store.status(id).message)}
    @Test fun unknownOrSplitSurrogateSelectionIsRejected(){assertFalse(InsertionText("hello",-1,-1).valid());assertFalse(InsertionText("hello",3,2).valid());assertFalse(InsertionText("a😀b",2,2).valid());assertEquals("a😀Xb",InsertionText("a😀b",3,3).including("X"))}
}
