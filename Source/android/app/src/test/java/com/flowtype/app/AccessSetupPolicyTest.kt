package com.flowtype.app

import org.junit.Assert.*
import org.junit.Test

class AccessSetupPolicyTest {
    @Test fun freshInstallStartsWithRuntimeRequest(){assertEquals(AccessStep.REQUEST_RUNTIME,AccessSetupPolicy.next(AccessSnapshot(35,false,false,false),false,false))}
    @Test fun olderAndroidDoesNotNeedNotificationPermission(){val access=AccessSnapshot(28,true,false,true);assertTrue(access.allGranted);assertEquals(AccessStep.FINISH,AccessSetupPolicy.next(access,false,false))}
    @Test fun modernAndroidRequestsNotificationsBeforeOverlay(){assertEquals(AccessStep.REQUEST_RUNTIME,AccessSetupPolicy.next(AccessSnapshot(35,true,false,false),false,false))}
    @Test fun denialNeverAutomaticallyReopensRuntimePrompt(){assertEquals(AccessStep.STAY,AccessSetupPolicy.next(AccessSnapshot(35,false,true,false),true,true))}
    @Test fun permanentlyDeniedMicUsesSettingsOnlyAfterTap(){val access=AccessSnapshot(35,false,false,false,true);assertEquals(AccessStep.APP_SETTINGS,AccessSetupPolicy.next(access,false,false));assertEquals(AccessStep.STAY,AccessSetupPolicy.next(access,true,true))}
    @Test fun declinedNotificationsStillAllowRequiredOverlayStep(){assertEquals(AccessStep.OVERLAY_SETTINGS,AccessSetupPolicy.next(AccessSnapshot(35,true,false,false),true,true))}
    @Test fun optionalBlockedNotificationDoesNotTrapSetup(){val access=AccessSnapshot(35,true,false,true,false,true);assertFalse(access.allGranted);assertEquals(AccessStep.FINISH,AccessSetupPolicy.next(access,false,false))}
    @Test fun allGrantsCompleteWithoutAnotherRequest(){assertEquals(AccessStep.FINISH,AccessSetupPolicy.next(AccessSnapshot(35,true,true,true),false,false))}
}
