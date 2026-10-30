using System;
using System.Net;
using System.Net.Http;
using System.Net.Sockets;
using System.Threading;
using System.Threading.Tasks;
using FlowType;
public static class CloudLoopbackChecks {
 static int checks;
 static void Check(bool value,string label){checks++;if(!value)throw new Exception(label);}
 public static void Main(){Run().GetAwaiter().GetResult();Console.WriteLine(checks+" loopback sign-in transport checks passed. No real account, browser or provider request was used.");}
 static async Task Run(){
  int port;
  using(var server=new CloudLoopbackLogin(0))using(var cts=new CancellationTokenSource(TimeSpan.FromSeconds(15)))using(var client=new HttpClient(new HttpClientHandler{UseProxy=false})){
   server.Start();port=server.Port;string root="http://localhost:"+port+"/";
   var waiting=server.Receive(address=>new Uri(address).Query=="?flow_state=fixture&code=fixture-code",cts.Token);
   var bad=await client.PostAsync(root,new StringContent("not a callback"));Check(bad.StatusCode==HttpStatusCode.BadRequest,"Only GET accepted");Check(!waiting.IsCompleted,"Invalid method cannot complete sign-in");
   using(var request=new HttpRequestMessage(HttpMethod.Get,root+"?flow_state=fixture&code=fixture-code")){request.Headers.Host="attacker.example";var refused=await client.SendAsync(request);Check(refused.StatusCode==HttpStatusCode.BadRequest,"DNS rebinding host rejected");}
   var wrong=await client.GetAsync(root+"?flow_state=wrong&code=fixture-code");Check(wrong.StatusCode==HttpStatusCode.BadRequest,"Nonce checked");Check(!waiting.IsCompleted,"Wrong nonce cannot consume callback");
   var good=await client.GetAsync(root+"?flow_state=fixture&code=fixture-code");Check(good.IsSuccessStatusCode,"Valid callback accepted");Check(good.Headers.CacheControl.NoStore,"No-store response");var html=await good.Content.ReadAsStringAsync();Check(!html.Contains("fixture-code"),"Code never echoed to browser");Check(await waiting==root+"?flow_state=fixture&code=fixture-code","Validated address returned");
  }
  using(var rebound=new CloudLoopbackLogin(port)){rebound.Start();Check(rebound.Port==port,"Return port released after completion");}
  using(var server=new CloudLoopbackLogin(0))using(var cts=new CancellationTokenSource()){
   server.Start();var pending=server.Receive(address=>true,cts.Token);cts.Cancel();bool cancelled=false;try{await pending;}catch(OperationCanceledException){cancelled=true;}Check(cancelled,"Cancellation stops listener");
  }
 }
}
