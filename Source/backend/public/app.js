const $ = id => document.getElementById(id);
let style = 'clean', recorder, stream, timer, busy = false, demo = true, recording = false, generation = 0, disposed = false, cancelled = false;
fetch('/health').then(r => r.json()).then(x => { demo = x.demo; $('mode').textContent = demo ? 'DEMO · fixed sample' : 'LIVE · cloud speech'; $('sample').hidden = !demo; }).catch(() => $('mode').textContent = 'Server unavailable');
document.querySelectorAll('[data-style]').forEach(button => button.onclick = () => { style = button.dataset.style; document.querySelectorAll('[data-style]').forEach(b => { b.classList.toggle('selected', b === button); b.setAttribute('aria-pressed', String(b === button)); }); });
function status(text, kind = '') { $('status').textContent = text; $('status').dataset.kind = kind; }
function ready() {
  if (!$('consent').checked) { status('Please review and accept the recording disclosure.', 'error'); return false; }
  if (!$('token').value.trim()) { status('Add your session token in Connection settings.', 'error'); return false; }
  return !busy;
}
function controls() { $('record').disabled = busy; $('sample').disabled = busy || recording; document.querySelectorAll('[data-style]').forEach(b => b.disabled = busy || recording); document.body.classList.toggle('is-recording', recording); $('record').setAttribute('aria-pressed', String(recording)); $('result').setAttribute('aria-busy', String(busy)); $('processing').hidden = !busy; }
async function submit(path, body) {
  busy = true; controls(); status(demo ? 'Loading a fixed demo transcript…' : 'Transcribing and refining…');
  const current = ++generation;
  try {
    const response = await fetch(path, { method: 'POST', headers: { 'Content-Type': 'application/json', Authorization: `Bearer ${$('token').value.trim()}` }, body: JSON.stringify({ ...body, style }), signal: AbortSignal.timeout(110000) });
    const data = await response.json();
    if (!response.ok) throw new Error(data.error || 'Request failed.');
    if (current !== generation) return;
    $('result').value = data.text; $('raw').textContent = data.rawText;
    status((data.demo ? 'Demo sample — this is not a transcript of your audio. ' : 'Ready. ') + (data.warning || 'Review your text before using it.'));
  } catch (e) { if (current === generation) status(e.name === 'TimeoutError' ? 'Request timed out. Please try again.' : e.message, 'error'); }
  finally { busy = false; controls(); }
}
$('sample').onclick = () => { if (ready()) submit('/v1/demo', {}); };
$('record').onclick = async () => {
  if (recording) { recorder.stop(); return; }
  if (!ready()) return;
  if (!navigator.mediaDevices || !window.MediaRecorder) { status('Microphone recording needs a supported browser on localhost or HTTPS.'); return; }
  try {
    cancelled = false;
    stream = await navigator.mediaDevices.getUserMedia({ audio: true });
    if (disposed || !$('consent').checked) { stream.getTracks().forEach(t => t.stop()); return; }
    const mime = ['audio/webm;codecs=opus', 'audio/mp4'].find(x => MediaRecorder.isTypeSupported(x));
    if (!mime) throw new Error('This browser has no supported recording format.');
    recorder = new MediaRecorder(stream, { mimeType: mime }); const chunks = [];
    recorder.ondataavailable = e => { if (e.data.size) chunks.push(e.data); };
    recorder.onstop = async () => {
      clearTimeout(timer); stream.getTracks().forEach(t => t.stop()); recording = false; $('record').textContent = '● Start recording';
      if (disposed || cancelled || !$('consent').checked) { status('Recording cancelled.'); controls(); return; }
      const blob = new Blob(chunks, { type: mime });
      if (blob.size > 8 * 1024 * 1024) { status('Recording exceeds 8 MiB. Try a shorter clip.'); controls(); return; }
      const bytes = new Uint8Array(await blob.arrayBuffer());
      if (disposed || cancelled || !$('consent').checked) return;
      let binary = ''; for (let i = 0; i < bytes.length; i += 8192) binary += String.fromCharCode(...bytes.subarray(i, i + 8192));
      await submit('/v1/dictations', { audioBase64: btoa(binary), mimeType: mime.split(';')[0] });
    };
    recorder.start(); recording = true; controls(); $('record').textContent = '■ Stop & transcribe';
    status('Listening… stops after 60 seconds.'); timer = setTimeout(() => { if (recorder.state === 'recording') recorder.stop(); }, 60000);
  } catch (e) { stream?.getTracks().forEach(t => t.stop()); status('Microphone unavailable. Check browser permission. ' + e.message, 'error'); }
};
$('copy').onclick = async () => { try { await navigator.clipboard.writeText($('result').value); status('Copied. Paste it where you need it.'); } catch { status('Select the text and copy it manually.'); } };
$('clear').onclick = () => { if (recording || busy) { status('Finish the current recording first.'); return; } generation++; $('result').value = ''; $('raw').textContent = ''; status('Cleared.'); };
$('consent').onchange = () => { if (!$('consent').checked && recording) { cancelled = true; recorder.stop(); } };
window.addEventListener('pagehide', () => { disposed = true; cancelled = true; generation++; clearTimeout(timer); stream?.getTracks().forEach(t => t.stop()); });
