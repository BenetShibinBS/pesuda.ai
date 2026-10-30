package com.flowtype.app

import org.junit.Assert.*
import org.junit.Test

class IconIdleStateTest {
    @Test fun hidesOnlyAfterThirtySecondsWithoutAction(){val idle=IconIdleState();assertNull(idle.remaining(0));idle.shown(1000);assertEquals(1L,idle.remaining(30999));assertEquals(0L,idle.remaining(31000))}
    @Test fun eachInteractionStartsANewThirtySecondWindow(){val idle=IconIdleState();idle.shown(0);idle.interaction(29000);assertEquals(30000L,idle.remaining(29000));assertEquals(1L,idle.remaining(58999));assertEquals(0L,idle.remaining(59000))}
    @Test fun draggingNeverHidesTheIconUnderTheFinger(){val idle=IconIdleState();idle.shown(0);idle.touchStarted(29000);assertNull(idle.remaining(120000));idle.interaction(120000);assertNull(idle.remaining(150000));idle.touchEnded(150000);assertEquals(30000L,idle.remaining(150000))}
    @Test fun enteringRecordingOrStoppingRemovesTheIconDeadline(){val idle=IconIdleState();idle.shown(0);idle.hidden();assertNull(idle.remaining(60000));idle.interaction(70000);idle.touchEnded(70000);assertNull(idle.remaining(100000))}
    @Test fun hiddenIconCanBeRevealedWithoutDisablingShake(){val idle=IconIdleState();val shortcut=ShortcutGate();shortcut.enable();idle.shown(0);assertEquals(0L,idle.remaining(30000));idle.hidden();assertTrue(shortcut.mayShow(true,false));idle.shown(45000);assertEquals(30000L,idle.remaining(45000))}
}
