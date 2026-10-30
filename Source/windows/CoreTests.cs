using System;
using System.Runtime.InteropServices;
using System.Text;
using System.Threading;
using System.Threading.Tasks;
using System.Drawing;
using FlowType;
public class CoreTests {
    static void Check(bool condition, string message) { if (!condition) throw new Exception(message); }
    public static void Main() {
        Check(Marshal.SizeOf(typeof(Native.INPUT)) == (IntPtr.Size == 8 ? 40 : 28), "SendInput structure size");
        Check(Marshal.SizeOf(typeof(Native.WAVEFORMAT)) == 18, "WAVEFORMATEX structure size");
        Check(Marshal.SizeOf(typeof(Native.WAVEHDR)) == (IntPtr.Size == 8 ? 48 : 32), "WAVEHDR structure size");
        byte[] wave = AudioCapture.MakeWave(new byte[32000]);
        Check(wave.Length == 32044 && Encoding.ASCII.GetString(wave, 0, 4) == "RIFF" && Encoding.ASCII.GetString(wave, 8, 4) == "WAVE", "WAV header");
        Check(BitConverter.ToInt32(wave, 24) == 16000 && BitConverter.ToInt32(wave, 40) == 32000, "WAV lengths");
        var events = Native.TextEvents("Aह🙂");
        Check(events.Length == 8 && events[0].Data.Keyboard.Scan == 'A' && events[1].Data.Keyboard.Flags == 6, "Unicode key events");
        Check(Native.InsertionText("a\r\nb\tc\u001b") == "a b c ", "Control characters cannot become editor commands");
        Check(LocalSettings.ValidEndpoint("https://speech.example") && LocalSettings.ValidEndpoint("http://localhost:8787"), "Allowed endpoints");
        Check(!LocalSettings.ValidEndpoint("http://remote.example") && !LocalSettings.ValidEndpoint("https://user:pass@example.com") && !LocalSettings.ValidEndpoint("https://speech.example/?token=x"), "Rejected endpoints");
        var result = Json.Decode<DictationResponse>(Encoding.UTF8.GetBytes("{\"text\":\"Hello\",\"rawText\":\"hello\",\"demo\":true,\"warning\":null}"));
        Check(result.Text == "Hello" && result.Raw == "hello" && result.Demo, "Response serialization");
        var streamed = Json.Decode<StreamEvent>(Encoding.UTF8.GetBytes("{\"type\":\"complete\",\"text\":\"Hello\",\"timings\":{\"speechMs\":100,\"rewriteMs\":200,\"totalMs\":300}}"));
        Check(streamed.Type == "complete" && streamed.Text == "Hello" && streamed.Timings.TotalMs == 300, "Streaming event and timing serialization");
        string payload = Convert.ToBase64String(Encoding.UTF8.GetBytes("{\"exp\":2000}")).TrimEnd('=').Replace('+','-').Replace('/','_');
        Check(!SessionClock.NeedsRenewal("header." + payload + ".signature", 1000), "Valid session does not renew");
        Check(SessionClock.NeedsRenewal("header." + payload + ".signature", 1950), "Session renews before expiry");
        Check(SessionClock.NeedsRenewal("invalid", 1000), "Invalid session metadata renews");
        BackendRecovery().GetAwaiter().GetResult();
        var work = new Rectangle(0, 0, 1920, 1040); var size = new Size(58, 58);
        var right = FloatingPlacement.Snap(work, size, new Point(1900, 500));
        var left = FloatingPlacement.Snap(work, size, new Point(-100, -20));
        Check(right == new Point(1854, 500) && left == new Point(8, 0), "Floating button snaps within screen working area");
        var second = new Rectangle(-1280, -200, 1280, 1024);
        Check(second.Contains(new Rectangle(FloatingPlacement.Snap(second, size, new Point(-1500, 1200)), size)), "Floating button supports monitors with negative coordinates");
        Check(work.Contains(new Rectangle(FloatingPlacement.Snap(work, size, new Point(6000, 6000)), size)), "Floating button recovers an offscreen saved position");
        Console.WriteLine("Windows core checks passed, including backend recovery, server reuse, localhost fallback, unavailable remote server, unrelated service and cancellation. No microphone or external input was used.");
    }
    static async Task BackendRecovery() {
        int launches = 0;
        string ready = await BackendConnector.EnsureAsync("http://localhost:8787", address => Task.FromResult(ProbeState.Ready), () => launches++, CancellationToken.None, 2, 0);
        Check(ready == "http://127.0.0.1:8787" && launches == 0, "Existing backend reused with localhost IPv4 fallback");
        ready = await BackendConnector.EnsureAsync("http://127.0.0.1:8787", address => Task.FromResult(launches == 0 ? ProbeState.Offline : ProbeState.Ready), () => launches++, CancellationToken.None, 2, 0);
        Check(launches == 1 && ready == "http://127.0.0.1:8787", "Stopped local backend launches once and becomes ready");
        int before = launches; bool rejected = false;
        try { await BackendConnector.EnsureAsync("https://speech.example", address => Task.FromResult(ProbeState.Offline), () => launches++, CancellationToken.None, 2, 0); } catch (InvalidOperationException) { rejected = true; }
        Check(rejected && launches == before, "Remote outage does not launch a local process");
        rejected = false;
        try { await BackendConnector.EnsureAsync("http://127.0.0.1:8787", address => Task.FromResult(ProbeState.Unrecognized), () => launches++, CancellationToken.None, 2, 0); } catch (InvalidOperationException) { rejected = true; }
        Check(rejected && launches == before, "Unrecognized service is not replaced or launched over");
        rejected = false;
        try { await BackendConnector.EnsureAsync("http://127.0.0.1:8787", address => Task.FromResult(ProbeState.Offline), () => launches++, CancellationToken.None, 2, 0); } catch (InvalidOperationException) { rejected = true; }
        Check(rejected && launches == before + 1, "Failed startup has bounded retries and one launch");
        before = launches; bool probed = false; rejected = false;
        using (var cancellation = new CancellationTokenSource()) {
            cancellation.Cancel();
            try { await BackendConnector.EnsureAsync("http://localhost:8787", address => { probed = true; return Task.FromResult(ProbeState.Offline); }, () => launches++, cancellation.Token, 2, 0); } catch (OperationCanceledException) { rejected = true; }
        }
        Check(rejected && !probed && launches == before, "Closing cancels before probing or launching");
    }
}
