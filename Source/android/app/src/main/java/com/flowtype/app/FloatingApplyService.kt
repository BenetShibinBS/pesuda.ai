package com.flowtype.app

import android.accessibilityservice.AccessibilityService
import android.app.KeyguardManager
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.os.Build
import android.os.Bundle
import android.os.PowerManager
import android.text.InputType
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import android.view.accessibility.AccessibilityWindowInfo
import java.lang.ref.WeakReference

/** Optional, system-bound access. Never enabled programmatically or used to submit. */
class FloatingApplyService:AccessibilityService() {
    private var lastTarget:WeakReference<AccessibilityInsertionTarget>?=null
    override fun onServiceConnected(){super.onServiceConnected();FloatingInsertion.invalidate("Field access restarted. Select a text box and record again, or use COPY.");active=WeakReference(this)}
    internal fun captureTarget():InsertionTarget? {
        if(!unlocked())return null
        val root=try{rootInActiveWindow}catch(_:Exception){null}?:return null
        var focused:AccessibilityNodeInfo?=null
        var pending:AccessibilityInsertionTarget?=null
        try{
            if(root.packageName?.toString()==packageName)return null
            focused=root.findFocus(AccessibilityNodeInfo.FOCUS_INPUT)?:return null
            if(AccessibilityInsertionTarget.protectedField(focused))return null
            val target=AccessibilityInsertionTarget(AndroidInsertionEnvironment(this),focused);pending=target;focused=null
            if(target.validate().available){lastTarget=WeakReference(target);pending=null;return target}
            return null
        }catch(_:Exception){return null}finally{pending?.release();focused?.releaseNode();root.releaseNode()}
    }
    internal fun unlocked()=(getSystemService(Context.POWER_SERVICE)as PowerManager).isInteractive&&!(getSystemService(Context.KEYGUARD_SERVICE)as KeyguardManager).isKeyguardLocked
    override fun onAccessibilityEvent(event:AccessibilityEvent?){
        if(event==null||!FloatingInsertion.sessions.hasTarget())return
        val owner=event.packageName?.toString()
        if(owner==packageName)return // Recorder/preview editing never changes the bound target.
        val window=try{windows.firstOrNull{it.id==event.windowId}}catch(_:Exception){null}
        if(window?.type==AccessibilityWindowInfo.TYPE_INPUT_METHOD)return
        if(event.eventType==AccessibilityEvent.TYPE_VIEW_FOCUSED){
            val source=event.source
            try{if(lastTarget?.get()?.matches(source)!=true){FloatingInsertion.invalidate("A different field was selected. Record again in the intended field, or use COPY.");return}}
            finally{source?.releaseNode()}
        }
        when(event.eventType){
            AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED->FloatingInsertion.invalidate("The target application or window changed. Select the field and record again, or use COPY.")
            AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED->{
                // Conservatively reject structural replacement/navigation, including reused
                // view IDs. We never search another field by label or screen coordinates.
                if(event.contentChangeTypes and (AccessibilityEvent.CONTENT_CHANGE_TYPE_SUBTREE or AccessibilityEvent.CONTENT_CHANGE_TYPE_PANE_APPEARED or AccessibilityEvent.CONTENT_CHANGE_TYPE_PANE_DISAPPEARED)!=0)
                    FloatingInsertion.invalidate("The original window content changed. Use COPY or record again in the selected field.")
                else FloatingInsertion.statusForCurrent()
            }
            AccessibilityEvent.TYPE_VIEW_FOCUSED,AccessibilityEvent.TYPE_VIEW_TEXT_CHANGED,AccessibilityEvent.TYPE_VIEW_TEXT_SELECTION_CHANGED,AccessibilityEvent.TYPE_WINDOWS_CHANGED->FloatingInsertion.statusForCurrent()
        }
    }
    override fun onConfigurationChanged(newConfig:Configuration){super.onConfigurationChanged(newConfig);FloatingInsertion.invalidate("The screen configuration changed. Select the field and record again, or use COPY.")}
    override fun onInterrupt(){FloatingInsertion.invalidate("Field access was interrupted. Your preview is available for COPY.")}
    override fun onUnbind(intent:Intent?):Boolean{disconnect();return super.onUnbind(intent)}
    override fun onDestroy(){disconnect();super.onDestroy()}
    private fun disconnect(){lastTarget=null;if(active?.get()===this){active=null;FloatingInsertion.invalidate("Optional field access is off. Use COPY, or enable floating APPLY in settings.")}}
    companion object {private var active:WeakReference<FloatingApplyService>?=null;internal fun connected()=active?.get()}
}

@Suppress("DEPRECATION") internal fun AccessibilityNodeInfo.releaseNode(){if(Build.VERSION.SDK_INT<33)recycle()}

internal interface InsertionEnvironment {
    fun available():Boolean
    /** Owned fresh reference for the original window, or null on any ambiguity. */
    fun originalFocus(windowId:Int,owner:String):AccessibilityNodeInfo?
}
internal class AndroidInsertionEnvironment(private val service:FloatingApplyService):InsertionEnvironment {
    override fun available()=FloatingApplyService.connected()===service&&service.unlocked()
    override fun originalFocus(windowId:Int,owner:String):AccessibilityNodeInfo? {
        val windows=service.windows
        val window=windows.singleOrNull{it.id==windowId&&it.type==AccessibilityWindowInfo.TYPE_APPLICATION}?:return null
        for(other in windows.filter{it.type==AccessibilityWindowInfo.TYPE_APPLICATION&&it.isActive&&it.id!=windowId}){
            val otherRoot=other.root?:return null
            try{if(otherRoot.packageName?.toString()!=service.packageName)return null}finally{otherRoot.releaseNode()}
        }
        val root=window.root?:return null
        return try{if(root.packageName?.toString()==owner)root.findFocus(AccessibilityNodeInfo.FOCUS_INPUT)else null}finally{root.releaseNode()}
    }
}

/** Identity remains the original remote node, refreshed and compared with fresh input focus. */
internal class AccessibilityInsertionTarget(private val environment:InsertionEnvironment,private var node:AccessibilityNodeInfo?):InsertionTarget {
    internal fun matches(other:AccessibilityNodeInfo?)=other!=null&&other==node
    private val windowId=node!!.windowId
    private val owner=node!!.packageName?.toString()
    private val className=node!!.className?.toString()
    private val viewId=node!!.viewIdResourceName
    private var original=node!!.text?.toString()
    private val selection=InsertionText(original?:"",node!!.textSelectionStart,node!!.textSelectionEnd)
    override fun validate():ApplyAvailability {
        fun unavailable(message:String)=ApplyAvailability(false,message+" Use COPY.")
        val field=node?:return unavailable("The original field was released.")
        if(!environment.available())return unavailable("Field access is unavailable or the screen is locked.")
        if(owner.isNullOrEmpty()||windowId<0||!field.refresh())return unavailable("The original text field is stale.")
        if(field.windowId!=windowId||field.packageName?.toString()!=owner||field.className?.toString()!=className||field.viewIdResourceName!=viewId)return unavailable("The original field was replaced.")
        if(!field.isEditable||!field.isEnabled||!field.isVisibleToUser||!field.isFocused)return unavailable("The original field is no longer focused, editable and available.")
        if(protectedField(field))return unavailable("APPLY is blocked for password or protected fields.")
        if(field.actionList.none{it.id==AccessibilityNodeInfo.ACTION_SET_TEXT})return unavailable("This app does not support verified text insertion.")
        if(original==null||!selection.valid()||field.text?.toString()!=original||field.textSelectionStart!=selection.start||field.textSelectionEnd!=selection.end)return unavailable("The original text or cursor changed, or its selection is unavailable.")
        val focused=environment.originalFocus(windowId,owner)?:return unavailable("The original application window or focused field is unavailable.")
        try{if(focused!=field)return unavailable("A different text field is selected.")}finally{focused.releaseNode()}
        return ApplyAvailability(true)
    }
    override fun insert(text:String):ApplyOutcome {
        val checked=validate();if(!checked.available)return ApplyOutcome(false,checked.message)
        val field=node!!;val updated=selection.including(text)
        if(updated.length>100000)return ApplyOutcome(false,"The resulting field would be too long. Your preview is kept for COPY.")
        val arguments=Bundle().apply{putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE,updated)}
        val accepted=field.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT,arguments)
        // An unconfirmed action is never retried via paste; that could duplicate text.
        if(!accepted||!field.refresh()||field.text?.toString()!=updated)return ApplyOutcome(false,"Could not confirm APPLY. Review the destination; your edited text is kept for COPY.")
        if(field.actionList.any{it.id==AccessibilityNodeInfo.ACTION_SET_SELECTION})try{field.performAction(AccessibilityNodeInfo.ACTION_SET_SELECTION,Bundle().apply{putInt(AccessibilityNodeInfo.ACTION_ARGUMENT_SELECTION_START_INT,selection.start+text.length);putInt(AccessibilityNodeInfo.ACTION_ARGUMENT_SELECTION_END_INT,selection.start+text.length)})}catch(_:Exception){}
        return ApplyOutcome(true,"Applied")
    }
    override fun release(){node?.releaseNode();node=null;original=null}
    companion object {
        internal fun protectedField(node:AccessibilityNodeInfo):Boolean {
            val type=node.inputType;val variation=type and InputType.TYPE_MASK_VARIATION;val kind=type and InputType.TYPE_MASK_CLASS
            return kind==InputType.TYPE_NULL||node.isPassword||(Build.VERSION.SDK_INT>=34&&node.isAccessibilityDataSensitive)||
                (kind==InputType.TYPE_CLASS_TEXT&&variation in setOf(InputType.TYPE_TEXT_VARIATION_PASSWORD,InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD,InputType.TYPE_TEXT_VARIATION_WEB_PASSWORD))||
                (kind==InputType.TYPE_CLASS_NUMBER&&variation==InputType.TYPE_NUMBER_VARIATION_PASSWORD)
        }
    }
}
