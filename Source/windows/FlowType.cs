using System;
using System.Collections.Generic;
using System.Diagnostics;
using System.Drawing;
using System.Drawing.Drawing2D;
using System.IO;
using System.Net;
using System.Net.Http;
using System.Net.WebSockets;
using System.Runtime.InteropServices;
using System.Runtime.Serialization;
using System.Runtime.Serialization.Json;
using System.Security.Cryptography;
using System.Text;
using System.Threading;
using System.Threading.Tasks;
using System.Windows.Automation;
using System.Windows.Forms;

namespace FlowType {
    public static class Entry {
        public static bool RequestGoogle;
        [STAThread] public static void Main() {
            Application.EnableVisualStyles();
            Application.SetUnhandledExceptionMode(UnhandledExceptionMode.CatchException);
            Application.ThreadException += delegate(object sender, ThreadExceptionEventArgs args) { WindowFailure.Report(args.Exception); };
            try { Run(); } catch (Exception error) { WindowFailure.Report(error); }
        }
        public static void Run() {
            string[] arguments = Environment.GetCommandLineArgs();RequestGoogle=arguments.Length==2&&arguments[1]=="--cloud-sign-in"; bool callback = arguments.Length == 3 && arguments[1] == "--cloud-callback";
            if(callback) { try { CloudAuth.StageCallback(arguments[2]); } catch(InvalidOperationException e) { MessageBox.Show(e.Message,"PESUDA.AI sign-in"); return; } }
            Application.EnableVisualStyles();
            Application.SetCompatibleTextRenderingDefault(false);
            ServicePointManager.SecurityProtocol = SecurityProtocolType.Tls12;
            string identity = System.Security.Principal.WindowsIdentity.GetCurrent().User.Value;
            bool first;
            using (var single = new Mutex(true, "Local\\FlowType.Floating." + identity, out first)) {
                if (!first) {
                    var window = Native.FindWindow(null, "PESUDA.AI");
                    if (window != IntPtr.Zero) Native.PostMessage(window, callback ? AppMessages.AuthReady : (RequestGoogle ? AppMessages.BeginSignIn : AppMessages.Open), IntPtr.Zero, IntPtr.Zero);
                    return;
                }
                try { Application.Run(new FloatingContext()); } finally { single.ReleaseMutex(); }
            }
        }
    }
    /// <summary>Temporary loopback-only OAuth return listener. No recording, keys or general HTTP service.</summary>
    public sealed class CloudLoopbackLogin : IDisposable {
        System.Net.Sockets.TcpListener ipv4, ipv6;
        bool disposed;
        readonly int requestedPort;
        public int Port { get; private set; }
        public CloudLoopbackLogin(int port=3000) { requestedPort=port; }
        public void Start() {
            try {
                ipv4=new System.Net.Sockets.TcpListener(IPAddress.Loopback,requestedPort);ipv4.Server.ExclusiveAddressUse=true;ipv4.Start(4);Port=((IPEndPoint)ipv4.LocalEndpoint).Port;
                if(System.Net.Sockets.Socket.OSSupportsIPv6){ipv6=new System.Net.Sockets.TcpListener(IPAddress.IPv6Loopback,Port);ipv6.Server.ExclusiveAddressUse=true;ipv6.Start(4);}
            } catch { Dispose();throw new InvalidOperationException("Sign-in return port is busy. Close the app using localhost:3000, then try again."); }
        }
        static void Observe(Task task) { task.ContinueWith(t=>{var ignored=t.Exception;},TaskContinuationOptions.OnlyOnFaulted); }
        public async Task<string> Receive(Func<string,bool> validate, CancellationToken cancellation) {
            if(ipv4==null)throw new InvalidOperationException("Start sign-in first.");
            using(var lifetime=CancellationTokenSource.CreateLinkedTokenSource(cancellation)) {
                lifetime.CancelAfter(TimeSpan.FromMinutes(10));
                using(lifetime.Token.Register(Dispose)) {
                    Task<System.Net.Sockets.TcpClient> four=ipv4.AcceptTcpClientAsync(),six=ipv6==null?null:ipv6.AcceptTcpClientAsync();Observe(four);if(six!=null)Observe(six);
                    while(!lifetime.IsCancellationRequested&&!disposed) {
                        var selected=six==null?four:await Task.WhenAny(four,six).ConfigureAwait(false);
                        System.Net.Sockets.TcpClient client;
                        try{client=await selected.ConfigureAwait(false);}catch{throw new OperationCanceledException(lifetime.Token);}
                        if(selected==four){four=ipv4.AcceptTcpClientAsync();Observe(four);}else{six=ipv6.AcceptTcpClientAsync();Observe(six);}
                        using(client) using(var socket=client.GetStream()) using(var requestLimit=CancellationTokenSource.CreateLinkedTokenSource(lifetime.Token)) {
                            requestLimit.CancelAfter(TimeSpan.FromSeconds(5));
                            using(var requestAbort=requestLimit.Token.Register(delegate{client.Close();})) {
                            string address=null;bool accepted=false;
                            try {
                                var header=new MemoryStream();byte[] single=new byte[1];
                                while(header.Length<12288) { int count=await socket.ReadAsync(single,0,1,requestLimit.Token).ConfigureAwait(false);if(count==0)break;header.WriteByte(single[0]);var bytes=header.GetBuffer();int length=(int)header.Length;if(length>=4&&bytes[length-4]==13&&bytes[length-3]==10&&bytes[length-2]==13&&bytes[length-1]==10)break; }
                                string raw=Encoding.ASCII.GetString(header.ToArray());var lines=raw.Split(new string[]{"\r\n"},StringSplitOptions.None);var first=lines[0].Split(' ');string host=null;int hosts=0;
                                foreach(string line in lines)if(line.StartsWith("Host:",StringComparison.OrdinalIgnoreCase)){host=line.Substring(5).Trim();hosts++;}
                                if(header.Length>=12288||first.Length!=3||first[0]!="GET"||first[1].Length>8192||!first[1].StartsWith("/")||first[1].StartsWith("//")||hosts!=1||!String.Equals(host,"localhost:"+Port,StringComparison.OrdinalIgnoreCase))throw new InvalidOperationException();
                                address="http://localhost:"+Port+first[1];var uri=new Uri(address);if(uri.AbsolutePath!="/")throw new InvalidOperationException();
                                accepted=validate(address);
                            } catch { accepted=false; }
                            string message=accepted?"Sign-in returned to PESUDA.AI. You can close this tab and return to the app.":"This sign-in link is not valid. Return to PESUDA.AI and choose Continue with Google again.";
                            byte[] body=Encoding.UTF8.GetBytes("<!doctype html><html><head><meta charset=\"utf-8\"><title>PESUDA.AI</title></head><body><h2>PESUDA.AI</h2><p>"+message+"</p></body></html>");
                            byte[] response=Encoding.ASCII.GetBytes("HTTP/1.1 "+(accepted?"200 OK":"400 Bad Request")+"\r\nContent-Type: text/html; charset=utf-8\r\nCache-Control: no-store\r\nReferrer-Policy: no-referrer\r\nX-Content-Type-Options: nosniff\r\nContent-Security-Policy: default-src 'none'; frame-ancestors 'none'\r\nConnection: close\r\nContent-Length: "+body.Length+"\r\n\r\n");
                            try{await socket.WriteAsync(response,0,response.Length,requestLimit.Token).ConfigureAwait(false);await socket.WriteAsync(body,0,body.Length,requestLimit.Token).ConfigureAwait(false);}catch{}
                            if(accepted)return address;
                            }
                        }
                    }
                }
            }
            throw new OperationCanceledException();
        }
        public void Dispose() { if(disposed)return;disposed=true;try{if(ipv4!=null)ipv4.Stop();}catch{}try{if(ipv6!=null)ipv6.Stop();}catch{} }
    }

    [DataContract] public sealed class CloudAccount {
        [DataMember] public bool Enabled = true;
        [DataMember] public bool Consented;
        [DataMember] public string Generation = Guid.NewGuid().ToString("N");
        [DataMember] public string Access = "", Refresh = "", Email = "";
        [DataMember] public string Verifier = "", State = "", Callback = "";
        [DataMember] public long Began;
    }
    [DataContract] public sealed class CloudTokens {
        [DataMember(Name="access_token")] public string Access;
        [DataMember(Name="refresh_token")] public string Refresh;
        [DataMember(Name="user")] public CloudUser User;
    }
    [DataContract] public sealed class CloudUser { [DataMember(Name="email")] public string Email; }
    [DataContract] public sealed class CloudExchange {
        [DataMember(Name="auth_code")] public string Code;
        [DataMember(Name="code_verifier")] public string Verifier;
    }
    [DataContract] public sealed class CloudRenewal { [DataMember(Name="refresh_token")] public string Token; }
    public static class CloudAuth {
        public const string Url = "https://xaachcvncuuruxjgooik.supabase.co";
        public const string PublicKey = "sb_publishable_k8FSaW1f27F-ZwhHzoEEnw_WyV96IsJ";
        public const string CallbackUrl = "com.flowtype.app://auth/google";
        public const string DesktopCallbackUrl = "http://localhost:3000/";
        static readonly object sync = new object();
        static readonly SemaphoreSlim renewal = new SemaphoreSlim(1, 1);
        static string StorePath { get { return Path.Combine(Environment.GetFolderPath(Environment.SpecialFolder.LocalApplicationData), "FlowType", "cloud.dat"); } }
        public static CloudAccount Load() {
            lock(sync) { try { return Json.Decode<CloudAccount>(ProtectedData.Unprotect(File.ReadAllBytes(StorePath), null, DataProtectionScope.CurrentUser)); } catch { return new CloudAccount(); } }
        }
        public static void Save(CloudAccount value) {
            lock(sync) {
                Directory.CreateDirectory(Path.GetDirectoryName(StorePath));
                string temporary = StorePath + "." + Guid.NewGuid().ToString("N") + ".tmp";
                try { File.WriteAllBytes(temporary, ProtectedData.Protect(Json.Encode(value), null, DataProtectionScope.CurrentUser)); if(File.Exists(StorePath)) File.Replace(temporary, StorePath, null); else File.Move(temporary, StorePath); }
                finally { if(File.Exists(temporary)) File.Delete(temporary); }
            }
        }
        public static bool Enabled { get { return Load().Enabled; } }
        public static bool SignedIn { get { var a = Load(); return !String.IsNullOrEmpty(a.Access) && !String.IsNullOrEmpty(a.Refresh); } }
        public static void SetEnabled(bool enabled) { var a=Load(); a.Enabled=enabled; Save(a); }
        public static string Challenge(string verifier) { using(var hash=SHA256.Create()) return Base64Url(hash.ComputeHash(Encoding.ASCII.GetBytes(verifier))); }
        static string Base64Url(byte[] bytes) { return Convert.ToBase64String(bytes).TrimEnd('=').Replace('+','-').Replace('/','_'); }
        static string Secret() { byte[] bytes=new byte[32]; using(var rng=RandomNumberGenerator.Create()) rng.GetBytes(bytes); return Base64Url(bytes); }
        public static string Begin() {
            var a=new CloudAccount { Enabled=true, Verifier=Secret(), State=Secret(), Began=DateTime.UtcNow.Ticks }; Save(a);
            return Url + "/auth/v1/authorize?provider=google&redirect_to=" + Uri.EscapeDataString(DesktopCallbackUrl+"?flow_state="+a.State) + "&code_challenge=" + Challenge(a.Verifier) + "&code_challenge_method=s256&prompt=select_account";
        }
        public static string ValidateCallback(string address, CloudAccount a, long now) {
            Uri uri;
            if(String.IsNullOrEmpty(address)||address.Length>8192||!Uri.TryCreate(address,UriKind.Absolute,out uri)||!((uri.Scheme=="com.flowtype.app"&&uri.Authority=="auth"&&uri.AbsolutePath=="/google"&&uri.Port==-1)||(uri.Scheme=="http"&&uri.Host=="localhost"&&uri.Port==3000&&uri.AbsolutePath=="/"))||uri.UserInfo!=""||uri.Fragment!="") throw new InvalidOperationException("Invalid Google sign-in link. Start again in PESUDA.AI.");
            if(String.IsNullOrEmpty(a.Verifier)||String.IsNullOrEmpty(a.State)||now<a.Began||now-a.Began>TimeSpan.FromMinutes(10).Ticks) throw new InvalidOperationException("Google sign-in expired. Start again in PESUDA.AI.");
            var values=new Dictionary<string,string>();
            foreach(string part in uri.Query.TrimStart('?').Split('&')) { if(part.Length==0)continue; var pair=part.Split(new char[]{'='},2); string key=Uri.UnescapeDataString(pair[0].Replace('+',' ')); if(values.ContainsKey(key))throw new InvalidOperationException("Invalid Google sign-in link."); values[key]=Uri.UnescapeDataString((pair.Length>1?pair[1]:"").Replace('+',' ')); }
            string state, code;
            if(!values.TryGetValue("flow_state",out state)||state!=a.State||values.ContainsKey("access_token")||values.ContainsKey("refresh_token"))throw new InvalidOperationException("Invalid Google sign-in state. Start again in PESUDA.AI.");
            if(values.ContainsKey("error"))throw new InvalidOperationException("Google sign-in was cancelled. Please try again.");
            if(!values.TryGetValue("code",out code)||code.Length<1||code.Length>2048)throw new InvalidOperationException("Google sign-in returned no code.");
            foreach(char c in code)if(Char.IsWhiteSpace(c)||Char.IsControl(c))throw new InvalidOperationException("Invalid Google sign-in code.");
            return code;
        }
        public static void StageCallback(string address) { var a=Load(); ValidateCallback(address,a,DateTime.UtcNow.Ticks); a.Callback=address; Save(a); }
        public static void RegisterProtocol() {
            // Per-user registration; no administrator privileges and no provider secret.
            using(var key=Microsoft.Win32.Registry.CurrentUser.CreateSubKey(@"Software\Classes\com.flowtype.app")) { key.SetValue("", "URL:PESUDA.AI sign-in"); key.SetValue("URL Protocol", ""); using(var command=key.CreateSubKey(@"shell\open\command")) command.SetValue("", "\""+Application.ExecutablePath+"\" --cloud-callback \"%1\""); }
        }
        static async Task<CloudTokens> TokenRequest(HttpClient client, string grant, byte[] body, CancellationToken cancellation) {
            using(var request=new HttpRequestMessage(HttpMethod.Post, Url+"/auth/v1/token?grant_type="+grant)) {
                request.Headers.Add("apikey", PublicKey); request.Content=new ByteArrayContent(body); request.Content.Headers.ContentType=new System.Net.Http.Headers.MediaTypeHeaderValue("application/json");
                using(var response=await client.SendAsync(request,cancellation)) {
                    if(!response.IsSuccessStatusCode) { if(response.StatusCode==HttpStatusCode.BadRequest||response.StatusCode==HttpStatusCode.Unauthorized)throw new ExpiredSession();throw new InvalidOperationException("Cloud sign-in is unavailable. Please try again."); }
                    var bytes=await response.Content.ReadAsByteArrayAsync(); if(bytes.Length>65536)throw new InvalidOperationException("Cloud session response too large."); var tokens=Json.Decode<CloudTokens>(bytes);
                    if(String.IsNullOrEmpty(tokens.Access)||String.IsNullOrEmpty(tokens.Refresh)||tokens.Access.Length>8192||tokens.Refresh.Length>8192)throw new InvalidOperationException("Cloud sign-in returned an invalid session."); return tokens;
                }
            }
        }
        public sealed class ExpiredSession : InvalidOperationException { public ExpiredSession():base("Google session expired. Sign in again."){} }
        public static async Task<bool> CompletePending(HttpClient client, CancellationToken cancellation) {
            await renewal.WaitAsync(cancellation);
            try { var a=Load(); if(String.IsNullOrEmpty(a.Callback))return false; string code=ValidateCallback(a.Callback,a,DateTime.UtcNow.Ticks); string verifier=a.Verifier; a.Callback=a.Verifier=a.State=""; a.Began=0; Save(a);
                var tokens=await TokenRequest(client,"pkce",Json.Encode(new CloudExchange{Code=code,Verifier=verifier}),cancellation);
                // A new sign-in or sign-out during exchange must supersede this response.
                var current=Load(); if(!current.Enabled||current.State!=""||current.Generation!=a.Generation)throw new InvalidOperationException("Account changed. Please sign in again.");
                current.Access=tokens.Access; current.Refresh=tokens.Refresh; current.Email=tokens.User==null?"":tokens.User.Email; Save(current); return true;
            } finally { renewal.Release(); }
        }
        public static async Task<string> Access(HttpClient client, CancellationToken cancellation) {
            await renewal.WaitAsync(cancellation);
            try { var a=Load(); if(!a.Enabled||String.IsNullOrEmpty(a.Refresh))throw new InvalidOperationException("Continue with Google first.");
                long now=(long)(DateTime.UtcNow-new DateTime(1970,1,1)).TotalSeconds;
                if(SessionClock.NeedsRenewal(a.Access,now)) { string refresh=a.Refresh; CloudTokens tokens;try{tokens=await TokenRequest(client,"refresh_token",Json.Encode(new CloudRenewal{Token=refresh}),cancellation);}catch(ExpiredSession){if(Load().Refresh==refresh)Forget();throw;} var current=Load(); if(!current.Enabled||current.Refresh!=refresh)throw new InvalidOperationException("Account changed. Sign in again."); current.Access=tokens.Access; current.Refresh=tokens.Refresh; Save(current); a=current; }
                return a.Access;
            } finally { renewal.Release(); }
        }
        public static void Forget() { Save(new CloudAccount()); }
    }

    public static class WindowFailure {
        static bool reporting;
        public static void Report(Exception error) {
            if (reporting) return; reporting = true;
            string path = Path.Combine(Environment.GetFolderPath(Environment.SpecialFolder.LocalApplicationData), "FlowType", "last-error.txt");
            try {
                Directory.CreateDirectory(Path.GetDirectoryName(path));
                var native = error as System.ComponentModel.Win32Exception;
                // Method names/error codes only: do not persist exception messages, speech or credentials.
                File.WriteAllText(path, DateTime.UtcNow.ToString("o") + "\r\n" + error.GetType().FullName + "\r\nHResult: " + error.HResult + "\r\nNative code: " + (native == null ? 0 : native.NativeErrorCode) + "\r\n" + error.StackTrace);
            } catch { }
            try { MessageBox.Show("PESUDA.AI could not open its window. Close it and start it again. If it happens again, send the last-error.txt file from your local FlowType settings folder.", "PESUDA.AI", MessageBoxButtons.OK, MessageBoxIcon.Information); } catch { }
            Application.Exit();
        }
    }
    public static class Json {
        public static byte[] Encode<T>(T value) { using (var stream = new MemoryStream()) { new DataContractJsonSerializer(typeof(T)).WriteObject(stream, value); return stream.ToArray(); } }
        public static T Decode<T>(byte[] bytes) { using (var stream = new MemoryStream(bytes)) return (T)new DataContractJsonSerializer(typeof(T)).ReadObject(stream); }
    }
    [DataContract] public class LocalSettings {
        [DataMember] public string Endpoint = "http://localhost:8787";
        [DataMember] public string Token = "";
        [DataMember] public string RefreshToken = "";
        [DataMember] public bool CloudConsent;
        private static string PathName { get { return Path.Combine(Environment.GetFolderPath(Environment.SpecialFolder.LocalApplicationData), "FlowType", "session.dat"); } }
        public static LocalSettings Load() {
            try { return Json.Decode<LocalSettings>(ProtectedData.Unprotect(File.ReadAllBytes(PathName), null, DataProtectionScope.CurrentUser)); }
            catch { return new LocalSettings(); }
        }
        public void Save() {
            Directory.CreateDirectory(Path.GetDirectoryName(PathName));
            File.WriteAllBytes(PathName, ProtectedData.Protect(Json.Encode(this), null, DataProtectionScope.CurrentUser));
        }
        public static void Delete() { if (File.Exists(PathName)) File.Delete(PathName); }
        public static bool ValidEndpoint(string value) {
            Uri uri;
            return Uri.TryCreate(value, UriKind.Absolute, out uri) && String.IsNullOrEmpty(uri.UserInfo) && String.IsNullOrEmpty(uri.Query) && String.IsNullOrEmpty(uri.Fragment) && uri.AbsolutePath == "/" &&
                (uri.Scheme == "https" || (uri.Scheme == "http" && (uri.Host == "localhost" || uri.Host == "127.0.0.1" || uri.Host == "[::1]")));
        }
    }
    [DataContract] public class TokenPayload {
        [DataMember(Name="exp")] public long Expiry;
    }
    [DataContract] public class SessionResponse {
        [DataMember(Name="accessToken")] public string AccessToken;
        [DataMember(Name="error")] public string Error;
    }
    public static class SessionClock {
        public static bool NeedsRenewal(string token, long now) {
            try {
                string payload = token.Split('.')[1].Replace('-', '+').Replace('_', '/');
                payload = payload.PadRight((payload.Length + 3) / 4 * 4, '=');
                return Json.Decode<TokenPayload>(Convert.FromBase64String(payload)).Expiry <= now + 60;
            } catch { return true; }
        }
    }
    [DataContract] public class DictationRequest {
        [DataMember(Name="audioBase64")] public string Audio;
        [DataMember(Name="mimeType")] public string Mime = "audio/wav";
        [DataMember(Name="style")] public string Style;
    }
    [DataContract] public class DictationResponse {
        [DataMember(Name="text")] public string Text;
        [DataMember(Name="rawText")] public string Raw;
        [DataMember(Name="warning")] public string Warning;
        [DataMember(Name="demo")] public bool Demo;
        [DataMember(Name="error")] public string Error;
        [DataMember(Name="timings")] public StageTimings Timings;
    }
    [DataContract] public class StageTimings {
        [DataMember(Name="speechMs")] public int SpeechMs;
        [DataMember(Name="rewriteMs")] public int RewriteMs;
        [DataMember(Name="totalMs")] public int TotalMs;
    }
    [DataContract] public class StreamEvent : DictationResponse {
        [DataMember(Name="type")] public string Type;
        [DataMember(Name="stage")] public string Stage;
        [DataMember(Name="delta")] public string Delta;
        [DataMember(Name="message")] public string Message;
        [DataMember(Name="code")] public string Code;
    }
    [DataContract] public class BackendHealth {
        [DataMember(Name="status")] public string Status;
        [DataMember(Name="outputLanguage")] public string OutputLanguage;
    }
    public enum ProbeState { Offline, Ready, Unrecognized }
    public static class BackendConnector {
        public static bool IsLocal(string endpoint) {
            Uri uri; return Uri.TryCreate(endpoint, UriKind.Absolute, out uri) && (uri.Host == "localhost" || uri.Host == "127.0.0.1" || uri.Host == "[::1]" || uri.Host == "::1");
        }
        public static string[] Candidates(string endpoint) {
            var uri = new Uri(endpoint);
            if (uri.Scheme == "http" && uri.Host == "localhost") return new string[] { "http://127.0.0.1:" + uri.Port, "http://[::1]:" + uri.Port, endpoint.TrimEnd('/') };
            return new string[] { endpoint.TrimEnd('/') };
        }
        static async Task<string> ProbeCandidates(string[] candidates, Func<string, Task<ProbeState>> probe, CancellationToken cancellation) {
            foreach (var candidate in candidates) {
                cancellation.ThrowIfCancellationRequested(); var state = await probe(candidate);
                if (state == ProbeState.Ready) return candidate;
                if (state == ProbeState.Unrecognized) throw new InvalidOperationException("Another service is using the saved connection. Reconnect with the PESUDA.AI setup command.");
            }
            return null;
        }
        public static async Task<string> EnsureAsync(string endpoint, Func<string, Task<ProbeState>> probe, Action launch, CancellationToken cancellation, int attempts = 12, int delayMs = 250) {
            if (!LocalSettings.ValidEndpoint(endpoint)) throw new InvalidOperationException("Reconnect PESUDA.AI with the setup command.");
            var candidates = Candidates(endpoint); string ready = await ProbeCandidates(candidates, probe, cancellation);
            if (ready != null) return ready;
            if (!IsLocal(endpoint) || new Uri(endpoint).Scheme != "http") throw new InvalidOperationException("The connected server is unavailable. Check its connection and try again.");
            cancellation.ThrowIfCancellationRequested(); launch();
            for (int i = 0; i < attempts; i++) {
                await Task.Delay(delayMs, cancellation); ready = await ProbeCandidates(candidates, probe, cancellation);
                if (ready != null) return ready;
            }
            throw new InvalidOperationException("The local backend could not start. Run the PESUDA.AI setup command to reconnect.");
        }
        public static async Task<ProbeState> Probe(string endpoint, CancellationToken cancellation) {
            using (var budget = CancellationTokenSource.CreateLinkedTokenSource(cancellation))
            using (var handler = new HttpClientHandler { AllowAutoRedirect = false, UseProxy = !IsLocal(endpoint) })
            using (var client = new HttpClient(handler)) {
                budget.CancelAfter(1200); client.MaxResponseContentBufferSize = 4096;
                try {
                    using (var response = await client.GetAsync(endpoint + "/health", budget.Token)) {
                        if (!response.IsSuccessStatusCode) return ProbeState.Unrecognized;
                        var data = await response.Content.ReadAsByteArrayAsync();
                        var health = Json.Decode<BackendHealth>(data);
                        return health.Status == "ok" && health.OutputLanguage == "en" ? ProbeState.Ready : ProbeState.Unrecognized;
                    }
                } catch (OperationCanceledException) { cancellation.ThrowIfCancellationRequested(); return ProbeState.Offline; }
                catch (HttpRequestException) { return ProbeState.Offline; }
                catch { return ProbeState.Unrecognized; }
            }
        }
        public static void LaunchLocal(string backendDirectory) {
            if (!File.Exists(Path.Combine(backendDirectory, ".env")) || !File.Exists(Path.Combine(backendDirectory, "src", "main.mjs"))) throw new InvalidOperationException("Local backend setup is missing. Run the PESUDA.AI setup command first.");
            var start = new ProcessStartInfo {
                FileName = Path.Combine(Environment.GetFolderPath(Environment.SpecialFolder.System), "cmd.exe"),
                Arguments = "/d /c node.exe --env-file=.env src/main.mjs >NUL 2>NUL",
                WorkingDirectory = backendDirectory, UseShellExecute = false, CreateNoWindow = true, WindowStyle = ProcessWindowStyle.Hidden,
                RedirectStandardOutput = true, RedirectStandardError = true
            };
            foreach (string name in new string[] { "AUTH_SECRET", "OPENAI_API_KEY", "GROQ_API_KEY", "STT_PROVIDER", "HOST", "PORT", "WEB_ORIGIN", "STT_MODEL", "STT_LANGUAGES", "CLEANUP_MODEL", "REWRITE_EFFORT", "REWRITE_SERVICE_TIER", "DEMO_MODE" }) start.EnvironmentVariables.Remove(name);
            // The hidden backend reads its own .env. No provider key or server secret enters the UI.
            using (var process = Process.Start(start)) { if (process == null) throw new InvalidOperationException("Could not start the local backend. Check that Node.js is installed."); }
        }
    }
    public class DictationForm : Form {
        readonly TextBox endpoint = new TextBox(), token = new TextBox();
        readonly TextBox preview = new ModernEditor();
        readonly Label status = new Label(), targetLabel = new Label(), resultTitle = new Label();
        readonly CheckBox consent = new CheckBox();
        readonly ComboBox style = new ComboBox();
        readonly Button record = new ModernButton(), insert = new ModernButton();
        readonly System.Windows.Forms.Timer timer = new System.Windows.Forms.Timer();
        readonly Stopwatch elapsed = new Stopwatch();
        readonly CancellationTokenSource lifetime = new CancellationTokenSource();
        AudioCapture capture;
        LiveDictationClient live;
        bool useLive = LivePreferences.Enabled;
        IntPtr target = IntPtr.Zero;
        uint targetPid;
        DateTime targetTime;
        AutomationElement targetField;
        bool busy, recording, hotkeyReady;
        bool floatingMode, exiting, connectionStarted;
        public event Action<string> PhaseChanged;
        public event Action<string> StatusChanged;
        string original = "";
        string refreshToken = "";
        readonly Color green;
        readonly UiPalette palette;
        readonly Label totalMetric = new Label(), speechMetric = new Label(), englishMetric = new Label();
        readonly Label emptyHint = new Label(), phase = new Label();
        readonly AssistantOrb assistant = new AssistantOrb();
        readonly Button copy = new ModernButton();
        readonly bool visualPreview;
        CloudLoopbackLogin cloudLogin;
        public DictationForm() : this(false, null) { }
        public DictationForm(bool previewOnly) : this(previewOnly, null) { }
        public DictationForm(bool previewOnly, bool? lightOverride) {
            visualPreview = previewOnly; palette = new UiPalette(lightOverride); green = palette.Accent;
            Text = "PESUDA.AI"; ShowIcon = true; Icon = FloatingButton.MakeTrayIcon(); ClientSize = new Size(400, 502); MinimumSize = new Size(384, 500);
            AutoScaleDimensions = new SizeF(96, 96); AutoScaleMode = AutoScaleMode.Dpi; KeyPreview = true; StartPosition = FormStartPosition.CenterScreen;
            BackColor = palette.Background; ForeColor = palette.Text; Font = new Font("Segoe UI", 10);
            var settings = LocalSettings.Load(); endpoint.Text = settings.Endpoint; token.Text = settings.Token;
            token.UseSystemPasswordChar = true; token.MaxLength = 2048;
            refreshToken = settings.RefreshToken ?? ""; consent.Checked = !visualPreview && CloudAuth.Enabled ? CloudAuth.Load().Consented : settings.CloudConsent;
            style.Items.AddRange(new object[] { "Clean English", "Faithful English", "Professional English" }); style.SelectedIndex = 0;

            var root = new TableLayoutPanel { Dock = DockStyle.Fill, Padding = new Padding(20, 16, 20, 12), ColumnCount = 1, RowCount = 7, BackColor = BackColor };
            root.ColumnStyles.Add(new ColumnStyle(SizeType.Percent, 100));
            root.RowStyles.Add(new RowStyle(SizeType.Absolute, 36)); root.RowStyles.Add(new RowStyle(SizeType.Absolute, 72)); root.RowStyles.Add(new RowStyle(SizeType.Absolute, 58));
            root.RowStyles.Add(new RowStyle(SizeType.Percent, 100)); root.RowStyles.Add(new RowStyle(SizeType.Absolute, 50));
            root.RowStyles.Add(new RowStyle(SizeType.Absolute, 30)); root.RowStyles.Add(new RowStyle(SizeType.Absolute, 26));
            Controls.Add(root);
            var header = new Panel { Dock = DockStyle.Fill, Margin = Padding.Empty };
            assistant.Dock = DockStyle.Fill; assistant.Margin = Padding.Empty; assistant.BackColor = palette.Background; assistant.LightTheme = palette.Light; root.Controls.Add(assistant, 0, 1);
            header.Controls.Add(new BrandWordmark { Size = new Size(198, 32), Location = new Point(0, 0), ForeColor = palette.Text, AiColor = palette.Accent, AccessibleName = "PESUDA.AI", AccessibleRole = AccessibleRole.StaticText });
            var badge = new SurfacePanel { Dock = DockStyle.Fill, BackColor = palette.Card, EdgeColor = palette.Border, Padding = new Padding(2), Margin = Padding.Empty };
            // A short badge fits the top row without expanding the compact header.
            var badgeHost = new Panel { Dock = DockStyle.Right, Width = 92, Padding = new Padding(0, 3, 0, 4) };
            phase.Text = "Ready"; phase.TextAlign = ContentAlignment.MiddleCenter; phase.ForeColor = palette.Purple;
            phase.BackColor = Color.Transparent; phase.Font = new Font("Segoe UI", 8, FontStyle.Regular); phase.Dock = DockStyle.Fill; badge.Controls.Add(phase); badgeHost.Controls.Add(badge); header.Controls.Add(badgeHost); root.Controls.Add(header, 0, 0);

            var recordingRow = new TableLayoutPanel { Dock = DockStyle.Fill, ColumnCount = 2, Margin = Padding.Empty };
            recordingRow.ColumnStyles.Add(new ColumnStyle(SizeType.Percent, 100)); recordingRow.ColumnStyles.Add(new ColumnStyle(SizeType.Absolute, 104));
            ButtonStyle(record, true); record.Text = "Start recording"; ((ModernButton)record).MicIcon = true; record.Dock = DockStyle.Fill; record.Margin = new Padding(0, 3, 14, 12);
            record.Click += async delegate { if (!visualPreview && CloudAuth.Enabled && !CloudAuth.SignedIn) await BeginGoogle(); else if (recording) await StopAndTranscribe(); else StartRecording(); }; recordingRow.Controls.Add(record, 0, 0);
            recordingRow.Controls.Add(new Label { Text = "Ctrl + Alt + Space\nFrom any text field", TextAlign = ContentAlignment.MiddleLeft, Dock = DockStyle.Fill, ForeColor = palette.Muted, Font = new Font("Segoe UI", 8), Margin = new Padding(0, 0, 0, 10) }, 1, 0); root.Controls.Add(recordingRow, 0, 2);

            var card = new SurfacePanel { AccentEdge = true, Dock = DockStyle.Fill, BackColor = palette.Card, EdgeColor = palette.Border, Padding = new Padding(16, 12, 16, 10), Margin = Padding.Empty };
            var resultLayout = new TableLayoutPanel { Dock = DockStyle.Fill, ColumnCount = 1, RowCount = 3, Margin = Padding.Empty };
            resultLayout.RowStyles.Add(new RowStyle(SizeType.Absolute, 31)); resultLayout.RowStyles.Add(new RowStyle(SizeType.Percent, 100)); resultLayout.RowStyles.Add(new RowStyle(SizeType.Absolute, 21));
            var resultHeader = new Panel { Dock = DockStyle.Fill, Margin = Padding.Empty };
            resultTitle.Text="Your English";resultTitle.Dock=DockStyle.Fill;resultTitle.ForeColor=palette.Purple;resultTitle.Font=new Font("Segoe UI",9,FontStyle.Bold);resultHeader.Controls.Add(resultTitle);
            resultHeader.Controls.Add(new Label { Text = "EDITABLE PREVIEW", Dock = DockStyle.Right, Width = 112, TextAlign = ContentAlignment.TopRight, ForeColor = palette.Muted, Font = new Font("Segoe UI", 7) });
            resultLayout.Controls.Add(resultHeader, 0, 0);
            var editor = new Panel { Dock = DockStyle.Fill, Margin = Padding.Empty };
            preview.Multiline = true; preview.ScrollBars = ScrollBars.Vertical; preview.MaxLength = 24000; preview.Font = new Font("Segoe UI", 12);
            preview.BorderStyle = BorderStyle.None; preview.BackColor = card.BackColor; preview.ForeColor = ForeColor; preview.Dock = DockStyle.Fill; editor.Controls.Add(preview);
            emptyHint.Text = "A clear space for your words.\n\nSpeak naturally, then review\nand edit your English here.";
            emptyHint.Font = new Font("Segoe UI", 10); emptyHint.ForeColor = palette.Muted; emptyHint.Dock = DockStyle.Fill; emptyHint.TextAlign = ContentAlignment.MiddleCenter;
            emptyHint.Click += delegate { preview.Focus(); }; editor.Controls.Add(emptyHint); emptyHint.BringToFront();
            preview.TextChanged += delegate { emptyHint.Visible = preview.TextLength == 0; UpdateActions(); }; resultLayout.Controls.Add(editor, 0, 1);
            targetLabel.Text = "Review, edit, make it yours."; targetLabel.Dock = DockStyle.Fill; targetLabel.Font = new Font("Segoe UI", 8); targetLabel.ForeColor = palette.Muted; targetLabel.AutoEllipsis = true; resultLayout.Controls.Add(targetLabel, 0, 2);
            card.Controls.Add(resultLayout); root.Controls.Add(card, 0, 3);

            var actions = new TableLayoutPanel { Dock = DockStyle.Fill, ColumnCount = 2, Margin = new Padding(0, 10, 0, 0) };
            actions.ColumnStyles.Add(new ColumnStyle(SizeType.Percent, 50)); actions.ColumnStyles.Add(new ColumnStyle(SizeType.Percent, 50));
            ButtonStyle(copy, false); copy.Text = "Copy text"; ((ModernButton)copy).CopyIcon = true; copy.Dock = DockStyle.Fill; copy.Margin = new Padding(0, 0, 5, 0);
            copy.Click += delegate { if (busy || recording) return; try { if (preview.TextLength > 0) { Clipboard.SetText(preview.Text); SetStatus("Copied. Paste into your app."); } } catch { SetStatus("Clipboard busy. Select and copy the text manually."); } }; actions.Controls.Add(copy, 0, 0);
            ButtonStyle(insert, true); insert.Text = "Paste to app"; insert.Dock = DockStyle.Fill; insert.Margin = new Padding(5, 0, 0, 0); insert.Click += async delegate { await InsertText(); }; actions.Controls.Add(insert, 1, 0); root.Controls.Add(actions, 0, 4);

            var metrics = new TableLayoutPanel { Dock = DockStyle.Fill, ColumnCount = 3, Margin = new Padding(0, 7, 0, 0) };
            for (int i = 0; i < 3; i++) metrics.ColumnStyles.Add(new ColumnStyle(SizeType.Percent, 33.333f));
            AddMetric(metrics, 0, "Total", totalMetric); AddMetric(metrics, 1, "Speech", speechMetric); AddMetric(metrics, 2, "English", englishMetric); root.Controls.Add(metrics, 0, 5);
            status.Text = "Ready when you are."; status.Dock = DockStyle.Fill; status.TextAlign = ContentAlignment.MiddleLeft; status.Font = new Font("Segoe UI", 8); status.ForeColor = palette.Muted; status.AutoEllipsis = true; root.Controls.Add(status, 0, 6);
            var tips = new ToolTip(); tips.SetToolTip(status, "Processing status"); status.TextChanged += delegate { tips.SetToolTip(status, status.Text); };
            phase.Cursor=Cursors.Hand;tips.SetToolTip(phase,"Account options");phase.Click+=delegate{if(!busy&&!recording)ShowConnection();};
            UpdateActions();
            if (!visualPreview) Shown += async delegate { await ConnectAtStartup(); };
            timer.Interval = 40;
            timer.Tick += async delegate { if (recording) { try { capture.Poll(); SetStatus("Listening  " + (int)elapsed.Elapsed.TotalSeconds + " / 60 seconds" + (live!=null&&!live.IsReady?" · connecting to cloud":"")); if (elapsed.Elapsed.TotalSeconds >= 60) await StopAndTranscribe(); } catch(Exception e) { CancelRecording(); SetStatus(e is InvalidOperationException?e.Message:"Recording failed. Check your microphone."); } } };
            KeyDown += delegate(object sender, KeyEventArgs e) { if (e.Control && e.Shift && e.KeyCode == Keys.Oemcomma && !busy && !recording) { e.SuppressKeyPress = true; ShowConnection(); } };
            FormClosing += delegate(object sender, FormClosingEventArgs e) {
                if (floatingMode && !exiting && e.CloseReason == CloseReason.UserClosing) {
                    e.Cancel = true;
                    if (recording || live!=null) { CancelRecording(); SetStatus("Recording cancelled. Open PESUDA.AI to try again."); }
                    Hide(); return;
                }
                if(cloudLogin!=null)cloudLogin.Dispose();lifetime.Cancel(); CancelRecording(); if (!visualPreview) Native.UnregisterHotKey(Handle, 1); original = ""; preview.Clear(); tips.Dispose(); lifetime.Dispose();
            };
            if (!visualPreview) Resize += delegate { if (floatingMode && WindowState == FormWindowState.Minimized) Hide(); };
        }
        public void EnableFloating() { floatingMode = true; }
        public bool IsRecording { get { return recording; } }
        public async Task StopFloatingRecording() { if (recording) await StopAndTranscribe(); }
        public void OpenPanel() { if (IsDisposed) return; Show(); WindowState = FormWindowState.Normal; Activate(); }
        public void ExitFloating() { exiting = true; Close(); }
        public async Task ConnectAtStartup() {
            if (connectionStarted || visualPreview) return; connectionStarted = true;
            if(CloudAuth.Enabled) { if(Entry.RequestGoogle&&!CloudAuth.SignedIn){Entry.RequestGoogle=false;OpenPanel();await BeginGoogle();}else await FinishGoogle();return; }
            busy = true; record.Enabled = false; SetPhase("CONNECTING"); SetStatus("Connecting to your local backend...");
            bool connected = false;
            try { await EnsureBackendReady(); connected = true; SetStatus("Connected. Ready when you are."); }
            catch (OperationCanceledException) { if (!IsDisposed) SetStatus("Connection timed out. Use Start recording to retry."); }
            catch (Exception e) { if (!IsDisposed) SetStatus(e is InvalidOperationException ? e.Message : "Could not connect. Use Start recording to retry."); }
            finally { busy = false; if (!IsDisposed) { record.Enabled = true; SetPhase(connected ? "READY" : "OFFLINE"); UpdateActions(); } }
        }
        void ButtonStyle(Button button, bool primary) {
            var modern = (ModernButton)button; modern.Primary = primary; modern.BorderColor = palette.Border;
            modern.DisabledInk = palette.Muted; button.BackColor = primary ? green : palette.Secondary;
            button.ForeColor = primary ? palette.PrimaryInk : palette.Text;
            button.Font = new Font("Segoe UI", 9, FontStyle.Bold); button.Cursor = Cursors.Hand;
            button.FlatStyle = FlatStyle.Flat; button.FlatAppearance.BorderSize = 0;
        }
        void AddMetric(TableLayoutPanel parent, int column, string caption, Label value) {
            var panel = new Panel { Dock = DockStyle.Fill, Margin = Padding.Empty };
            panel.Controls.Add(new Label { Text = caption, Font = new Font("Segoe UI", 8), ForeColor = palette.Muted, Location = new Point(0, 7), AutoSize = true });
            value.Text = "--"; value.Font = new Font("Segoe UI", 9, FontStyle.Bold); value.Location = new Point(51, 5); value.AutoSize = true; panel.Controls.Add(value); parent.Controls.Add(panel, column, 0);
        }
        void UpdateActions() {
            copy.Enabled = !busy && !recording && !String.IsNullOrWhiteSpace(preview.Text);
            insert.Enabled = copy.Enabled;
            if(!visualPreview && !busy && !recording) { bool needsSignIn=CloudAuth.Enabled && !CloudAuth.SignedIn;record.Text=needsSignIn?"Continue with Google":"Start recording";((ModernButton)record).MicIcon=!needsSignIn;record.Invalidate(); }
        }
        void SetPhase(string text) { phase.Text = text.Substring(0, 1) + text.Substring(1).ToLowerInvariant(); phase.ForeColor = recording ? palette.RecordingInk : palette.Purple; assistant.Listening = recording; assistant.Invalidate(); if (PhaseChanged != null) PhaseChanged(text); }
        async Task BeginGoogle() {
            if(busy||recording)return;
            if(cloudLogin!=null)cloudLogin.Dispose();
            var login=new CloudLoopbackLogin();cloudLogin=login;
            try {
                login.Start();string address=CloudAuth.Begin();consent.Checked=false;
                Process.Start(new ProcessStartInfo(address){UseShellExecute=true});SetPhase("SIGN IN");SetStatus("Choose your Google account in the browser. Waiting for sign-in...");UpdateActions();
                string callback=await login.Receive(link=>{try{CloudAuth.ValidateCallback(link,CloudAuth.Load(),DateTime.UtcNow.Ticks);return true;}catch{return false;}},lifetime.Token);
                if(cloudLogin!=login)return;
                CloudAuth.StageCallback(callback);await FinishGoogle();
            } catch(OperationCanceledException) { if(!IsDisposed&&cloudLogin==login)SetStatus("Google sign-in timed out. Click Continue with Google to retry."); }
            catch(InvalidOperationException e) { if(!IsDisposed&&cloudLogin==login)SetStatus(e.Message); }
            catch { if(!IsDisposed&&cloudLogin==login)SetStatus("Could not open Google sign-in. Please try again."); }
            finally { login.Dispose();if(cloudLogin==login)cloudLogin=null; }
        }
        async Task FinishGoogle() {
            if(busy||recording)return;
            busy=true;record.Enabled=false;SetPhase("CONNECTING");
            try { using(var client=new HttpClient(new HttpClientHandler{AllowAutoRedirect=false})) { client.Timeout=TimeSpan.FromSeconds(25); await CloudAuth.CompletePending(client,lifetime.Token);consent.Checked=CloudAuth.Load().Consented; if(CloudAuth.SignedIn) { await CloudAuth.Access(client,lifetime.Token); SetPhase("READY");SetStatus("Connected to PESUDA.AI cloud. Ready to record.");OpenPanel(); } else { SetPhase("SIGN IN");SetStatus("Continue with Google. No API key is needed on this PC."); OpenPanel(); } } }
            catch(InvalidOperationException e) { if(!IsDisposed)SetStatus(e.Message); }
            catch { if(!IsDisposed)SetStatus("Cloud sign-in could not complete. Please try again."); }
            finally { busy=false;if(!IsDisposed){record.Enabled=true;UpdateActions();} }
        }
        void ShowCloudConnection() {
            using(var dialog=new Form{Text="PESUDA.AI account",ClientSize=new Size(360,250),StartPosition=FormStartPosition.CenterParent,FormBorderStyle=FormBorderStyle.FixedDialog,MaximizeBox=false,MinimizeBox=false,Font=Font}) {
                var layout=new FlowLayoutPanel{Dock=DockStyle.Fill,Padding=new Padding(16),FlowDirection=FlowDirection.TopDown,WrapContents=false};dialog.Controls.Add(layout);
                layout.Controls.Add(new Label{Text=CloudAuth.SignedIn?"Signed in to PESUDA.AI cloud":"Use your Google account",AutoSize=true});
                var liveOption=new CheckBox{Text="Live transcription while speaking",Width=320,Height=25,Checked=useLive};layout.Controls.Add(liveOption);
                layout.Controls.Add(new Label{Text="Live speech: $0.017/min; English rewrite extra.\nTurn off to use recorded speech.",Width=320,Height=34});
                liveOption.CheckedChanged+=delegate{useLive=liveOption.Checked;LivePreferences.Enabled=useLive;};
                var google=new Button{Text="Continue with Google",Width=320,Height=36};layout.Controls.Add(google);google.Click+=async delegate{dialog.Close();await BeginGoogle();};
                var forget=new Button{Text="Disconnect this PC",Width=320,Height=32};layout.Controls.Add(forget);forget.Click+=delegate{CloudAuth.Forget();preview.Clear();dialog.Close();UpdateActions();SetPhase("SIGN IN");SetStatus("Disconnected on this PC.");};
                var local=new Button{Text="Local backend settings (advanced)",Width=320,Height=30};layout.Controls.Add(local);local.Click+=delegate{CloudAuth.SetEnabled(false);dialog.Close();UpdateActions();ShowConnection();};dialog.ShowDialog(this);
            }
        }
        void ShowConnection() {
            if(!visualPreview&&CloudAuth.Enabled){ShowCloudConnection();return;}
            using (var dialog = new Form { Text = "Connection setup", ClientSize = new Size(480, 315), StartPosition = FormStartPosition.CenterParent, FormBorderStyle = FormBorderStyle.FixedDialog, MaximizeBox = false, MinimizeBox = false, Font = Font }) {
                var layout = new FlowLayoutPanel { Dock = DockStyle.Fill, Padding = new Padding(20), FlowDirection = FlowDirection.TopDown, WrapContents = false };
                dialog.Controls.Add(layout);
                var cloud=new Button{Text="Use Google sign-in and cloud voice",Width=430,Height=34};layout.Controls.Add(cloud);cloud.Click+=async delegate{CloudAuth.SetEnabled(true);dialog.Close();UpdateActions();await BeginGoogle();};
                layout.Controls.Add(new Label { Text = "Server URL", Width = 430 }); endpoint.Width = 430; layout.Controls.Add(endpoint);
                layout.Controls.Add(new Label { Text = "Session token", Width = 430 }); token.Width = 430; layout.Controls.Add(token);
                var save = new Button { Text = "Save connection", Width = 430, Height = 34 }; layout.Controls.Add(save);
                save.Click += delegate { try { ValidateSettings(); var previous = LocalSettings.Load(); if (previous.Endpoint.TrimEnd('/') != endpoint.Text.Trim().TrimEnd('/') || previous.Token != token.Text.Trim()) { refreshToken = ""; consent.Checked = false; } SaveConnection(); dialog.Close(); SetStatus("Connection saved securely."); } catch (Exception e) { MessageBox.Show(dialog, e.Message, "Connection"); } };
                var forget = new Button { Text = "Forget connection and cloud consent", Width = 430, Height = 34 }; layout.Controls.Add(forget);
                forget.Click += delegate { try { LocalSettings.Delete(); token.Clear(); refreshToken = ""; consent.Checked = false; dialog.Close(); SetStatus("Saved connection removed."); } catch { MessageBox.Show(dialog, "Could not remove the saved connection."); } };
                dialog.ShowDialog(this); layout.Controls.Remove(endpoint); layout.Controls.Remove(token);
            }
        }
        void SaveConnection() {
            new LocalSettings { Endpoint = endpoint.Text.Trim().TrimEnd('/'), Token = token.Text.Trim(), RefreshToken = refreshToken, CloudConsent = consent.Checked }.Save();
            if(!visualPreview&&CloudAuth.Enabled){var cloud=CloudAuth.Load();cloud.Consented=consent.Checked;CloudAuth.Save(cloud);}
        }
        async Task EnsureBackendReady() {
            using (var budget = CancellationTokenSource.CreateLinkedTokenSource(lifetime.Token)) {
                budget.CancelAfter(TimeSpan.FromSeconds(15));
                string directory = Path.GetFullPath(Path.Combine(AppDomain.CurrentDomain.BaseDirectory, "..", "backend"));
                string current = endpoint.Text.Trim().TrimEnd('/');
                string ready = await BackendConnector.EnsureAsync(current, address => BackendConnector.Probe(address, budget.Token), () => BackendConnector.LaunchLocal(directory), budget.Token);
                if (IsDisposed) throw new OperationCanceledException();
                if (ready != current) { endpoint.Text = ready; SaveConnection(); }
            }
        }
        protected override void OnHandleCreated(EventArgs e) {
            base.OnHandleCreated(e);
            if (visualPreview) return;
            hotkeyReady = Native.RegisterHotKey(Handle, 1, 0x4003, 0x20);
            if (!hotkeyReady) SetStatus("Ctrl+Alt+Space is already in use. Close the conflicting app and restart PESUDA.AI, or use Record and Copy.");
        }
        protected override void WndProc(ref Message m) {
            if ((uint)m.Msg == AppMessages.BeginSignIn) { OpenPanel(); BeginGoogleFromMessage(); return; }
            if ((uint)m.Msg == AppMessages.AuthReady) { OpenPanel(); FinishGoogleFromMessage(); return; }
            if ((uint)m.Msg == AppMessages.Open) { OpenPanel(); return; }
            if ((uint)m.Msg == AppMessages.ExitForUpdate) { if (!busy && !recording) ExitFloating(); return; }
            if (m.Msg == 0x0312 && m.WParam.ToInt32() == 1) {
                if (busy) return;
                if (recording) { StopFromShortcut(); return; }
                IntPtr candidate = Native.GetForegroundWindow(); uint pid; Native.GetWindowThreadProcessId(candidate, out pid);
                if (candidate != IntPtr.Zero && pid != Process.GetCurrentProcess().Id) {
                    target = candidate; targetPid = pid; targetTime = DateTime.UtcNow; targetField = null;
                    try {
                        var focused = AutomationElement.FocusedElement;
                        if (focused != null && focused.Current.IsPassword) { SetStatus("Voice disabled in protected fields."); target = IntPtr.Zero; Show(); Activate(); return; }
                        // Browser accessibility elements can live in a renderer process.
                        if (focused != null && focused.Current.HasKeyboardFocus && Native.GetForegroundWindow() == candidate) targetField = focused;
                    } catch { targetField = null; }
                    var title = new StringBuilder(128); Native.GetWindowText(candidate, title, title.Capacity);
                    targetLabel.Text = "Target: " + title.ToString();
                } else { target = IntPtr.Zero; targetField = null; targetLabel.Text = "No external field captured. Use Copy after recording."; }
                if (!floatingMode || Visible) { Show(); WindowState = FormWindowState.Normal; Activate(); }
                StartRecording(); return;
            }
            base.WndProc(ref m);
        }
        async void BeginGoogleFromMessage() { await BeginGoogle(); }
        async void FinishGoogleFromMessage() { await FinishGoogle(); }
        async void StopFromShortcut() { await StopAndTranscribe(); }
        void SetStatus(string value) { if (!IsDisposed) { status.Text = value; if (StatusChanged != null) StatusChanged(value); } }
        void ValidateSettings() {
            if(!visualPreview&&CloudAuth.Enabled){if(!CloudAuth.SignedIn)throw new InvalidOperationException("Continue with Google first.");return;}
            if (!LocalSettings.ValidEndpoint(endpoint.Text.Trim())) throw new InvalidOperationException("Enter an HTTPS server URL, or localhost HTTP for development.");
            if (String.IsNullOrWhiteSpace(token.Text) || token.Text.Length > 2048) throw new InvalidOperationException("Add a fresh session token.");
        }
        async void StartRecording() {
            if (busy || recording) return;
            LiveDictationClient starting=null;
            try {
                ValidateSettings();
                if (!consent.Checked) {
                    if (floatingMode && !Visible) OpenPanel();
                    if (MessageBox.Show(this, "Your recordings are sent through your connected server to the configured speech provider, OpenAI or Groq. OpenAI rewrites the transcript into English. Review the result before pasting. PESUDA.AI does not keep transcript history.\n\nAllow cloud processing?", "Before your first recording", MessageBoxButtons.OKCancel, MessageBoxIcon.Information) != DialogResult.OK) return;
                    consent.Checked = true; SaveConnection();
                }
                preview.Clear(); original = ""; totalMetric.Text = speechMetric.Text = englishMetric.Text = "--";
                if(CloudAuth.Enabled && useLive && !visualPreview) {
                    var request=new LiveDictationClient(lifetime.Token);live=request;starting=request;
                    request.Progress=item=>{if(IsDisposed)return;try{BeginInvoke((Action)delegate{if(IsDisposed||live!=request)return;if(item.Type=="transcript"&&recording){resultTitle.Text="Live transcript";preview.Text=item.Text??"";}else if(item.Type=="status"&&item.Stage=="writing"){resultTitle.Text="Your English";preview.Clear();SetPhase("ENGLISH");SetStatus("Writing natural English...");}else if(item.Type=="delta"){if(preview.TextLength+(item.Delta??"").Length<=24000)preview.AppendText(item.Delta??"");}});}catch(InvalidOperationException){}};
                    capture=new AudioCapture(24000,false);capture.AudioAvailable=request.AddAudio;resultTitle.Text="Live transcript";preview.ReadOnly=true;
                    BeginCaptureUi("Listening · connecting to cloud...");
                    using(var client=new HttpClient(new HttpClientHandler{AllowAutoRedirect=false})){client.Timeout=TimeSpan.FromSeconds(25);string access=await CloudAuth.Access(client,request.Token);await request.Connect(access,new string[]{"clean","verbatim","professional"}[style.SelectedIndex]);}
                    if(!IsDisposed&&live==request&&recording)SetStatus("Listening live...");
                    return;
                } else capture = new AudioCapture();
                BeginCaptureUi("Listening...");
            } catch (Exception e) { if(starting!=null&&live!=starting){starting.Dispose();return;}busy=false;if(IsDisposed)return;record.Enabled=true;CancelRecording();SetStatus(e is InvalidOperationException?e.Message:"Live speech could not connect. Turn off Live transcription in account settings to use recorded speech."); }
        }
        void BeginCaptureUi(string message){capture.Start();busy=false;record.Enabled=true;recording=true;elapsed.Restart();timer.Start();record.Text="Stop recording";record.BackColor=Color.FromArgb(142,58,57);record.ForeColor=Color.White;SetPhase("LISTENING");UpdateActions();SetStatus(message);}
        void CancelRecording() {
            timer.Stop(); elapsed.Stop(); recording = false;
            if (capture != null) { capture.Dispose(); capture = null; }
            if(live!=null){live.Dispose();live=null;preview.Clear();original="";busy=false;record.Enabled=true;}resultTitle.Text="Your English";preview.ReadOnly=false;
            record.Text = "Start recording"; record.BackColor = green; record.ForeColor = palette.PrimaryInk; SetPhase("READY"); UpdateActions();
        }
        async Task RenewSessionIfNeeded(HttpClient client) {
            long now = (long)(DateTime.UtcNow - new DateTime(1970, 1, 1, 0, 0, 0, DateTimeKind.Utc)).TotalSeconds;
            if (!SessionClock.NeedsRenewal(token.Text.Trim(), now) || String.IsNullOrEmpty(refreshToken)) return;
            if (LocalSettings.Load().Endpoint.TrimEnd('/') != endpoint.Text.Trim().TrimEnd('/')) throw new InvalidOperationException("Save the changed server connection before recording.");
            SetStatus("Renewing session automatically...");
            using (var request = new HttpRequestMessage(HttpMethod.Post, endpoint.Text.Trim().TrimEnd('/') + "/v1/session/refresh")) {
                request.Headers.Authorization = new System.Net.Http.Headers.AuthenticationHeaderValue("Bearer", refreshToken);
                request.Content = new StringContent("{}", Encoding.UTF8, "application/json");
                using (var response = await client.SendAsync(request, lifetime.Token)) {
                    var data = await response.Content.ReadAsByteArrayAsync();
                    if (data.Length > 8192) throw new InvalidOperationException("Session response too large.");
                    var session = Json.Decode<SessionResponse>(data);
                    if (!response.IsSuccessStatusCode || String.IsNullOrEmpty(session.AccessToken)) throw new InvalidOperationException(session.Error ?? "Automatic renewal failed. Reconnect with the local setup command.");
                    if (IsDisposed) throw new OperationCanceledException();
                    token.Text = session.AccessToken;
                    new LocalSettings { Endpoint = endpoint.Text.Trim().TrimEnd('/'), Token = session.AccessToken, RefreshToken = refreshToken, CloudConsent = consent.Checked }.Save();
                }
            }
        }
        async Task StopAndTranscribe() {
            if (!recording || busy) return;
            if(live!=null){await StopLiveRecording();return;}
            recording = false; timer.Stop(); elapsed.Stop(); busy = true; record.Enabled = false; insert.Enabled = false;
            byte[] audio = null; bool responseComplete = false;
            preview.ReadOnly = true; UpdateActions(); SetPhase("PROCESSING");
            try {
                audio = capture.Stop(); capture.Dispose(); capture = null;
                if (audio.Length < 3244) throw new InvalidOperationException("Recording too short. Please try again.");
                string selected = new string[] { "clean", "verbatim", "professional" }[style.SelectedIndex];
                SetStatus("Transcribing and converting to grammatical English...");
                bool cloudRequest = CloudAuth.Enabled;
                if(!cloudRequest) await EnsureBackendReady();
                using (var handler = new HttpClientHandler { AllowAutoRedirect = false, UseProxy = cloudRequest || !BackendConnector.IsLocal(endpoint.Text.Trim()) })
                using (var client = new HttpClient(handler)) {
                    client.Timeout = TimeSpan.FromSeconds(110);
                    client.MaxResponseContentBufferSize = 262144;
                    string access;
                    if(cloudRequest) { access=await CloudAuth.Access(client,lifetime.Token);client.DefaultRequestHeaders.Add("apikey",CloudAuth.PublicKey); }
                    else { await RenewSessionIfNeeded(client);access=token.Text.Trim(); }
                    client.DefaultRequestHeaders.Authorization = new System.Net.Http.Headers.AuthenticationHeaderValue("Bearer", access);
                    client.DefaultRequestHeaders.Accept.Add(new System.Net.Http.Headers.MediaTypeWithQualityHeaderValue("application/x-ndjson"));
                    var bytes = Json.Encode(new DictationRequest { Audio = Convert.ToBase64String(audio), Style = selected });
                    using (var content = new ByteArrayContent(bytes)) {
                        content.Headers.ContentType = new System.Net.Http.Headers.MediaTypeHeaderValue("application/json");
                        using (var budget = CancellationTokenSource.CreateLinkedTokenSource(lifetime.Token))
                        using (var request = new HttpRequestMessage(HttpMethod.Post, cloudRequest ? CloudAuth.Url+"/functions/v1/flowtype" : endpoint.Text.Trim().TrimEnd('/') + "/v1/dictations")) {
                          budget.CancelAfter(TimeSpan.FromSeconds(110)); request.Content = content;
                          using (var response = await client.SendAsync(request, HttpCompletionOption.ResponseHeadersRead, budget.Token))
                          using (budget.Token.Register(delegate { response.Dispose(); })) {
                            DictationResponse result = null;
                            if (response.IsSuccessStatusCode && response.Content.Headers.ContentType != null && response.Content.Headers.ContentType.MediaType == "application/x-ndjson") {
                                using (var input = await response.Content.ReadAsStreamAsync())
                                using (var reader = new StreamReader(input, Encoding.UTF8)) {
                                    int received = 0; string line;
                                    while ((line = await reader.ReadLineAsync()) != null) {
                                        budget.Token.ThrowIfCancellationRequested();
                                        received += line.Length;
                                        if (received > 4 * 1024 * 1024 || line.Length > 262144) throw new InvalidOperationException("Server stream too large.");
                                        if (line.Length == 0) continue;
                                        var item = Json.Decode<StreamEvent>(Encoding.UTF8.GetBytes(line));
                                        if (IsDisposed) return;
                                        if (item.Type == "status") { SetPhase(item.Stage == "transcribing" ? "SPEECH" : "ENGLISH"); SetStatus(item.Stage == "transcribing" ? "Recognizing speech..." : "Writing natural English..."); }
                                        else if (item.Type == "delta") {
                                            if (preview.TextLength + (item.Delta ?? "").Length > 24000) throw new InvalidOperationException("Preview too long.");
                                            preview.AppendText(item.Delta ?? ""); SetStatus("English preview is arriving... finish before inserting.");
                                        } else if (item.Type == "error") throw new InvalidOperationException(item.Error ?? item.Message ?? (item.Code=="no_speech"?"No speech detected. Try again.":"Cloud request failed. Please try again."));
                                        else if (item.Type == "complete") { result = item; break; }
                                    }
                                }
                                if (result == null) throw new InvalidOperationException("Response interrupted. Please record again.");
                            } else {
                                var data = await response.Content.ReadAsByteArrayAsync();
                                if (data.Length > 262144) throw new InvalidOperationException("Server response too large.");
                                if(cloudRequest&&response.StatusCode==HttpStatusCode.Unauthorized)CloudAuth.Forget();
                                result = Json.Decode<DictationResponse>(data);
                                if (!response.IsSuccessStatusCode) throw new InvalidOperationException(result.Error ?? "Request failed.");
                            }
                            if (IsDisposed) return;
                            original = result.Raw ?? ""; preview.Text = result.Text ?? "";
                            responseComplete = true;
                            if (result.Timings != null && !result.Demo) {
                                totalMetric.Text = (result.Timings.TotalMs / 1000.0).ToString("0.0") + "s";
                                speechMetric.Text = (result.Timings.SpeechMs / 1000.0).ToString("0.0") + "s";
                                englishMetric.Text = (result.Timings.RewriteMs / 1000.0).ToString("0.0") + "s";
                            }
                            SetStatus((result.Demo ? "DEMO: fixed sample. " : "Ready. Review your English, then copy or paste. ") + (result.Warning ?? ""));
                          }
                        }
                    }
                }
            } catch (OperationCanceledException) { SetStatus("Request cancelled or timed out. Please try again."); }
            catch (HttpRequestException) { SetStatus(CloudAuth.Enabled?"Cannot connect to cloud. Check your internet connection.":"Cannot connect. Start the PESUDA.AI backend and try again."); }
            catch (Exception e) { SetStatus(e is InvalidOperationException ? e.Message : "Could not process this recording."); }
            finally { if (audio != null) Array.Clear(audio, 0, audio.Length); if (capture != null) { capture.Dispose(); capture = null; } busy = false; if (!IsDisposed) { if (!responseComplete) { preview.Clear(); original = ""; } preview.ReadOnly = false; record.Enabled = true; record.Text = "Start recording"; record.BackColor = green; record.ForeColor = palette.PrimaryInk; SetPhase(responseComplete ? "READY" : "RETRY"); UpdateActions(); } }
        }
        async Task StopLiveRecording() {
            var afterStop=Stopwatch.StartNew();
            var request=live;bool complete=false;recording=false;timer.Stop();elapsed.Stop();busy=true;record.Enabled=false;preview.ReadOnly=true;preview.Clear();resultTitle.Text="Your English";SetPhase("PROCESSING");SetStatus("Finishing live speech...");UpdateActions();
            try{
                byte[] unused=capture.Stop();Array.Clear(unused,0,unused.Length);capture.Dispose();capture=null;
                var result=await request.Finish();if(IsDisposed||live!=request)return;
                original=result.Raw??"";preview.Text=result.Text??"";complete=true;
                if(result.Timings!=null){totalMetric.Text=afterStop.Elapsed.TotalSeconds.ToString("0.0")+"s";speechMetric.Text=(Math.Max(0,afterStop.Elapsed.TotalMilliseconds-result.Timings.RewriteMs)/1000.0).ToString("0.0")+"s";englishMetric.Text=(result.Timings.RewriteMs/1000.0).ToString("0.0")+"s";}
                SetStatus("Ready. Review your English, then copy or paste.");
            }catch(Exception e){if(!IsDisposed&&live==request)SetStatus(e is InvalidOperationException?e.Message:"Live recording was interrupted. Please try again.");}
            finally{FinishLiveUi(request,complete);}
        }
        void FinishLiveUi(LiveDictationClient request,bool complete){request.Dispose();if(live!=request)return;live=null;if(capture!=null){capture.Dispose();capture=null;}busy=false;if(!IsDisposed){if(!complete){preview.Clear();original="";}preview.ReadOnly=false;record.Enabled=true;record.Text="Start recording";record.BackColor=green;record.ForeColor=palette.PrimaryInk;SetPhase(complete?"READY":"RETRY");UpdateActions();}}
        async Task InsertText() {
            if (busy || recording || String.IsNullOrWhiteSpace(preview.Text)) return;
            if (target == IntPtr.Zero || targetField == null || DateTime.UtcNow - targetTime > TimeSpan.FromMinutes(5)) { SetStatus("Target missing, expired or inaccessible. Use Copy, or capture a field with the shortcut and record again."); return; }
            uint pid; Native.GetWindowThreadProcessId(target, out pid);
            if (!Native.IsWindow(target) || pid != targetPid) { SetStatus("The captured app has closed. Use Copy."); return; }
            string value = Native.InsertionText(preview.Text);
            if (value.Length > 24000) { SetStatus("Text is too long. Use Copy."); return; }
            Hide();
            try {
                if (!Native.SetForegroundWindow(target)) throw new InvalidOperationException("Windows blocked focus. Use Copy and paste into the intended field.");
                await Task.Delay(250);
                if (IsDisposed || Native.GetForegroundWindow() != target) throw new InvalidOperationException("Focus changed. Nothing was inserted.");
                var focused = AutomationElement.FocusedElement;
                object isPassword = focused == null ? null : focused.GetCurrentPropertyValue(AutomationElement.IsPasswordProperty, true);
                if (focused == null || !(isPassword is bool) || (bool)isPassword || !focused.Current.HasKeyboardFocus || !Automation.Compare(targetField, focused)) throw new InvalidOperationException("The original field is no longer focused or is protected. Use Copy.");
                foreach (int key in new int[] { 0x10, 0x11, 0x12, 0x5B, 0x5C }) if ((Native.GetAsyncKeyState(key) & 0x8000) != 0) throw new InvalidOperationException("Release modifier keys, then try Insert again.");
                // Submit no Enter/Tab/shortcut commands. Unicode events insert text only.
                var events = Native.TextEvents(value);
                if (Native.GetForegroundWindow() != target) throw new InvalidOperationException("Focus changed. Nothing was inserted.");
                uint count = Native.SendInput((uint)events.Length, events, Marshal.SizeOf(typeof(Native.INPUT)));
                target = IntPtr.Zero; targetField = null;
                if (count != events.Length) throw new InvalidOperationException("Windows blocked some or all input. Check the target before retrying; use Copy if needed.");
                preview.Clear(); original = ""; SetStatus("Inserted. Press the shortcut in another field to dictate again.");
            } catch (Exception e) { Show(); Activate(); SetStatus(e is InvalidOperationException ? e.Message : "Target cannot accept text. Use Copy."); }
        }
    }
    public static class AppMessages {
        public static readonly uint Open = Native.RegisterWindowMessage("FlowType.OpenPanel.v1");
        public static readonly uint AuthReady = Native.RegisterWindowMessage("FlowType.CloudCallback.v1");
        public static readonly uint BeginSignIn = Native.RegisterWindowMessage("FlowType.BeginSignIn.v1");
        public static readonly uint ExitForUpdate = Native.RegisterWindowMessage("FlowType.ExitForUpdate.v1");
    }
    public static class FloatingPlacement {
        public static Point Clamp(Rectangle work, Size size, Point desired) {
            return new Point(Math.Max(work.Left, Math.Min(Math.Max(work.Left, work.Right - size.Width), desired.X)), Math.Max(work.Top, Math.Min(Math.Max(work.Top, work.Bottom - size.Height), desired.Y)));
        }
        public static Point Snap(Rectangle work, Size size, Point desired) {
            var clamped = Clamp(work, size, desired);
            int left = work.Left + 8, right = work.Right - size.Width - 8;
            clamped.X = desired.X + size.Width / 2 < work.Left + work.Width / 2 ? left : right;
            return Clamp(work, size, clamped);
        }
    }
    [DataContract] public sealed class FloatingSettings {
        [DataMember] public int X;
        [DataMember] public int Y;
        static string FileName { get { return Path.Combine(Environment.GetFolderPath(Environment.SpecialFolder.LocalApplicationData), "FlowType", "floating.json"); } }
        public static FloatingSettings Load() { try { return Json.Decode<FloatingSettings>(File.ReadAllBytes(FileName)); } catch { return null; } }
        public static void Save(Point point) { try { Directory.CreateDirectory(Path.GetDirectoryName(FileName)); File.WriteAllBytes(FileName, Json.Encode(new FloatingSettings { X = point.X, Y = point.Y })); } catch { } }
    }
    public sealed class FloatingContext : ApplicationContext {
        readonly DictationForm panel;
        readonly FloatingButton bubble;
        readonly NotifyIcon tray;
        readonly Icon icon;
        readonly ContextMenuStrip menu;
        bool closing, disposed;
        public FloatingContext() {
            panel = new DictationForm(); panel.EnableFloating();
            bubble = new FloatingButton(false);
            menu = new ContextMenuStrip();
            menu.Items.Add("Open PESUDA.AI", null, delegate { panel.OpenPanel(); });
            menu.Items.Add("Move button to right edge", null, delegate { bubble.ResetToRightEdge(); if (!panel.Visible) bubble.Show(); });
            menu.Items.Add(new ToolStripSeparator()); menu.Items.Add("Exit PESUDA.AI", null, delegate { ExitApplication(); });
            bubble.ContextMenuStrip = menu;
            icon = FloatingButton.MakeTrayIcon();
            tray = new NotifyIcon { Icon = icon, Text = "PESUDA.AI - click the floating button to open", ContextMenuStrip = menu, Visible = true };
            tray.DoubleClick += delegate { panel.OpenPanel(); };
            bubble.OpenRequested += async delegate { if (panel.IsRecording) await panel.StopFloatingRecording(); else panel.OpenPanel(); };
            panel.PhaseChanged += delegate(string state) { bubble.SetState(state); };
            panel.StatusChanged += delegate(string message) { bubble.SetHint(message); };
            panel.VisibleChanged += delegate { if (!closing) { if (panel.Visible) bubble.Hide(); else bubble.Show(); } };
            panel.FormClosed += delegate { FinishExit(); };
            // Create a hidden message window so the shortcut and second-launch signal work.
            IntPtr messageWindow = panel.Handle;
            bubble.Shown += async delegate { await panel.ConnectAtStartup(); };
            bubble.Show();
        }
        void ExitApplication() { if (closing) return; closing = true; panel.ExitFloating(); FinishExit(); }
        void FinishExit() {
            if (disposed) return; disposed = true; closing = true;
            tray.Visible = false; tray.Dispose(); icon.Dispose(); bubble.Dispose(); menu.Dispose();
            ExitThread();
        }
    }
    public sealed class FloatingButton : Form {
        readonly ToolTip hint = new ToolTip();
        readonly bool previewOnly;
        Point pointerStart, windowStart;
        bool pressed, dragging;
        string state = "READY";
        string lastHint = "";
        public event Action OpenRequested;
        public FloatingButton(bool preview) {
            previewOnly = preview;
            Text = "PESUDA.AI Floating"; FormBorderStyle = FormBorderStyle.None; ShowInTaskbar = false; TopMost = true;
            StartPosition = FormStartPosition.Manual; AutoScaleDimensions = new SizeF(96, 96); AutoScaleMode = AutoScaleMode.Dpi; ClientSize = new Size(48, 48);
            BackColor = Color.Black; DoubleBuffered = true; Cursor = Cursors.Hand;
            var saved = previewOnly ? null : FloatingSettings.Load();
            if (saved == null) ResetToRightEdge();
            else { var desired = new Point(saved.X, saved.Y); Location = FloatingPlacement.Snap(Screen.FromPoint(desired).WorkingArea, Size, desired); }
            SetHint("Click to open. Drag to move. Right-click to exit.");
            if (!previewOnly) Microsoft.Win32.SystemEvents.DisplaySettingsChanged += DisplayChanged;
        }
        public int SurfaceUpdates { get; private set; }
        protected override void OnSizeChanged(EventArgs e) {
            base.OnSizeChanged(e);
            if (IsHandleCreated && Visible) UpdateSurface();
        }
        protected override void OnVisibleChanged(EventArgs e) {
            base.OnVisibleChanged(e);
            if (Visible && IsHandleCreated) UpdateSurface();
        }
        protected override void OnShown(EventArgs e) {
            if (!previewOnly) { Location = FloatingPlacement.Clamp(Screen.FromPoint(Location).WorkingArea, Size, Location); FloatingSettings.Save(Location); }
            UpdateSurface(); base.OnShown(e);
        }
        protected override void OnPaintBackground(PaintEventArgs e) { }
        protected override void OnPaint(PaintEventArgs e) { }
        public Bitmap RenderSurface() {
            var surface = new Bitmap(Math.Max(1, ClientSize.Width), Math.Max(1, ClientSize.Height), System.Drawing.Imaging.PixelFormat.Format32bppPArgb);
            using (var graphics = Graphics.FromImage(surface)) { graphics.Clear(Color.Transparent); DrawGlyph(graphics, new RectangleF(0, 0, surface.Width, surface.Height), state); }
            return surface;
        }
        void UpdateSurface() {
            if (IsDisposed || !IsHandleCreated || ClientSize.Width < 1 || ClientSize.Height < 1) return;
            using (var surface = RenderSurface()) AlphaWindow.Upload(Handle, Location, surface);
            SurfaceUpdates++;
        }
        protected override bool ShowWithoutActivation { get { return true; } }
        protected override CreateParams CreateParams {
            get { var value = base.CreateParams; value.ExStyle |= 0x08000000 | 0x80 | 0x00080000; return value; }
        }
        public void ResetToRightEdge() {
            var work = Screen.PrimaryScreen.WorkingArea;
            Location = FloatingPlacement.Snap(work, Size, new Point(work.Right - Width, work.Top + work.Height / 3));
            if (!previewOnly) FloatingSettings.Save(Location);
        }
        void DisplayChanged(object sender, EventArgs e) {
            if (!IsDisposed && IsHandleCreated) BeginInvoke((Action)delegate { if (!IsDisposed) Location = FloatingPlacement.Snap(Screen.FromPoint(Location).WorkingArea, Size, Location); });
        }
        public void SetState(string next) { state = next; if (!IsDisposed) { UpdateSurface(); RefreshHint(); } }
        public void SetHint(string message) { if (message == lastHint) return; lastHint = message; RefreshHint(); }
        void RefreshHint() { if (!IsDisposed) hint.SetToolTip(this, "PESUDA.AI: " + lastHint + (state == "LISTENING" ? "\nClick to stop recording. Drag to move. Right-click to exit." : "\nClick to open. Drag to move. Right-click to exit.")); }
        protected override void OnMouseDown(MouseEventArgs e) {
            base.OnMouseDown(e); if (e.Button != MouseButtons.Left) return;
            pressed = true; dragging = false; pointerStart = Cursor.Position; windowStart = Location; Capture = true;
        }
        protected override void OnMouseMove(MouseEventArgs e) {
            base.OnMouseMove(e); if (!pressed) return;
            int dx = Cursor.Position.X - pointerStart.X, dy = Cursor.Position.Y - pointerStart.Y;
            if (Math.Abs(dx) >= SystemInformation.DragSize.Width / 2 || Math.Abs(dy) >= SystemInformation.DragSize.Height / 2) dragging = true;
            if (dragging) Location = FloatingPlacement.Clamp(Screen.FromPoint(Cursor.Position).WorkingArea, Size, new Point(windowStart.X + dx, windowStart.Y + dy));
        }
        protected override void OnMouseUp(MouseEventArgs e) {
            base.OnMouseUp(e); if (!pressed || e.Button != MouseButtons.Left) return;
            pressed = false; Capture = false;
            if (dragging) { Location = FloatingPlacement.Snap(Screen.FromPoint(Location).WorkingArea, Size, Location); if (!previewOnly) FloatingSettings.Save(Location); }
            else if (OpenRequested != null) OpenRequested();
            dragging = false;
        }
        public static void DrawGlyph(Graphics graphics, RectangleF bounds, string state) {
            graphics.SmoothingMode = SmoothingMode.AntiAlias;
            BrandMark.Draw(graphics, bounds);
            if (state == "LISTENING" || state == "OFFLINE" || state == "RETRY") {
                Color ring = state == "LISTENING" ? Color.FromArgb(228, 126, 111) : Color.FromArgb(223, 175, 88);
                using (var pen = new Pen(ring, Math.Max(1.2f, bounds.Width / 24f)))
                    graphics.DrawArc(pen, bounds.X + bounds.Width * 23 / 256f, bounds.Y + bounds.Height * 21 / 256f, bounds.Width * 210 / 256f, bounds.Height * 210 / 256f, -65, 130);
            }
        }
        public static Icon MakeTrayIcon() {
            using (var bitmap = new Bitmap(32, 32)) {
                using (var graphics = Graphics.FromImage(bitmap)) { graphics.Clear(Color.Transparent); DrawGlyph(graphics, new RectangleF(1, 1, 30, 30), "READY"); }
                IntPtr handle = bitmap.GetHicon();
                try { using (var temporary = Icon.FromHandle(handle)) return (Icon)temporary.Clone(); } finally { Native.DestroyIcon(handle); }
            }
        }
        protected override void Dispose(bool disposing) {
            if (disposing) { if (!previewOnly) Microsoft.Win32.SystemEvents.DisplaySettingsChanged -= DisplayChanged; hint.Dispose(); }
            base.Dispose(disposing);
        }
    }
    public static class AlphaWindow {
        [StructLayout(LayoutKind.Sequential)] struct XY { public int X, Y; public XY(int x, int y) { X=x; Y=y; } }
        [StructLayout(LayoutKind.Sequential)] struct WH { public int Width, Height; public WH(int w, int h) { Width=w; Height=h; } }
        [StructLayout(LayoutKind.Sequential, Pack=1)] struct Blend { public byte Operation, Flags, ConstantAlpha, AlphaFormat; }
        [DllImport("user32.dll", SetLastError=true)] static extern bool UpdateLayeredWindow(IntPtr hwnd, IntPtr destinationDC, ref XY position, ref WH size, IntPtr sourceDC, ref XY source, int key, ref Blend blend, int flags);
        [DllImport("gdi32.dll", SetLastError=true)] static extern IntPtr CreateCompatibleDC(IntPtr dc);
        [DllImport("gdi32.dll")] static extern IntPtr SelectObject(IntPtr dc, IntPtr value);
        [DllImport("gdi32.dll")] static extern bool DeleteObject(IntPtr value);
        [DllImport("gdi32.dll")] static extern bool DeleteDC(IntPtr dc);
        public static void Upload(IntPtr hwnd, Point location, Bitmap surface) {
            IntPtr memory=IntPtr.Zero, bitmap=IntPtr.Zero, previous=IntPtr.Zero;
            try {
                memory=CreateCompatibleDC(IntPtr.Zero); if(memory==IntPtr.Zero)throw new System.ComponentModel.Win32Exception(Marshal.GetLastWin32Error());
                bitmap=surface.GetHbitmap(Color.FromArgb(0)); previous=SelectObject(memory,bitmap);
                var position=new XY(location.X,location.Y);var size=new WH(surface.Width,surface.Height);var origin=new XY(0,0);
                var blend=new Blend { Operation=0, Flags=0, ConstantAlpha=255, AlphaFormat=1 };
                if(!UpdateLayeredWindow(hwnd,IntPtr.Zero,ref position,ref size,memory,ref origin,0,ref blend,2))throw new System.ComponentModel.Win32Exception(Marshal.GetLastWin32Error());
            } finally {
                if(memory!=IntPtr.Zero&&previous!=IntPtr.Zero)SelectObject(memory,previous);
                if(bitmap!=IntPtr.Zero)DeleteObject(bitmap);
                if(memory!=IntPtr.Zero)DeleteDC(memory);
            }
        }
    }
    // Keep the native scrollbar style stable. Changing ScrollBars from handle/size
    // callbacks recreates the HWND during creation or layout and can fail inside WinForms.
    public sealed class ModernEditor : TextBox {
        public ModernEditor() { Multiline = true; WordWrap = true; ScrollBars = ScrollBars.Vertical; }
    }
    public sealed class UiPalette {
        public readonly bool Light;
        public readonly Color Background, Card, Text, Muted, Accent, Purple, Border, Secondary, IconBackground, RecordingInk, PrimaryInk;
        public UiPalette(bool? lightOverride) {
            bool light = false;
            try { using (var key = Microsoft.Win32.Registry.CurrentUser.OpenSubKey(@"Software\Microsoft\Windows\CurrentVersion\Themes\Personalize")) { light = key != null && Convert.ToInt32(key.GetValue("AppsUseLightTheme", 0)) == 1; } } catch { }
            Light = lightOverride ?? light;
            Background = Light ? Color.FromArgb(238, 243, 239) : Color.FromArgb(32, 43, 38);
            Card = Light ? Color.FromArgb(248, 250, 247) : Color.FromArgb(38, 49, 44);
            Text = Light ? Color.FromArgb(32, 49, 42) : Color.FromArgb(237, 244, 238);
            Muted = Light ? Color.FromArgb(101, 119, 108) : Color.FromArgb(183, 199, 189);
            Accent = Light ? Color.FromArgb(35, 59, 47) : Color.FromArgb(209, 223, 211);
            PrimaryInk = Light ? Color.White : Color.FromArgb(35, 57, 44);
            Purple = Text;
            Border = Light ? Color.FromArgb(213, 223, 214) : Color.FromArgb(83, 102, 90);
            Secondary = Light ? Color.FromArgb(233, 239, 234) : Color.FromArgb(53, 71, 61);
            IconBackground = Light ? Color.FromArgb(175, 200, 184) : Color.FromArgb(73, 99, 84);
            RecordingInk = Light ? Color.FromArgb(142, 58, 57) : Color.FromArgb(255, 181, 172);
        }
    }
    public static class Shapes {
        public static GraphicsPath Round(RectangleF bounds, float radius) {
            float d = Math.Min(radius * 2, Math.Min(bounds.Width, bounds.Height)); var path = new GraphicsPath();
            path.AddArc(bounds.X, bounds.Y, d, d, 180, 90); path.AddArc(bounds.Right - d, bounds.Y, d, d, 270, 90);
            path.AddArc(bounds.Right - d, bounds.Bottom - d, d, d, 0, 90); path.AddArc(bounds.X, bounds.Bottom - d, d, d, 90, 90); path.CloseFigure(); return path;
        }
    }
    public sealed class SurfacePanel : Panel {
        public Color EdgeColor = Color.FromArgb(49, 55, 72);
        public bool AccentEdge;
        public SurfacePanel() { DoubleBuffered = true; }
        protected override void OnPaintBackground(PaintEventArgs e) {
            e.Graphics.Clear(Parent == null ? BackColor : Parent.BackColor); e.Graphics.SmoothingMode = SmoothingMode.AntiAlias;
            if (Width < 2 || Height < 2) return;
            // Subtle inset shadow leaves space for rounded edges without another image asset.
            using (var shadow = Shapes.Round(new RectangleF(3, 4, Width - 6, Height - 5), 20))
            using (var brush = new SolidBrush(Color.FromArgb(14, 43, 62, 88))) e.Graphics.FillPath(brush, shadow);
            using (var path = Shapes.Round(new RectangleF(1.5f, .5f, Width - 4, Height - 4), 19)) {
                using (var brush = new SolidBrush(BackColor)) e.Graphics.FillPath(brush, path);
                using (var pen = new Pen(EdgeColor)) e.Graphics.DrawPath(pen, path);
                if (AccentEdge) using (var pen = new Pen(EdgeColor, 1.2f)) e.Graphics.DrawPath(pen, path);
            }
        }
    }
    public sealed class ModernButton : Button {
        public bool Primary, MicIcon, CopyIcon;
        public Color BorderColor, DisabledInk;
        bool hovered, pressed;
        public ModernButton() { SetStyle(ControlStyles.UserPaint | ControlStyles.AllPaintingInWmPaint | ControlStyles.OptimizedDoubleBuffer | ControlStyles.ResizeRedraw, true); }
        protected override void OnMouseEnter(EventArgs e) { hovered = true; Invalidate(); base.OnMouseEnter(e); }
        protected override void OnMouseLeave(EventArgs e) { hovered = pressed = false; Invalidate(); base.OnMouseLeave(e); }
        protected override void OnMouseDown(MouseEventArgs e) { pressed = true; Invalidate(); base.OnMouseDown(e); }
        protected override void OnMouseUp(MouseEventArgs e) { pressed = false; Invalidate(); base.OnMouseUp(e); }
        protected override void OnEnabledChanged(EventArgs e) { Invalidate(); base.OnEnabledChanged(e); }
        protected override void OnPaint(PaintEventArgs e) {
            var g = e.Graphics; g.Clear(Parent == null ? BackColor : Parent.BackColor); g.SmoothingMode = SmoothingMode.AntiAlias;
            if (Width < 2 || Height < 2) return;
            Color fill = BackColor; if (Enabled && hovered) fill = ControlPaint.Light(fill, .07f); if (Enabled && pressed) fill = ControlPaint.Dark(fill, .05f);
            using (var path = Shapes.Round(new RectangleF(.5f, .5f, Width - 1, Height - 1), Height / 2f)) {
                using (var brush = new LinearGradientBrush(new Point(0, 0), new Point(0, Height), ControlPaint.Light(fill, .035f), fill)) g.FillPath(brush, path);
                if (!Primary) using (var pen = new Pen(BorderColor)) g.DrawPath(pen, path);
            }
            Color ink = Enabled ? ForeColor : DisabledInk;
            var textSize = TextRenderer.MeasureText(Text, Font); int iconWidth = MicIcon || CopyIcon ? 24 : 0;
            int x = (Width - textSize.Width - iconWidth) / 2; int cy = Height / 2;
            using (var pen = new Pen(ink, 1.6f)) {
                if (MicIcon) {
                    using (var path = Shapes.Round(new RectangleF(x + 5, cy - 9, 6, 12), 3)) g.DrawPath(pen, path);
                    g.DrawArc(pen, x + 2, cy - 6, 12, 14, 0, 180); g.DrawLine(pen, x + 8, cy + 8, x + 8, cy + 11); g.DrawLine(pen, x + 4, cy + 11, x + 12, cy + 11);
                } else if (CopyIcon) {
                    g.DrawRectangle(pen, x + 5, cy - 5, 9, 11); g.DrawLine(pen, x + 2, cy + 3, x + 2, cy - 8); g.DrawLine(pen, x + 2, cy - 8, x + 11, cy - 8);
                }
            }
            TextRenderer.DrawText(g, Text, Font, new Rectangle(x + iconWidth, 0, textSize.Width, Height), ink, TextFormatFlags.HorizontalCenter | TextFormatFlags.VerticalCenter | TextFormatFlags.SingleLine);
            if (Focused && ShowFocusCues) ControlPaint.DrawFocusRectangle(g, new Rectangle(5, 5, Width - 10, Height - 10), ink, fill);
        }
    }
    public static class BrandMark {
        static readonly Image artwork = Load();
        static Image Load() {
            using (var stream = typeof(BrandMark).Assembly.GetManifestResourceStream("FlowTypeBrand")) {
                if (stream != null) using (var image = Image.FromStream(stream)) return new Bitmap(image);
            }
            return null;
        }
        public static void Draw(Graphics graphics, RectangleF bounds) {
            var saved = graphics.Save(); graphics.SmoothingMode = SmoothingMode.AntiAlias;
            using (var clip = Shapes.Round(bounds, bounds.Width * .23f)) {
                graphics.SetClip(clip); graphics.InterpolationMode = InterpolationMode.HighQualityBicubic;
                if (artwork != null) graphics.DrawImage(artwork, bounds);
                else using (var brush = new SolidBrush(Color.FromArgb(41, 77, 56))) graphics.FillPath(brush, clip);
            }
            graphics.Restore(saved);
        }
        public static bool HasArtwork { get { return artwork != null; } }
    }
    public sealed class BrandWordmark : Control {
        public Color AiColor;
        public BrandWordmark() { DoubleBuffered = true; }
        protected override void OnPaint(PaintEventArgs e) {
            using (var name = new Font("Segoe UI", 17, FontStyle.Bold))
            using (var ai = new Font("Segoe UI", 14, FontStyle.Regular)) {
                var flags = TextFormatFlags.NoPadding | TextFormatFlags.SingleLine;
                int width = TextRenderer.MeasureText(e.Graphics, "PESUDA", name, Size.Empty, flags).Width;
                TextRenderer.DrawText(e.Graphics, "PESUDA", name, new Point(0, 0), ForeColor, flags);
                TextRenderer.DrawText(e.Graphics, ".AI", ai, new Point(width, 5), AiColor, flags);
            }
        }
    }
    public sealed class AssistantOrb : Control {
        public bool Listening, LightTheme;
        public AssistantOrb() { DoubleBuffered = true; }
        protected override void OnPaint(PaintEventArgs e) {
            var g = e.Graphics; g.SmoothingMode = SmoothingMode.AntiAlias;
            float scale = DeviceDpi / 96f;
            float mark = 44 * scale, top = 10 * scale;
            using (var halo = new GraphicsPath()) {
                halo.AddEllipse(-16 * scale, 0, 88 * scale, 66 * scale);
                using (var glow = new PathGradientBrush(halo)) {
                    glow.CenterColor = Color.FromArgb(LightTheme ? 150 : 85, 145, 174, 154);
                    glow.SurroundColors = new Color[] { Color.FromArgb(0, BackColor) }; g.FillPath(glow, halo);
                }
            }
            BrandMark.Draw(g, new RectangleF(0, top, mark, mark));
            if (Listening) using (var pen = new Pen(Color.FromArgb(142, 58, 57), 2 * scale)) g.DrawEllipse(pen, -scale, top - scale, mark + 2 * scale, mark + 2 * scale);
            int left = (int)(58 * scale), width = Math.Max(1, Width - (int)(58 * scale));
            Color ink = LightTheme ? Color.FromArgb(32, 49, 42) : Color.FromArgb(237, 244, 238);
            Color muted = LightTheme ? Color.FromArgb(101, 119, 108) : Color.FromArgb(183, 199, 189);
            var flags = TextFormatFlags.Left | TextFormatFlags.VerticalCenter | TextFormatFlags.EndEllipsis | TextFormatFlags.SingleLine;
            using (var font = new Font("Segoe UI", 9, FontStyle.Bold)) TextRenderer.DrawText(g, "Nee Pesu. Naan Ezhuthuren.", font, new Rectangle(left, (int)(9 * scale), width, (int)(24 * scale)), ink, flags);
            using (var font = new Font("Segoe UI", 8)) TextRenderer.DrawText(g, "Speak naturally. Write clearly.", font, new Rectangle(left, (int)(33 * scale), width, (int)(22 * scale)), muted, flags);
        }
    }
    public static class LivePreferences {
        static string FileName { get{return Path.Combine(Environment.GetFolderPath(Environment.SpecialFolder.LocalApplicationData),"FlowType","live-mode.txt");} }
        public static bool Enabled {get{try{return !File.Exists(FileName)||File.ReadAllText(FileName)!="off";}catch{return true;}}set{try{Directory.CreateDirectory(Path.GetDirectoryName(FileName));File.WriteAllText(FileName,value?"on":"off");}catch{}}}
    }
    public sealed class LiveDictationClient : IDisposable {
        readonly ClientWebSocket socket=new ClientWebSocket();readonly CancellationTokenSource cancellation;
        readonly Queue<byte[]> audio=new Queue<byte[]>();readonly SemaphoreSlim available=new SemaphoreSlim(0);readonly object gate=new object();
        readonly TaskCompletionSource<bool> ready=new TaskCompletionSource<bool>();readonly TaskCompletionSource<DictationResponse> result=new TaskCompletionSource<DictationResponse>();
        CancellationTokenRegistration registration;int queued;bool finishing,disposed;Exception failure;
        Task ReceiveLoop {get;set;} Task SendLoop {get;set;}
        public Action<StreamEvent> Progress;
        public bool IsReady {get{return ready.Task.Status==TaskStatus.RanToCompletion;}}
        public CancellationToken Token {get{return cancellation.Token;}}
        public LiveDictationClient(CancellationToken token){cancellation=CancellationTokenSource.CreateLinkedTokenSource(token);cancellation.CancelAfter(TimeSpan.FromSeconds(110));registration=cancellation.Token.Register(delegate{ready.TrySetCanceled();result.TrySetCanceled();socket.Abort();});}
        public async Task Connect(string access,string style){
            socket.Options.SetRequestHeader("Authorization","Bearer "+access);socket.Options.SetRequestHeader("apikey",CloudAuth.PublicKey);socket.Options.KeepAliveInterval=TimeSpan.FromSeconds(15);
            await socket.ConnectAsync(new Uri(CloudAuth.Url.Replace("https://","wss://")+"/functions/v1/flowtype-live?style="+Uri.EscapeDataString(style)),cancellation.Token);
            ReceiveLoop=Task.Run((Func<Task>)Receive);
            if(await Task.WhenAny(ready.Task,Task.Delay(15000,cancellation.Token))!=ready.Task)throw new InvalidOperationException("Live speech could not connect. Please try again.");
            await ready.Task;
            SendLoop=Task.Run((Func<Task>)Send);
        }
        public void AddAudio(byte[] bytes){lock(gate){if(failure!=null)throw new InvalidOperationException(failure.Message);if(disposed||finishing)throw new InvalidOperationException("Live recording ended.");if(queued+bytes.Length>768000)throw new InvalidOperationException("Live connection cannot keep up. Please try again.");var copy=(byte[])bytes.Clone();audio.Enqueue(copy);queued+=copy.Length;available.Release();}}
        public async Task<DictationResponse> Finish(){lock(gate){if(!finishing){finishing=true;audio.Enqueue(null);available.Release();}}return await result.Task;}
        async Task Send(){try{while(true){await available.WaitAsync(cancellation.Token);byte[] bytes;lock(gate){bytes=audio.Dequeue();if(bytes!=null)queued-=bytes.Length;}if(bytes==null){var control=Encoding.UTF8.GetBytes("{\"type\":\"finish\"}");await socket.SendAsync(new ArraySegment<byte>(control),WebSocketMessageType.Text,true,cancellation.Token);return;}try{await socket.SendAsync(new ArraySegment<byte>(bytes),WebSocketMessageType.Binary,true,cancellation.Token);}finally{Array.Clear(bytes,0,bytes.Length);}}}catch(Exception){Fail("Live audio connection failed. Please record again.");}}
        async Task Receive(){try{var buffer=new byte[8192];int total=0,previewLength=0;while(!cancellation.IsCancellationRequested){using(var message=new MemoryStream()){WebSocketReceiveResult packet;do{packet=await socket.ReceiveAsync(new ArraySegment<byte>(buffer),cancellation.Token);if(packet.MessageType==WebSocketMessageType.Close){if(!result.Task.IsCompleted)Fail("Live connection ended. Please record again.");return;}if(packet.MessageType!=WebSocketMessageType.Text||message.Length+packet.Count>262144||(total+=packet.Count)>4*1024*1024)throw new InvalidOperationException("Invalid live response.");message.Write(buffer,0,packet.Count);}while(!packet.EndOfMessage);var item=Json.Decode<StreamEvent>(message.ToArray());if(item.Type=="ready")ready.TrySetResult(true);else if(item.Type=="error"){Fail(item.Message??"Live speech failed. Please try again.");return;}else if(item.Type=="complete"){if(String.IsNullOrWhiteSpace(item.Text)||item.Text.Length>24000||(item.Raw??"").Length>20000)throw new InvalidOperationException("Invalid live result.");result.TrySetResult(item);return;}else if(item.Type=="transcript"&&(item.Text??"").Length>20000)throw new InvalidOperationException("Live transcript too long.");else if(item.Type=="delta"&&(previewLength+=(item.Delta??"").Length)>24000)throw new InvalidOperationException("English preview too long.");if(Progress!=null)Progress(item);}}}catch(Exception){Fail("Live speech was interrupted. Please try again.");}}
        void Fail(string message){failure=new InvalidOperationException(message);ready.TrySetException(failure);result.TrySetException(failure);}
        public void Dispose(){lock(gate){if(disposed)return;disposed=true;cancellation.Cancel();while(audio.Count>0){var bytes=audio.Dequeue();if(bytes!=null)Array.Clear(bytes,0,bytes.Length);}}socket.Dispose();registration.Dispose();}
    }
    public sealed class AudioCapture : IDisposable {
        IntPtr device;
        readonly List<IntPtr> headers = new List<IntPtr>();
        readonly List<IntPtr> buffers = new List<IntPtr>();
        readonly MemoryStream pcm = new MemoryStream();
        int next;
        bool stopped;
        readonly int sampleRate;readonly bool retainAudio;long recordedBytes;
        public Action<byte[]> AudioAvailable;
        public AudioCapture():this(16000,true){}
        public AudioCapture(int sampleRate,bool retainAudio){if(sampleRate!=16000&&sampleRate!=24000)throw new ArgumentOutOfRangeException("sampleRate");this.sampleRate=sampleRate;this.retainAudio=retainAudio;}
        public void Start() {
            var format = new Native.WAVEFORMAT { FormatTag = 1, Channels = 1, SamplesPerSec = (uint)sampleRate, AvgBytesPerSec = (uint)(sampleRate*2), BlockAlign = 2, BitsPerSample = 16, Size = 0 };
            Check(Native.waveInOpen(out device, 0xFFFFFFFF, ref format, IntPtr.Zero, IntPtr.Zero, 0));
            try {
                for (int i = 0; i < 4; i++) {
                    IntPtr data = Marshal.AllocHGlobal(4096); buffers.Add(data);
                    IntPtr header = Marshal.AllocHGlobal(Marshal.SizeOf(typeof(Native.WAVEHDR))); headers.Add(header);
                    Marshal.StructureToPtr(new Native.WAVEHDR { Data = data, BufferLength = 4096 }, header, false);
                    Check(Native.waveInPrepareHeader(device, header, (uint)Marshal.SizeOf(typeof(Native.WAVEHDR))));
                    Check(Native.waveInAddBuffer(device, header, (uint)Marshal.SizeOf(typeof(Native.WAVEHDR))));
                }
                Check(Native.waveInStart(device));
            } catch { Dispose(); throw; }
        }
        public void Poll() {
            if (device == IntPtr.Zero) return;
            for (int i = 0; i < headers.Count; i++) {
                IntPtr ptr = headers[next]; var header = (Native.WAVEHDR)Marshal.PtrToStructure(ptr, typeof(Native.WAVEHDR));
                if ((header.Flags & 1) == 0) break;
                int length = (int)Math.Min(header.BytesRecorded, Math.Max(0, sampleRate*2L*60 - recordedBytes));
                if (length > 0) { var bytes = new byte[length];try{Marshal.Copy(header.Data, bytes, 0, length);recordedBytes+=length;if(retainAudio)pcm.Write(bytes, 0, length);if(AudioAvailable!=null)AudioAvailable(bytes);}finally{Array.Clear(bytes,0,length);} }
                if (!stopped) Check(Native.waveInAddBuffer(device, ptr, (uint)Marshal.SizeOf(typeof(Native.WAVEHDR))));
                next = (next + 1) % headers.Count;
            }
        }
        public byte[] Stop() {
            if (device == IntPtr.Zero) throw new InvalidOperationException("Microphone not open.");
            stopped = true; Check(Native.waveInStop(device)); Check(Native.waveInReset(device)); Poll();
            return MakeWave(pcm.ToArray());
        }
        public static byte[] MakeWave(byte[] data) {
            using (var stream = new MemoryStream()) using (var writer = new BinaryWriter(stream)) {
                writer.Write(Encoding.ASCII.GetBytes("RIFF")); writer.Write(36 + data.Length); writer.Write(Encoding.ASCII.GetBytes("WAVEfmt "));
                writer.Write(16); writer.Write((short)1); writer.Write((short)1); writer.Write(16000); writer.Write(32000); writer.Write((short)2); writer.Write((short)16);
                writer.Write(Encoding.ASCII.GetBytes("data")); writer.Write(data.Length); writer.Write(data); writer.Flush(); return stream.ToArray();
            }
        }
        static void Check(uint code) { if (code != 0) throw new InvalidOperationException("Microphone unavailable. Check Windows Settings > Privacy & security > Microphone > Let desktop apps access your microphone (device code " + code + ")."); }
        public void Dispose() {
            if (device != IntPtr.Zero) {
                stopped = true; Native.waveInReset(device);
                foreach (IntPtr header in headers) Native.waveInUnprepareHeader(device, header, (uint)Marshal.SizeOf(typeof(Native.WAVEHDR)));
                Native.waveInClose(device); device = IntPtr.Zero;
            }
            foreach (IntPtr header in headers) Marshal.FreeHGlobal(header); headers.Clear();
            foreach (IntPtr buffer in buffers) { Marshal.Copy(new byte[4096], 0, buffer, 4096); Marshal.FreeHGlobal(buffer); } buffers.Clear();
            try { var bytes = pcm.GetBuffer(); Array.Clear(bytes, 0, bytes.Length); } catch { }
            pcm.Dispose();
        }
    }
    public static class Native {
        [DllImport("user32.dll", CharSet=CharSet.Unicode)] public static extern uint RegisterWindowMessage(string name);
        [DllImport("user32.dll", CharSet=CharSet.Unicode)] public static extern IntPtr FindWindow(string className, string windowName);
        [DllImport("user32.dll")] public static extern bool PostMessage(IntPtr window, uint message, IntPtr wParam, IntPtr lParam);
        [DllImport("user32.dll")] public static extern bool DestroyIcon(IntPtr icon);
        [StructLayout(LayoutKind.Sequential, Pack=2)] public struct WAVEFORMAT { public ushort FormatTag, Channels; public uint SamplesPerSec, AvgBytesPerSec; public ushort BlockAlign, BitsPerSample, Size; }
        [StructLayout(LayoutKind.Sequential)] public struct WAVEHDR { public IntPtr Data; public uint BufferLength, BytesRecorded; public UIntPtr User; public uint Flags, Loops; public IntPtr Next; public UIntPtr Reserved; }
        [DllImport("winmm.dll")] public static extern uint waveInOpen(out IntPtr handle, uint id, ref WAVEFORMAT format, IntPtr callback, IntPtr instance, uint flags);
        [DllImport("winmm.dll")] public static extern uint waveInPrepareHeader(IntPtr handle, IntPtr header, uint size);
        [DllImport("winmm.dll")] public static extern uint waveInUnprepareHeader(IntPtr handle, IntPtr header, uint size);
        [DllImport("winmm.dll")] public static extern uint waveInAddBuffer(IntPtr handle, IntPtr header, uint size);
        [DllImport("winmm.dll")] public static extern uint waveInStart(IntPtr handle);
        [DllImport("winmm.dll")] public static extern uint waveInStop(IntPtr handle);
        [DllImport("winmm.dll")] public static extern uint waveInReset(IntPtr handle);
        [DllImport("winmm.dll")] public static extern uint waveInClose(IntPtr handle);
        [DllImport("user32.dll")] public static extern bool RegisterHotKey(IntPtr hwnd, int id, uint modifiers, uint key);
        [DllImport("user32.dll")] public static extern bool UnregisterHotKey(IntPtr hwnd, int id);
        [DllImport("user32.dll")] public static extern IntPtr GetForegroundWindow();
        [DllImport("user32.dll")] public static extern bool SetForegroundWindow(IntPtr hwnd);
        [DllImport("user32.dll")] public static extern bool IsWindow(IntPtr hwnd);
        [DllImport("user32.dll")] public static extern uint GetWindowThreadProcessId(IntPtr hwnd, out uint pid);
        [DllImport("user32.dll", CharSet=CharSet.Unicode)] public static extern int GetWindowText(IntPtr hwnd, StringBuilder text, int max);
        [DllImport("user32.dll")] public static extern short GetAsyncKeyState(int key);
        [StructLayout(LayoutKind.Sequential)] public struct INPUT { public uint Type; public UNION Data; }
        [StructLayout(LayoutKind.Explicit)] public struct UNION { [FieldOffset(0)] public KEYBOARD Keyboard; [FieldOffset(0)] public MOUSE Mouse; }
        [StructLayout(LayoutKind.Sequential)] public struct KEYBOARD { public ushort Vk, Scan; public uint Flags, Time; public UIntPtr ExtraInfo; }
        [StructLayout(LayoutKind.Sequential)] public struct MOUSE { public int X, Y; public uint Data, Flags, Time; public UIntPtr ExtraInfo; }
        [DllImport("user32.dll", SetLastError=true)] public static extern uint SendInput(uint count, INPUT[] events, int size);
        public static INPUT[] TextEvents(string text) {
            var events = new INPUT[text.Length * 2];
            for (int i = 0; i < text.Length; i++) {
                events[i*2] = new INPUT { Type=1, Data=new UNION { Keyboard=new KEYBOARD { Scan=text[i], Flags=4 } } };
                events[i*2+1] = new INPUT { Type=1, Data=new UNION { Keyboard=new KEYBOARD { Scan=text[i], Flags=6 } } };
            }
            return events;
        }
        public static string InsertionText(string text) {
            var safe = new StringBuilder();
            foreach (char c in text.Replace("\r\n", " ")) safe.Append(Char.IsControl(c) ? ' ' : c);
            return safe.ToString();
        }
    }
}
