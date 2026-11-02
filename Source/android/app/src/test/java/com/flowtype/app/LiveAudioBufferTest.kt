package com.flowtype.app

import org.junit.Assert.*
import org.junit.Test
import java.util.concurrent.*

class LiveAudioBufferTest {
    @Test fun audioIsCopiedAndCannotBeTakenBeforeCloudReadiness(){
        val buffer=LiveAudioBuffer();val source=byteArrayOf(1,0,2,0);buffer.append(source,source.size);source.fill(0)
        val entered=CountDownLatch(1);val worker=Executors.newSingleThreadExecutor()
        try{val next=worker.submit<ByteArray?>{entered.countDown();buffer.take()};assertTrue(entered.await(1,TimeUnit.SECONDS));assertThrows(TimeoutException::class.java){next.get(50,TimeUnit.MILLISECONDS)};buffer.ready();assertArrayEquals(byteArrayOf(1,0,2,0),next.get(1,TimeUnit.SECONDS))}finally{buffer.cancel();worker.shutdownNow()}
    }
    @Test fun stopBeforeReadyStillDrainsEveryFrameInOrderBeforeFinish(){
        val buffer=LiveAudioBuffer();buffer.append(byteArrayOf(1,0),2);buffer.append(byteArrayOf(2,0),2);buffer.finish()
        val worker=Executors.newSingleThreadExecutor()
        try{val next=worker.submit<ByteArray?>{buffer.take()};assertThrows(TimeoutException::class.java){next.get(50,TimeUnit.MILLISECONDS)};buffer.ready();assertArrayEquals(byteArrayOf(1,0),next.get(1,TimeUnit.SECONDS));assertArrayEquals(byteArrayOf(2,0),buffer.take());assertNull(buffer.take())}finally{buffer.cancel();worker.shutdownNow()}
    }
    @Test fun cancellationWakesWaitingSenderAndRejectsFurtherAudio(){
        val buffer=LiveAudioBuffer();buffer.append(byteArrayOf(1,0),2);val worker=Executors.newSingleThreadExecutor()
        try{val next=worker.submit<ByteArray?>{buffer.take()};buffer.cancel();val error=assertThrows(ExecutionException::class.java){next.get(1,TimeUnit.SECONDS)};assertTrue(error.cause is IllegalStateException);assertThrows(IllegalStateException::class.java){buffer.append(byteArrayOf(2,0),2)}}finally{worker.shutdownNow()}
    }
    @Test fun queueIsBoundedAndRejectsInvalidPcm(){
        val buffer=LiveAudioBuffer(4);buffer.append(byteArrayOf(1,0,2,0),4);assertThrows(IllegalStateException::class.java){buffer.append(byteArrayOf(3,0),2)};buffer.cancel();val odd=LiveAudioBuffer();assertThrows(IllegalArgumentException::class.java){odd.append(byteArrayOf(1),1)};odd.cancel()
    }
}
