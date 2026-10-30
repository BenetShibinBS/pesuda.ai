package com.flowtype.app

/** Monotonic inactivity deadline for the icon only; never controls an active recording. */
class IconIdleState(private val timeoutMs:Long=30000){
    private var visible=false
    private var held=false
    private var deadline=0L
    fun shown(now:Long){visible=true;held=false;deadline=now+timeoutMs}
    fun interaction(now:Long){if(visible)deadline=now+timeoutMs}
    fun touchStarted(now:Long){if(visible){held=true;deadline=now+timeoutMs}}
    fun touchEnded(now:Long){if(visible){held=false;deadline=now+timeoutMs}}
    fun hidden(){visible=false;held=false;deadline=0}
    fun remaining(now:Long):Long?=if(visible&&!held)(deadline-now).coerceAtLeast(0)else null
}
object FloatingSizes {
    const val recorderWidth=200
    const val resultWidth=240
    const val errorWidth=240
}
