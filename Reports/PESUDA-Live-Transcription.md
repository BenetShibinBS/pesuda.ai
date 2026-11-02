# PESUDA.AI live transcription — 2 November 2026

Implemented the explicitly requested `gpt-live-transcribe` model for Windows and Android cloud dictation. Updated clients send mono PCM16 at 24 kHz while the user speaks, receive provisional transcript text, commit the audio on Stop, then receive the existing OpenAI English rewrite. The sage theme, branding, Google sign-in, provider keys, allowlist, quota database, package identity and signing certificate are preserved.

Current Android delivery is **0.3.14 / code 17**, adding an Android-only floating-mic long-press Close menu on top of this live implementation. Windows delivery is unchanged by that follow-up. See the [complete Android and Windows functionality report](PESUDA-Complete-Functionality-Report.md) for current files, features, 121 Android tests and remaining device checks. References below to 0.3.13 describe the earlier immediate-recording change.

## Deployment and client behavior

- Dedicated Supabase function `flowtype-live`, deployed version 2. Its own Auth verification rejects invalid, anonymous, unconfirmed and nonallowlisted users before WebSocket upgrade or provider connection. It claims the existing shared quota before opening the model connection.
- Supabase user JWT and public key travel in headers, never URLs. The OpenAI key remains server-only. The relay uses a fixed OpenAI WebSocket origin, fixed transcription model and a whitelist of writing tones. Clients can send only bounded raw audio chunks, Finish or Cancel controls.
- The existing `flowtype` recorded-speech function remains on its Groq trial. New cloud clients default to live mode. Turn off **Live transcription while speaking** in Windows account settings or Android More settings to use the recorded-speech service. Android personal-key mode stays on the existing direct recording path.
- Recording starts immediately after the local microphone opens, while cloud setup runs in parallel. A bounded in-memory buffer holds up to 16 seconds of PCM until the authenticated relay/model reports readiness. No audio is forwarded before that readiness signal. Stop before readiness drains the buffered frames in order before committing. Status distinguishes listening/connecting from listening live. Provisional speech is displayed while recording; copying/inserting is disabled until canonical English completes. Cancellation clears buffered audio and provisional text and aborts model/rewrite work.
- One recording is capped at 60 audio seconds, with bounded chunk sizes, transcript/output lengths, buffering and finalization deadlines. No automatic reconnect, audio replay or paid fallback occurs after a failed live connection.
- Transcript completion is matched to the committed `item_id`, including out-of-order events. No provisional transcript is rewritten as a final result.
- Provider connection closes once the canonical transcript is received. Client disconnect/recording cancellation closes both sides and aborts an in-flight rewrite. Edge worker lifetime is held explicitly until the WebSocket closes. Audio/transcripts are held in memory and are not logged or stored by PESUDA.AI.
- Desktop sample-rate changes are limited to live capture; existing WAV recording and static WAV helpers retain 16 kHz. Android live mode uses AudioRecord; its existing M4A recorder remains available when live mode is off.

## Pricing and dependencies

Published live-speech price checked 2 November 2026: **$0.017 per audio minute**, with English rewriting billed separately. This is higher than both the previous GPT-Transcribe file path and the Groq trial. The owner explicitly selected this model after reviewing its price. Speech languages remain Malayalam, Tamil and English hints; delay is set to `low`, with no server VAD, as required by this model's current API.

Pinned WebSocket dependencies: server `ws@8.22.0`, Android `com.squareup.okhttp3:okhttp:5.3.0`. The immediate-recording update is Android 0.3.13 / code 16, with `com.flowtype.app`, min API 26 and target API 35 preserved. The existing debug signing certificate is retained. No provider key is added to clients.

## Verification

- 68 backend/cloud tests passed, including live auth/quota boundaries, audio arriving before Finish, provisional deltas, canonical item matching, reordered/duplicate events, cancellation, timeouts, silence, size/buffer limits, safe provider errors, and rejection of arbitrary upstream controls. The 59 retained backend/cloud checks also pass.
- The seven retained Windows helpers passed (core, cloud auth, sign-in loopback transport, stable editor/lifecycle, floating window, icon resources/DPI, and rendered light/dark/minimum views). Added live cancellation checks passed: provisional speech cannot be copied, and cancellation clears it. Windows app and installer builds pass; installer payload, installation, backup and settings-preservation self-tests pass.
- Authenticated live handshake succeeded using the app's existing encrypted sign-in session. The relay configured the requested live model successfully without microphone access or audio submission. No credentials were printed/exported.
- One generated English WAV fixture was then streamed in approximately real time through the actual Windows client, deployed relay, OpenAI live model and existing English rewrite. This small synthetic test used billable speech/rewrite APIs, not the microphone or a private recording.
- **Provisional transcript arrived before Stop: true.** Final timings after Stop: speech 837 ms, English 2691 ms, total 3529 ms.
- Fixture: “Please do not deactivate Maya's account. Send the code again.” Recognized text: “Please do not deactivate Maya's account. Send a code again.” Final English: “Please don't deactivate Maya's account. Send the code again.” Negation, name and request intent were preserved; the article changed during speech recognition. This is a single synthetic English sample, not a latency/accuracy benchmark.
- The immediate-recording Android build, all **110 tests** and lint passed: 106 retained tests plus four buffering tests for readiness gating/copy ownership, early Stop/FIFO order, cancellation wake-up and bounded/valid PCM. APK v2 signature, alignment, version 0.3.13 / code 16, API 26–35 and the unchanged signing certificate were verified. All eight Windows helpers also passed on this update. Real Android microphone/device testing remains pending.

The desktop Total metric for live mode is now measured on the client **from Stop until the final result**, including any remaining connection or queued-audio wait. English is the server rewrite duration; Speech is the remaining time, including connection/finalization/transport. Recognition already completed during recording is not added again. Compare several real recordings and check meaning, names, numbers and question/negation intent. Real Tamil/Malayalam and mixed-language accuracy, device microphone behavior and cross-app insertion for the live path remain unverified.

## Connection-delay follow-up

The owner reported a delay after pressing Start. The earlier client awaited session refresh, authenticated relay upgrade, quota check, upstream connection and `session.updated` before opening the microphone. Recent relay logs showed 997–1853 ms for upgrade alone; OpenAI setup followed it. The worker boot example was only 45 ms, so the logs do not establish cold start as the primary cause.

The updated clients start local recording before those network waits. Capture, connection and audio sending are independently scheduled on Android; Windows queues microphone frames while its asynchronous connection opens. Frames are released only after readiness, with bounded buffering and cancellation. No extra cloud sessions, retries, background model preconnections or paid fallback were added. Very short recordings may still wait for setup after Stop; the connection itself has not become instantaneous.

An actual Windows transport test queued the full generated PCM fixture before opening the cloud connection and pressed Stop before readiness. It completed with all opening words preserved: source “Please do not deactivate Maya's account. Send the code again.”; final “Please don’t deactivate Maya’s account. Send the code again.” The deliberately worst-case early Stop waited 7719 ms including connection and finalization. This validates buffering/order, not a normal-use latency benchmark. No microphone or private audio was used; the small test exercised billable APIs. Windows checks additionally cover buffering/early Stop before Connect, cancellation and stale-session isolation.

## Delivery and rollback

Install the updated Windows installer or Android APK to use live capture; existing installed clients continue on their current recorded-speech path until updated. Paths: `Releases/PESUDA.AI-Windows-Setup.exe`, `Releases/PESUDA.AI-Android.apk`.

Turn off the live toggle to return to recorded speech without changing credentials or reinstalling. The recorded backend's `STT_PROVIDER=openai` setting still restores the earlier OpenAI file transcription if needed. No database migration or signing/configuration change is required.

`BuildSupport/LiveCloudCheck.cs` defaults to a no-audio live connection check. Optional `--synthetic <PCM24k WAV>` and `--synthetic-buffered <PCM24k WAV>` modes send an explicit generated fixture through billable APIs; the latter covers early Stop before connection. `BuildSupport/verify_pesuda_windows.ps1 -ScreenshotDirectory <path>` keeps new renders separate from older reports. Android builds default to offline; use `python BuildSupport/build_android_apk.py --online` once when resolving newly pinned dependencies.

## Sources

- Model, audio format, event ordering, supported delay and language settings: https://developers.openai.com/api/docs/guides/realtime-transcription
- Live model and speech pricing: https://developers.openai.com/api/docs/models/gpt-live-transcribe
- Edge WebSocket authentication and worker lifetime: https://supabase.com/docs/guides/functions/websockets
- Pinned server transport: https://github.com/websockets/ws/releases/tag/8.22.0
- Android transport: https://square.github.io/okhttp/
