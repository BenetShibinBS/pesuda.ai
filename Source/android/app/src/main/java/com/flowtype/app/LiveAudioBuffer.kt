package com.flowtype.app

// A bounded, private FIFO. Audio cannot leave it before the authenticated relay is ready.
internal class LiveAudioBuffer(private val limit:Int=768000) {
    private val lock=Object();private val frames=java.util.ArrayDeque<ByteArray>()
    private var bytes=0;private var ready=false;private var ended=false;private var cancelled=false
    fun append(source:ByteArray,count:Int){synchronized(lock){
        check(!cancelled&&!ended){"Live recording ended."}
        require(count>0&&count<=source.size&&count%2==0&&count<=16384){"Invalid live audio chunk."}
        check(bytes+count<=limit){"Live connection cannot keep up. Please try again."}
        frames.add(source.copyOf(count));bytes+=count;lock.notifyAll()
    }}
    fun ready(){synchronized(lock){check(!cancelled);ready=true;lock.notifyAll()}}
    fun finish(){synchronized(lock){ended=true;lock.notifyAll()}}
    fun take():ByteArray?=synchronized(lock){
        while(!cancelled&&(!ready||(frames.isEmpty()&&!ended)))lock.wait()
        check(!cancelled){"Live recording ended."}
        if(frames.isEmpty())null else frames.remove().also{bytes-=it.size}
    }
    fun cancel(){synchronized(lock){cancelled=true;while(frames.isNotEmpty())frames.remove().fill(0);bytes=0;lock.notifyAll()}}
}
