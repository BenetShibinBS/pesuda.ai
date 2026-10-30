package com.flowtype.app

import kotlin.math.sqrt
import kotlin.math.exp

/** Two opposite motion peaks after removing gravity, independent of phone orientation. */
class ShakeGate(private val threshold:Double=.75,private val cooldownMs:Long=1100){
    private var gravity:DoubleArray?=null
    private var peakAt=-1L
    private var peak=doubleArrayOf(0.0,0.0,0.0)
    private var lastTrigger=-cooldownMs
    private var lastSample=-1L
    fun reset(){gravity=null;peakAt=-1L;lastSample=-1L}
    fun sample(x:Double,y:Double,z:Double,now:Long):Boolean{
        if(!x.isFinite()||!y.isFinite()||!z.isFinite()||now<0||now<=lastSample)return false
        val raw=doubleArrayOf(x,y,z)
        val previous=lastSample;lastSample=now
        val g=gravity
        if(g==null||previous<0||now-previous>1500){gravity=raw;peakAt=-1;return false}
        val alpha=exp(-(now-previous).coerceAtMost(250).toDouble()/750.0)
        val linear=DoubleArray(3){i->g[i]=alpha*g[i]+(1-alpha)*raw[i];raw[i]-g[i]}
        val magnitude=sqrt(linear.sumOf{it*it})/9.80665
        if(magnitude>6){gravity=null;peakAt=-1;return false}
        if(now-lastTrigger<cooldownMs||magnitude<threshold)return false
        if(peakAt<0||now-peakAt>1000){peakAt=now;peak=linear;return false}
        if(now-peakAt<45)return false
        val product=linear.indices.sumOf{linear[it]*peak[it]}
        val lengths=sqrt(linear.sumOf{it*it}*peak.sumOf{it*it})
        if(lengths<=0)return false
        val alignment=product/lengths
        if(alignment>-.15){
            // Follow the strongest peak in the same stroke rather than locking a noisy leading sample.
            if(alignment>.2&&linear.sumOf{it*it}>peak.sumOf{it*it})peak=linear
            return false
        }
        lastTrigger=now;peakAt=-1;return true
    }
}

enum class CaptureState { IDLE, RECORDING, PROCESSING, RESULT, ERROR, CLOSED }
class CaptureGate {
    var state = CaptureState.IDLE; private set
    var generation = 0; private set
    fun start(): Boolean {
        if (state !in listOf(CaptureState.IDLE,CaptureState.ERROR,CaptureState.RESULT)) return false
        generation++; state = CaptureState.RECORDING; return true
    }
    fun process(): Int? {
        if (state != CaptureState.RECORDING) return null
        state = CaptureState.PROCESSING; return generation
    }
    fun revise(): Int? {
        if (state != CaptureState.RESULT) return null
        generation++; state = CaptureState.PROCESSING; return generation
    }
    fun current(token: Int) = generation == token && state == CaptureState.PROCESSING
    fun complete(token: Int): Boolean { if (!current(token)) return false; state = CaptureState.RESULT; return true }
    fun fail(token: Int): Boolean { if (!current(token)) return false; state = CaptureState.ERROR; return true }
    fun cancel() { generation++; state = CaptureState.CLOSED }
}
