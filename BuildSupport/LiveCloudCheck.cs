using System;
using System.Net.Http;
using System.Threading;
using System.Threading.Tasks;
using System.IO;
using FlowType;

// Uses the app's existing encrypted user session. Never prints or exports credentials.
// Default: configure live speech, then close without microphone access or audio.
// Optional --synthetic <PCM24k WAV>: sends a generated fixture and exercises billable APIs.
class LiveCloudCheck {
    static int Main(string[] args){try{Run(args.Length==2&&(args[0]=="--synthetic"||args[0]=="--synthetic-buffered")?args[1]:null,args.Length==2&&args[0]=="--synthetic-buffered").GetAwaiter().GetResult();return 0;}catch(Exception e){Console.WriteLine(e is InvalidOperationException?e.Message:"Live connection check failed: "+e.GetType().Name);var socket=e as System.Net.WebSockets.WebSocketException;if(socket!=null)Console.WriteLine("WebSocket status: "+socket.WebSocketErrorCode);var web=e.InnerException as System.Net.WebException;if(web!=null){Console.WriteLine("Transport status: "+web.Status);var response=web.Response as System.Net.HttpWebResponse;if(response!=null)Console.WriteLine("HTTP status: "+(int)response.StatusCode);}return 1;}}
    static byte[] Pcm(string file){
        using(var input=new BinaryReader(File.OpenRead(file))){
            if(new string(input.ReadChars(4))!="RIFF")throw new InvalidOperationException("Use a PCM24k WAV fixture.");input.ReadInt32();if(new string(input.ReadChars(4))!="WAVE")throw new InvalidOperationException("Invalid WAV fixture.");
            bool valid=false;while(input.BaseStream.Position+8<=input.BaseStream.Length){string kind=new string(input.ReadChars(4));int size=input.ReadInt32();long end=input.BaseStream.Position+size;if(size<0||end>input.BaseStream.Length)throw new InvalidOperationException("Invalid WAV chunk.");if(kind=="fmt "){if(size<16)throw new InvalidOperationException("Invalid WAV format.");int format=input.ReadInt16(),channels=input.ReadInt16(),rate=input.ReadInt32();input.ReadInt32();input.ReadInt16();int bits=input.ReadInt16();valid=format==1&&channels==1&&rate==24000&&bits==16;}else if(kind=="data"){if(!valid||size<4800||size>2880000||size%2!=0)throw new InvalidOperationException("Use mono PCM16 at 24 kHz, under 60 seconds.");return input.ReadBytes(size);}input.BaseStream.Position=end+(size%2);}
            throw new InvalidOperationException("Missing WAV audio.");
        }
    }
    static async Task Run(string fixture,bool buffered){
        System.Net.ServicePointManager.SecurityProtocol=System.Net.SecurityProtocolType.Tls12;
        if(!CloudAuth.SignedIn)throw new InvalidOperationException("Sign in to the Windows app before the live connection check.");
        using(var cancellation=new CancellationTokenSource(TimeSpan.FromSeconds(35)))
        using(var http=new HttpClient(new HttpClientHandler{AllowAutoRedirect=false}))
        using(var live=new LiveDictationClient(cancellation.Token)){
            http.Timeout=TimeSpan.FromSeconds(20);
            string access=await CloudAuth.Access(http,cancellation.Token);
            if(buffered){var audio=Pcm(fixture);try{for(int offset=0;offset<audio.Length;offset+=4800){var chunk=new byte[Math.Min(4800,audio.Length-offset)];Array.Copy(audio,offset,chunk,0,chunk.Length);live.AddAudio(chunk);Array.Clear(chunk,0,chunk.Length);}var clock=System.Diagnostics.Stopwatch.StartNew();var connecting=live.Connect(access,"clean");var finishing=live.Finish();await connecting;var result=await finishing;Console.WriteLine("Buffered-before-connection test completed. No microphone used.");Console.WriteLine("Source: "+result.Raw);Console.WriteLine("English: "+result.Text);Console.WriteLine("Client wait after early Stop: "+clock.ElapsedMilliseconds+"ms");}finally{Array.Clear(audio,0,audio.Length);}return;}
            await live.Connect(access,"clean");
            Console.WriteLine("Authenticated live relay and gpt-live-transcribe session configured successfully. No microphone was used.");
            if(fixture!=null){
                byte[] audio=Pcm(fixture);
                bool stopped=false,provisional=false;live.Progress=item=>{if(item.Type=="transcript"&&!stopped&&!String.IsNullOrWhiteSpace(item.Text))provisional=true;};
                try{for(int offset=0;offset<audio.Length;offset+=4800){var chunk=new byte[Math.Min(4800,audio.Length-offset)];Array.Copy(audio,offset,chunk,0,chunk.Length);live.AddAudio(chunk);Array.Clear(chunk,0,chunk.Length);await Task.Delay(100,cancellation.Token);}stopped=true;var result=await live.Finish();Console.WriteLine("Synthetic English test; provisional speech before Stop: "+provisional);Console.WriteLine("Source: "+result.Raw);Console.WriteLine("English: "+result.Text);Console.WriteLine("After Stop milliseconds: speech="+result.Timings.SpeechMs+", English="+result.Timings.RewriteMs+", total="+result.Timings.TotalMs);if(!provisional)throw new InvalidOperationException("Live transcript did not arrive before Stop.");}finally{Array.Clear(audio,0,audio.Length);}
            }
        }
    }
}
