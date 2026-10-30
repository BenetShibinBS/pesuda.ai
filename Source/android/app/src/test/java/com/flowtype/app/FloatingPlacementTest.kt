package com.flowtype.app

import org.junit.Assert.*
import org.junit.Test

class FloatingPlacementTest {
    private val portrait=FloatingArea(8,24,352,752)
    @Test fun rightMicPlacesCompactRecorderImmediatelyOnItsLeft(){val p=FloatingPlacement.place(portrait,360,800,FloatingAnchor(.95f,.25f),288,64,20,8);assertEquals(26,p.x);assertEquals(168,p.y);assertEquals(288,p.width);assertEquals(64,p.height)}
    @Test fun leftMicPlacesRecorderOnItsRight(){val p=FloatingPlacement.place(portrait,360,800,FloatingAnchor(.05f,.5f),288,64,20,8);assertEquals(46,p.x);assertEquals(368,p.y)}
    @Test fun everyEdgeAndOrientationStaysInsideSafeArea(){for(area in listOf(portrait,FloatingArea(24,8,712,312)))for(x in listOf(0f,.5f,1f))for(y in listOf(0f,.5f,1f)){val width=if(area===portrait)360 else 720;val height=if(area===portrait)800 else 360;val p=FloatingPlacement.place(area,width,height,FloatingAnchor(x,y),320,284,20,8);assertTrue(p.x>=area.left&&p.y>=area.top);assertTrue(p.x+p.width<=area.right&&p.y+p.height<=area.bottom)}}
    @Test fun keyboardAndSmallDisplayClampPanelSize(){val area=FloatingArea(8,24,232,160);val p=FloatingPlacement.place(area,240,600,FloatingAnchor(.95f,.95f),320,284,20,8);assertEquals(224,p.width);assertEquals(136,p.height);assertEquals(8,p.x);assertEquals(24,p.y)}
    @Test fun malformedAnchorUsesSafeDefault(){val point=FloatingAnchor(Float.NaN,Float.POSITIVE_INFINITY).safe();assertEquals(.92f,point.x);assertEquals(.5f,point.y);assertEquals(FloatingAnchor(0f,1f),FloatingAnchor(-5f,5f).safe())}
    @Test fun shortcutCannotCreateTwoRecorders(){val gate=ShortcutGate();assertFalse(gate.beginCapture());gate.enable();assertTrue(gate.mayShow(true,false));assertTrue(gate.beginCapture());assertFalse(gate.beginCapture());assertFalse(gate.mayShow(true,false));gate.captureEnded();assertTrue(gate.mayShow(true,false))}
    @Test fun stoppingOrLockingNeverRestoresAnIconFromOldCapture(){val gate=ShortcutGate();gate.enable();gate.beginCapture();val first=gate.generation;gate.captureEnded();assertNotEquals(first,gate.generation);assertFalse(gate.mayShow(false,false));assertFalse(gate.mayShow(true,true));gate.stop();gate.captureEnded();assertFalse(gate.mayShow(true,false));assertFalse(gate.beginCapture())}
    @Test fun staleCloseCannotResetANewerRecorder(){val gate=ShortcutGate();gate.enable();gate.beginCapture();val first=gate.generation;assertTrue(gate.captureEnded(first));assertTrue(gate.beginCapture());val next=gate.generation;assertFalse(gate.captureEnded(first));assertEquals(next,gate.generation);assertFalse(gate.mayShow(true,false));assertTrue(gate.captureEnded(next));assertTrue(gate.mayShow(true,false))}
}
