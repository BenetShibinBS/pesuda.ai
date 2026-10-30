package com.flowtype.app

import org.junit.Assert.*
import org.junit.Test

class ShakeGateTest {
    @Test fun normalMovementNeverTriggers(){val gate=ShakeGate();gate.sample(0.0,0.0,9.80665,0);for(time in 20L..2400L step 20)assertFalse(gate.sample(6*kotlin.math.sin(time/75.0),1.5,9.8,time))}
    @Test fun gentleOppositePeaksTriggerOnceThenCooldown(){val gate=ShakeGate();gate.sample(0.0,0.0,9.8,0);assertFalse(gate.sample(15.0,0.0,9.8,100));assertTrue(gate.sample(-15.0,0.0,9.8,280));assertFalse(gate.sample(15.0,0.0,9.8,400));assertFalse(gate.sample(-15.0,0.0,9.8,580));gate.sample(0.0,0.0,9.8,2200);assertFalse(gate.sample(15.0,0.0,9.8,2300));assertTrue(gate.sample(-15.0,0.0,9.8,2480))}
    @Test fun singleAndSameDirectionImpactsDoNotTrigger(){val gate=ShakeGate();gate.sample(0.0,0.0,9.8,0);assertFalse(gate.sample(15.0,0.0,9.8,100));assertFalse(gate.sample(15.0,0.0,9.8,280));assertFalse(gate.sample(-15.0,0.0,9.8,1400))}
    @Test fun resetInvalidAndOutOfOrderSamplesDoNotRevealMic(){val gate=ShakeGate();assertFalse(gate.sample(Double.NaN,0.0,0.0,0));gate.sample(0.0,0.0,9.8,100);assertFalse(gate.sample(15.0,0.0,9.8,200));assertFalse(gate.sample(-15.0,0.0,9.8,199));assertFalse(gate.sample(-15.0,0.0,9.8,200));gate.reset();assertFalse(gate.sample(-15.0,0.0,9.8,400))}
    @Test fun shakeWorksAlongGravityAxisInEachOrientation(){for(axis in 0..2){val gate=ShakeGate();val rest=DoubleArray(3){if(it==axis)9.80665 else 0.0};gate.sample(rest[0],rest[1],rest[2],0);val first=rest.copyOf().apply{this[axis]+=15};val second=rest.copyOf().apply{this[axis]-=15};assertFalse(gate.sample(first[0],first[1],first[2],100));assertTrue("axis $axis",gate.sample(second[0],second[1],second[2],280))}}
    @Test fun slowRotationAndOneVeryLargeImpactDoNotTrigger(){val gate=ShakeGate();for(time in 0L..2400L step 20){val angle=time/3000.0;assertFalse(gate.sample(9.80665*kotlin.math.sin(angle),0.0,9.80665*kotlin.math.cos(angle),time))};assertFalse(gate.sample(100.0,0.0,9.8,2500));assertFalse(gate.sample(0.0,0.0,9.8,2580));assertFalse(gate.sample(0.0,0.0,9.8,2700))}
    @Test fun cancellingCaptureRejectsLateNetworkCompletion(){val gate=CaptureGate();assertTrue(gate.start());val token=gate.process()!!;gate.cancel();assertFalse(gate.complete(token));assertEquals(CaptureState.CLOSED,gate.state);assertFalse(gate.start())}
    @Test fun toneRevisionCannotAcceptEarlierResult(){val gate=CaptureGate();gate.start();val first=gate.process()!!;assertTrue(gate.complete(first));val revision=gate.revise()!!;assertFalse(gate.complete(first));assertTrue(gate.complete(revision));assertEquals(CaptureState.RESULT,gate.state)}
    @Test fun processingCannotStartAnotherRecorder(){val gate=CaptureGate();gate.start();val token=gate.process()!!;assertFalse(gate.start());assertNull(gate.process());assertTrue(gate.fail(token));assertTrue(gate.start())}
    @Test fun lighterDeliberateShakeAndFastReversalAreRecognized(){
        for(interval in listOf(50L,120L,280L)){val gate=ShakeGate();gate.sample(0.0,0.0,9.8,0);assertFalse(gate.sample(10.0,0.0,9.8,100));assertTrue("reversal $interval",gate.sample(-10.0,0.0,9.8,100+interval))}
    }
    @Test fun smoothShakeIsRecognizedAtDifferentSensorCadences(){
        for(step in listOf(20L,40L,80L)){val gate=ShakeGate();gate.sample(0.0,0.0,9.8,0);var revealed=false;for(time in step..720L step step){revealed=gate.sample(12.0*kotlin.math.sin(time*2*Math.PI/240.0),0.0,9.8,time)||revealed};assertTrue("sample interval $step",revealed)}
    }
    @Test fun isolatedImpactDoesNotPoisonTheNextDeliberateShake(){
        val gate=ShakeGate();gate.sample(0.0,0.0,9.8,0);assertFalse(gate.sample(100.0,0.0,9.8,100));assertFalse(gate.sample(0.0,0.0,9.8,200));assertFalse(gate.sample(10.0,0.0,9.8,300));assertTrue(gate.sample(-10.0,0.0,9.8,480))
    }

}
