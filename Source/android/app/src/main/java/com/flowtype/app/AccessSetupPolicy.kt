package com.flowtype.app

data class AccessSnapshot(val sdk:Int,val microphone:Boolean,val notifications:Boolean,val overlay:Boolean,val microphoneBlocked:Boolean=false,val notificationsBlocked:Boolean=false) {
    val notificationRequired get()=sdk>=33
    val allGranted get()=microphone&&overlay&&(!notificationRequired||notifications)
}
enum class AccessStep { REQUEST_RUNTIME, APP_SETTINGS, OVERLAY_SETTINGS, STAY, FINISH }
object AccessSetupPolicy {
    /** Each deliberate setup pass asks once; a denial never becomes a prompt loop. */
    fun next(access:AccessSnapshot,runtimeAttempted:Boolean,automatic:Boolean):AccessStep {
        if(!access.microphone){
            if(automatic)return AccessStep.STAY
            return if(access.microphoneBlocked)AccessStep.APP_SETTINGS else AccessStep.REQUEST_RUNTIME
        }
        if(access.notificationRequired&&!access.notifications&&!access.notificationsBlocked&&!runtimeAttempted)return AccessStep.REQUEST_RUNTIME
        if(!access.overlay)return AccessStep.OVERLAY_SETTINGS
        return AccessStep.FINISH
    }
}
