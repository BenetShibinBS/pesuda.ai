package com.flowtype.app

import org.junit.Assert.*
import org.junit.Test
import java.net.URI
import java.net.URLDecoder

class GoogleSignInFlowTest {
    private class Store:GoogleSignInStore {
        override var cloudAccess="old-access";override var cloudRefresh="old-refresh";override var cloudEpoch=0
        var pending:PendingGoogleSignIn?=null
        override fun clearCloudSession(){cloudAccess="";cloudRefresh="";pending=null;cloudEpoch++}
        override fun saveCloudSession(access:String,refresh:String,epoch:Int){check(epoch==cloudEpoch);cloudAccess=access;cloudRefresh=refresh}
        override fun pendingGoogleSignIn()=pending
        override fun saveGoogleSignIn(flow:PendingGoogleSignIn){pending=flow}
        override fun clearGoogleSignIn(){pending=null}
    }
    private fun callback(store:Store,code:String="fixture-code")=GoogleSignInFlow.callback+"?flow_state="+store.pending!!.state+"&code="+code
    private fun query(url:String)=URI(url).rawQuery.split('&').associate{val parts=it.split('=',limit=2);parts[0] to URLDecoder.decode(parts[1],"UTF-8")}
    @Test fun challengeMatchesRfc7636Sha256Vector(){assertEquals("E9Melhoa2OwvFrEMTJguCHaoeK1t8URWbuGJSstw-cM",GoogleSignInFlow.challenge("dBjftJeZ4CVP-mB92K27uhbUJU1p1r_wW1gFWFOEjXk"))}
    @Test fun browserUrlUsesFixedProjectAndS256AndNeverIncludesVerifier(){val store=Store();val flow=GoogleSignInFlow(store,{1000});val url=flow.begin();val params=query(url);assertEquals(SupabaseConfig.url+"/auth/v1/authorize",url.substringBefore('?'));assertEquals("google",params["provider"]);assertEquals("s256",params["code_challenge_method"]);assertEquals(GoogleSignInFlow.challenge(store.pending!!.verifier),params["code_challenge"]);assertEquals(GoogleSignInFlow.callback+"?flow_state="+store.pending!!.state,params["redirect_to"]);assertEquals(43,store.pending!!.verifier.length);assertFalse(url.contains(store.pending!!.verifier));assertEquals("",store.cloudRefresh)}
    @Test fun matchingCodeConsumedOnceWithOriginalEpoch(){val store=Store();val flow=GoogleSignInFlow(store,{1000});flow.begin();val verifier=store.pending!!.verifier;val url=callback(store);val exchange=flow.consume(url);assertEquals("fixture-code",exchange.code);assertEquals(verifier,exchange.verifier);assertEquals(store.cloudEpoch,exchange.epoch);assertNull(store.pending);assertThrows(IllegalStateException::class.java){flow.consume(url)}}
    @Test fun unsolicitedCallbackIsRejected(){assertThrows(IllegalStateException::class.java){GoogleSignInFlow(Store(),{1000}).consume(GoogleSignInFlow.callback+"?code=fixture")}}
    @Test fun stateMismatchCannotConsumeLegitimateAttempt(){val store=Store();val flow=GoogleSignInFlow(store,{1000});flow.begin();assertThrows(IllegalArgumentException::class.java){flow.consume(GoogleSignInFlow.callback+"?flow_state=wrong&code=fixture")};assertNotNull(store.pending);assertEquals("fixture-code",flow.consume(callback(store)).code)}
    @Test fun wrongOriginPathPortOrUserInfoRejected(){val store=Store();val flow=GoogleSignInFlow(store,{1000});flow.begin();for(prefix in listOf("https://auth/google","com.flowtype.app://evil/google","com.flowtype.app://auth/google/other","com.flowtype.app://auth:443/google","com.flowtype.app://user@auth/google")){assertThrows(IllegalArgumentException::class.java){flow.consume(prefix+"?flow_state="+store.pending!!.state+"&code=fixture")}};assertNotNull(store.pending)}
    @Test fun expiredAndFutureTransactionsFailClosed(){for(current in listOf(601001L,999L)){val store=Store();var clock=1000L;val flow=GoogleSignInFlow(store,{clock});flow.begin();val url=callback(store);clock=current;assertThrows(IllegalStateException::class.java){flow.consume(url)};assertNull(store.pending)}}
    @Test fun signOutOrProjectChangeInvalidatesCallback(){val store=Store();val flow=GoogleSignInFlow(store,{1000});flow.begin();val url=callback(store);store.cloudEpoch++;assertThrows(IllegalStateException::class.java){flow.consume(url)};flow.begin();val other=callback(store);store.pending=store.pending!!.copy(project="https://other.example");assertThrows(IllegalStateException::class.java){flow.consume(other)}}
    @Test fun duplicateParamsAndTokenFragmentsNeverBecomeSessions(){val store=Store();val flow=GoogleSignInFlow(store,{1000});flow.begin();val url=callback(store);for(suffix in listOf("&code=second","&flow_state=other","#access_token=fixture&refresh_token=fixture","&access_token=fixture")){assertThrows(IllegalArgumentException::class.java){flow.consume(url+suffix)}};assertNotNull(store.pending);assertEquals("",store.cloudAccess)}
    @Test fun cancellationConsumesPendingAndDoesNotReflectProviderDetails(){val store=Store();val flow=GoogleSignInFlow(store,{1000});flow.begin();val state=store.pending!!.state;val e=assertThrows(IllegalStateException::class.java){flow.consume(GoogleSignInFlow.callback+"?flow_state="+state+"#error=access_denied&error_description=private-provider-detail")};assertNull(store.pending);assertFalse(e.message!!.contains("private-provider-detail"));assertEquals("",store.cloudRefresh)}
    @Test fun startingAgainUsesNewSecretsAndRejectsEarlierReturn(){val store=Store();val flow=GoogleSignInFlow(store,{1000});flow.begin();val previous=callback(store);val verifier=store.pending!!.verifier;flow.begin();assertNotEquals(verifier,store.pending!!.verifier);assertThrows(IllegalArgumentException::class.java){flow.consume(previous)};assertEquals("fixture-code",flow.consume(callback(store)).code)}
}
