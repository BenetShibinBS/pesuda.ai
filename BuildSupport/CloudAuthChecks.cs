using System;
using System.Text;
using FlowType;
public static class CloudAuthChecks {
 static int checks;
 static void Check(bool value,string label){checks++;if(!value)throw new Exception(label);}
 static void Reject(string address,CloudAccount a,long now,string label){bool rejected=false;try{CloudAuth.ValidateCallback(address,a,now);}catch(InvalidOperationException){rejected=true;}Check(rejected,label);}
 public static void Main(){
  Check(CloudAuth.Challenge("dBjftJeZ4CVP-mB92K27uhbUJU1p1r_wW1gFWFOEjXk")=="E9Melhoa2OwvFrEMTJguCHaoeK1t8URWbuGJSstw-cM","S256 RFC vector");
  long now=DateTime.UtcNow.Ticks;var pending=new CloudAccount{Verifier="private-pkce-fixture",State="fixture-state",Began=now};
  string good=CloudAuth.CallbackUrl+"?flow_state=fixture-state&code=one-time-code";
  Check(CloudAuth.ValidateCallback(good,pending,now)=="one-time-code","Valid callback");
  foreach(string address in new[]{good.Replace("fixture-state","wrong"),good+"&code=duplicate",good+"&access_token=do-not-accept",good+"#refresh_token=do-not-accept",good.Replace("com.flowtype.app:","https:"),good.Replace("auth/google","evil/google"),good.Replace("/google","/other"),good.Replace("one-time-code","has%20space"),good.Replace("&code=one-time-code",""),good+"&error=declined",new string('x',9000)})Reject(address,pending,now,"Reject invalid callback");
  Reject(good,pending,now+TimeSpan.FromMinutes(11).Ticks,"Expired flow");Reject(good,pending,now-1,"Future timestamp");Reject(good,new CloudAccount(),now,"Uninitiated callback");
  Check(CloudAuth.ValidateCallback("http://localhost:3000/?flow_state=fixture-state&code=one-time-code",pending,now)=="one-time-code","Loopback callback");
  foreach(string bad in new[]{"http://localhost:3001/?flow_state=fixture-state&code=x","http://evil.example:3000/?flow_state=fixture-state&code=x","http://localhost:3000/other?flow_state=fixture-state&code=x","https://localhost:3000/?flow_state=fixture-state&code=x"})Reject(bad,pending,now,"Loopback boundary");
  var tokens=Json.Decode<CloudTokens>(Encoding.UTF8.GetBytes("{\"access_token\":\"access-fixture\",\"refresh_token\":\"refresh-fixture\",\"user\":{\"email\":\"fixture@example.test\"}}"));
  Check(tokens.Access=="access-fixture"&&tokens.Refresh=="refresh-fixture"&&tokens.User.Email=="fixture@example.test","Session fields");
  var roundtrip=Json.Decode<CloudAccount>(Json.Encode(pending));Check(roundtrip.State==pending.State&&roundtrip.Generation==pending.Generation&&roundtrip.Enabled,"Store fields serialize");
  var message=Json.Decode<StreamEvent>(Encoding.UTF8.GetBytes("{\"type\":\"error\",\"message\":\"OpenAI key rejected\"}"));Check(message.Message=="OpenAI key rejected","Cloud errors readable");
  Console.WriteLine(checks+" Windows cloud auth checks passed. No account, registry or credential files were changed.");
 }
}
