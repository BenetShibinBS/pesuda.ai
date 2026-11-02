package com.flowtype.app

import android.os.SystemClock

data class ApplyAvailability(val available:Boolean,val message:String="")
data class ApplyOutcome(val success:Boolean,val message:String)

/** A target is owned by one in-memory dictation session and never persisted. */
internal interface InsertionTarget {
    fun validate():ApplyAvailability
    fun insert(text:String):ApplyOutcome
    fun release()
}

internal class InsertionSessionStore(private val now:()->Long={SystemClock.elapsedRealtime()}) {
    private var sequence=java.security.SecureRandom().nextLong().ushr(1)
    private var current=0L
    private var target:InsertionTarget?=null
    private var began=0L
    private var reason=NO_TARGET
    fun begin(value:InsertionTarget?,unavailable:String=NO_TARGET):Long {
        release();current=++sequence;began=now();target=value;reason=unavailable;return current
    }
    fun status(id:Long):ApplyAvailability {
        if(id!=current||id<=0)return ApplyAvailability(false,"This dictation session is no longer active. Use COPY.")
        if(now()-began !in 0..300000L)invalidate("The original text field expired. Select it and record again, or use COPY.")
        val active=target?:return ApplyAvailability(false,reason)
        val checked=try{active.validate()}catch(_:Exception){ApplyAvailability(false,"The original text field is unavailable. Use COPY.")}
        if(!checked.available)invalidate(checked.message)
        return checked
    }
    fun apply(id:Long,text:String):ApplyOutcome {
        if(text.isEmpty())return ApplyOutcome(false,"Enter some text before APPLY.")
        val checked=status(id);if(!checked.available)return ApplyOutcome(false,checked.message)
        // Consume before the IPC action. Even an ambiguous/failed action cannot be retried
        // and accidentally insert twice. COPY and the edited preview remain available.
        val owned=target!!;target=null;reason="APPLY was already attempted. Review the destination; use COPY if needed."
        val outcome=try{owned.insert(text)}catch(_:Exception){ApplyOutcome(false,"Could not confirm insertion. Review the destination; your text is kept here for COPY.")}
        finally{owned.release()}
        reason=outcome.message;return outcome
    }
    fun invalidate(message:String){release();reason=message}
    fun invalidate(id:Long,message:String){if(id==current)invalidate(message)}
    fun end(id:Long){if(id==current){invalidate("This preview is closed. Use COPY or start a new recording.");current=0}}
    fun hasTarget()=target!=null
    fun statusForCurrent()=status(current)
    private fun release(){val old=target;target=null;old?.release()}
    companion object {const val NO_TARGET="No editable text field detected. Please select a text box and try again."}
}

/** Accessed on the Android main thread by the recorder and optional service only. */
internal object FloatingInsertion {
    val sessions=InsertionSessionStore()
    fun begin():Long {
        val service=FloatingApplyService.connected()
        return sessions.begin(service?.captureTarget(),if(service==null)InsertionSessionStore.NO_TARGET+" Enable optional floating APPLY in More settings, or use COPY."else InsertionSessionStore.NO_TARGET)
    }
    fun status(id:Long)=sessions.status(id)
    fun apply(id:Long,text:String)=sessions.apply(id,text)
    fun end(id:Long)=sessions.end(id)
    fun invalidate(message:String)=sessions.invalidate(message)
    fun invalidate(id:Long,message:String)=sessions.invalidate(id,message)
    fun statusForCurrent()=sessions.statusForCurrent()
}

/** UTF-16 selection offsets are supplied by Android; replace only that range. */
internal data class InsertionText(val before:String,val start:Int,val end:Int) {
    fun valid():Boolean {
        fun boundary(offset:Int)=offset in 0..before.length&&!(offset>0&&offset<before.length&&before[offset].isLowSurrogate()&&before[offset-1].isHighSurrogate())
        return before.length<=100000&&start<=end&&boundary(start)&&boundary(end)
    }
    fun including(value:String):String {require(valid());return before.substring(0,start)+value+before.substring(end)}
}
