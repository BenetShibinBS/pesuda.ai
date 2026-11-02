# PESUDA.AI — Windows + Android voice typing

**Nee Pesu. Naan Ezhuthuren.**

PESUDA.AI keeps the existing sage green theme and voice workflows. Current brand
assets live in `assets/pesuda/`. See `../Reports/PESUDA-Branding-Report.md` for
the private Git baseline, changed files, build results and remaining device checks.
The technical identifiers and historical setup notes below retain their existing
names for compatibility. Start with `../START-HERE.txt` for current build locations.

Speak in any language → transcribe → translate into grammatical English → review → insert into another app.

This starter includes a **compiled Windows application**, its C# source, an **Android IME project**, and a Node.js backend with a browser preview. The supported scope is **Windows and Android only**.

## Android APPLY + COPY candidate

The separate `feature/android-floating-apply` candidate adds an optional,
explicitly user-enabled AccessibilityService for floating insertion. The result
is editable inline; APPLY revalidates the original field and acts only on a
deliberate click. COPY keeps the preview open and works without field access.
Stable release APKs and production version 0.3.14/code 17 remain unchanged.
See [candidate setup, architecture and verification](../Reports/PESUDA-Android-Floating-Apply.md)
and `../Releases/PESUDA.AI-Android-APPLY-candidate.apk`. Real-app device
compatibility remains to be tested.

## Current delivery: live speech and Android long-press Close

Current cloud clients record locally while connecting, stream speech through
GPT-Live-Transcribe, then return reviewed English. Turn off Live transcription in
account/More settings for the recorded Groq speech trial. Android **0.3.14 / code
17** adds **hold floating mic → Close / Cancel**. Close disables the floating mic
and shake until enabled again, preserving account/settings. This menu is Android
only; Windows retains its existing tray/right-click Exit command.

See the [complete Android and Windows functionality report](../Reports/PESUDA-Complete-Functionality-Report.md)
for delivery files, every user workflow, verification and remaining device checks.
The [live report](../Reports/PESUDA-Live-Transcription.md) records the startup-delay
fix and actual synthetic transport evidence. Historical setup notes follow.

## Earlier: Windows cloud voice and Android shake recovery

Windows now supports **Continue with Google** and the same Supabase cloud backend as Android. Cloud mode keeps the OpenAI key on the server and automatically refreshes the user's session. See [Windows cloud setup](docs/WINDOWS-CLOUD.md). Android 0.3.11 smooths the floating microphone edge with native drawing and includes the 0.3.10 wake/shake recovery. See [smooth icon update](docs/ANDROID-SMOOTH-ICON.md) and [Android update](docs/ANDROID-SHAKE-RECOVERY.md).

The older local-backend instructions below are for the optional advanced mode.

## Earlier Android: compact glossy panels (0.3.8)

Short English results now shrink to their content. Smaller rounded button faces retain comfortable touch areas, with adaptive width, large-text reflow and subtle gloss in light/dark mode. Existing sign-in, cloud voice processing and shake/idle behavior are preserved. Install the current `android/FlowType-Android.apk` over the existing app. See [compact Android setup](docs/ANDROID-COMPACT-GLOSS.md).

## Existing appearance: Sage Mist with the refined voice mark

Android and Windows use a refined sage microphone. Windows now draws the floating icon with smooth per-pixel transparency and opts in to per-monitor DPI scaling. The earlier editor/window-handle fix remains in place. Use the Premium setup executable so the display configuration is installed with the app. See [refined icon setup](docs/PREMIUM-ICON.md).

## Android 0.3.4: mini recorder and idle hide

Recorder/result panels are smaller again. The mic hides after 30 seconds without icon interaction and can be revealed by another shake. Recording and results are not closed by the icon timer. Tone styles are available in the small result-header menu. See [mini APK setup](docs/ANDROID-MINI.md).

### Compact side mic

The mic is smaller and the recorder/result popup opens beside its tapped location. The icon appears on enable, returns after recording and remembers its dragged position. Shake uses gravity-filtered movement with faster screen-on sampling. See [compact APK setup](docs/ANDROID-COMPACT.md).

### First-open permissions

Install `android/FlowType-Android.apk`. The first open shows a single access-setup flow for microphone, Android 13+ notifications and floating-icon settings. Denied access does not loop prompts. The main screen keeps manual credentials and keyboard tools under More settings. See [permissions and installation](docs/ANDROID-PERMISSIONS.md).

### Google sign-in and shake

**Continue with Google** is included in the new APK. Configure the Google provider and mobile callback once: [Google setup](docs/GOOGLE-SIGN-IN.md). The owner has enabled Google; public Auth settings confirmed this on 29 October 2026. Real-account consent and return-to-app still need a phone test. Email sign-in remains available.


Install `android/FlowType-Android.apk`. The current APK uses the deployed Supabase cloud backend, with a shake-to-reveal floating microphone and a compact dark recorder/result card. Create/confirm an app account, sign in, accept processing, allow microphone and floating icon, then enable shake. The server owner has saved `OPENAI_API_KEY`; public health confirmed its configuration presence. Live speech/model access still needs phone testing. See [current APK setup](docs/ANDROID-SHAKE-SUPABASE.md). The optional keyboard provides reviewed insertion; the floating card offers Edit and Copy. No PC is needed.

## Start here: Windows demo

1. Install **Node.js 22 or later**. There are no backend packages to install.
2. Double-click `Start-Backend.cmd`. It creates a private `backend/.env` with a random authentication secret and starts the server on loopback port 8787. Keep that terminal open.
3. Double-click `Create-Session.cmd`. Copy the printed token. It expires after one hour; generate another when needed.
4. Open `windows/FlowType.exe`. It starts as a small floating button at the screen edge; click it to open the result window. See [floating Windows mode](docs/FLOATING-WINDOWS.md). The included executable was built from the accompanying source. It is unsigned. You can rebuild it with `windows/Build.cmd` and inspect the source first. Respect your device's application and organizational policies.
5. For initial manual setup, press **Ctrl+Shift+Comma** to open the connection dialog. Use server URL `http://localhost:8787`, paste the session token, and save. Existing provisioned connections load automatically. Accept the cloud-processing disclosure when starting the first recording.
6. Open a normal text field in Notepad, click its insertion point, then press **Ctrl+Alt+Space**. Record a short clip; press the shortcut again or click **Stop recording**.
7. Review the result and click **Paste to app**. FlowType refocuses and checks the original field before inserting. If focus/accessibility is unavailable, use **Copy text** explicitly. See [the simple Windows interface](docs/WINDOWS-UI.md) for the UI-only update and timing details.

**Demo mode returns the same fixed sample regardless of what you say. It does not perform speech recognition and never calls OpenAI.** Every client labels this state. Use the sample to exercise the interface, authentication, review, and insertion flow. Switch to live mode below for real speech.

Optional browser preview: open [localhost:8787](http://localhost:8787), add the token in Connection settings, accept the disclosure, and choose **Try the sample**. The browser preview copies text; native clients provide cross-app insertion.

## Enable real speech recognition

Stop the backend, edit its private `backend/.env`, and set:

```dotenv
DEMO_MODE=false
OPENAI_API_KEY=your_server_only_key
STT_MODEL=gpt-transcribe
CLEANUP_MODEL=gpt-6.1-terra
REWRITE_EFFORT=none
```

Restart `Start-Backend.cmd`. The server uploads recordings to OpenAI's Transcriptions API, then sends every non-empty transcript to the Responses API for grammatical English output. **Faithful English** preserves detail and tone; **Clean English** also removes disfluencies; **Professional English** polishes the tone. The original speech language is auto-detected, including mixed-language speech. Model access is account-dependent; both names are configurable. See [verified sources](docs/SOURCES.md).

Optional Groq speech trial: save a server-only `GROQ_API_KEY` and set `STT_PROVIDER=groq`. Audio then goes to Groq Whisper Large v3 Turbo; English rewriting stays on OpenAI. Keep `STT_PROVIDER=openai` for the original speech service. Free-tier rate limits do not trigger automatic paid fallback. See [trial setup and validation](../Reports/PESUDA-Groq-Trial.md).

Updated Windows and Android 0.3.13 cloud clients default to live recognition with `gpt-live-transcribe` while speaking, through the authenticated `flowtype-live` relay. Recording starts locally while cloud setup runs in parallel; opening audio is buffered in memory until readiness. English rewriting keeps the existing model and Fast mode. Install the updated client to use this path; earlier clients retain their installed recording behavior. The live toggle in account/More settings returns to the recorded-speech backend. Live speech costs $0.017/audio minute, plus English rewriting. See [live setup, validation and limits](../Reports/PESUDA-Live-Transcription.md).

In backend mode, only the backend receives the provider API key; Windows and Android clients use expiring session tokens. Android also offers a personal phone-only mode: the owner enters their own OpenAI key in the app, stored encrypted with Android Keystore. Never bundle a real key inside an APK or commit `.env`. See [phone-only setup and its security boundaries](docs/ANDROID-STANDALONE.md).

## Android setup

**Current APK:** Supabase cloud mode is the default. Follow [shake shortcut and cloud setup](docs/ANDROID-SHAKE-SUPABASE.md). Advanced personal-key mode remains available without a PC.

The build/development and optional backend-mode instructions below are for source work or advanced server connections.

Prerequisites: Android Studio with **JDK 17**, Android SDK **35**, and **Gradle 8.12**. The project pins Android Gradle Plugin 8.9.2 and Kotlin 2.1.20. Minimum OS: Android 8.0 / API 26. A signed debug/test APK is included at `android/FlowType-Android.apk`. See [APK installation and backend setup](docs/ANDROID-APK.md). It has been compiled and checked, but microphone behavior still needs physical-device validation.

1. Open `android/` as a project in Android Studio. This archive omits the Gradle wrapper binary. With Gradle 8.12 installed, first generate the standard wrapper:

   ```text
   cd android
   gradle wrapper --gradle-version 8.12
   ```

   Sync the project, then run the `app` debug configuration on a physical phone. Command-line alternative: `gradlew.bat assembleDebug` on Windows. The APK appears under `android/app/build/outputs/apk/debug/`.

2. For local development, connect a physical phone by USB with USB debugging authorized:

   ```text
   adb reverse tcp:8787 tcp:8787
   ```

   Use `http://127.0.0.1:8787` in the Android app. For the Android emulator use `http://10.0.2.2:8787`. Microphone behavior must be tested on physical hardware. Demo mode stays bound to the PC's loopback interface.

3. Legacy backend URL/token mode is available in the source client. The current setup screen defaults to Supabase or Advanced personal-key mode; sign in or save a personal key, accept processing and grant microphone permission. Enable FlowType in Android keyboard settings, then choose it as the current keyboard.
4. Open a text field in another app. Tap **Record**, then **Stop & transcribe**. Review the English text, then choose **Insert text**.
5. The globe button switches keyboards. Space, backspace and the field's editor action are provided. FlowType is a voice-first keyboard; it does not yet include a full QWERTY layout.

Debug builds allow HTTP only to the loopback/emulator hosts checked by the client. Release builds require HTTPS. For a remote phone/server, deploy the backend behind HTTPS; never expose the demo backend publicly.

## Windows behavior and limits

Optional automatic sessions for the existing Windows installation: the one-step updater's `--auto-session` mode connects the app without displaying or pasting tokens. It renews one-hour access tokens automatically during a seven-day connection period. See [automatic session setup and boundaries](docs/AUTO-SESSION.md).

- Uses native WinForms, WinMM PCM recording, `RegisterHotKey`, UI Automation focus checks, and Unicode `SendInput`. No third-party runtime packages are required. Windows 10/11 with .NET Framework 4.8 is the intended environment.
- Recording begins only after a deliberate button/shortcut action and acceptance of the disclosure. Windows controls desktop microphone access in Settings → Privacy & security → Microphone. There may be no per-app permission dialog. Clips stop at 60 seconds.
- The shortcut captures a target **before** opening FlowType. The target expires after five minutes. Insertion requires the same window/process and accessible focused element; a changed or protected field blocks insertion.
- Windows input privilege rules block injection into higher-integrity/elevated applications. Secure desktops, protected fields, remote applications and apps with incomplete accessibility support may not work. Use the explicit Copy action when appropriate. Do not run as administrator to evade these limits.
- No Enter or Tab shortcuts are synthesized. Line breaks/control characters are flattened for direct insertion to avoid submitting a message. Copy preserves the preview's original formatting.
- A successfully inserted clip clears the local preview and hides the window. The global shortcut opens it for the next clip. In floating mode, X hides the panel and cancels active recording; use the tray/right-click **Exit PESUDA.AI** command to quit. If another app owns the shortcut, an error is shown; close that app and restart FlowType or use Record/Copy.
- Unicode insertion supports UTF-16 surrogate pairs. Some apps may interpret generated text differently. The UI does not submit messages automatically.

## Commands without the Windows shortcuts

Run from `backend/`:

```text
node scripts/setup.mjs
node --env-file=.env scripts/token.mjs
node --env-file=.env src/main.mjs
```

Run tests in a separate terminal:

```text
node --test test/server.test.mjs
```

The default tests exercise the actual request handler in process. To run the same assertions through real HTTP on a machine that permits loopback networking, in PowerShell:

```powershell
$env:FLOWTYPE_HTTP_TESTS = 'true'
node --test test/server.test.mjs
Remove-Item Env:FLOWTYPE_HTTP_TESTS
```

`npm run setup`, `npm run token`, `npm start`, and `npm test` are equivalent conveniences. On Windows with script execution restrictions, use `npm.cmd` or the direct Node commands.

## Project map

| Path | Contents |
| --- | --- |
| `windows/` | Compiled app, C# source, rebuild command, core checks and optional .NET project |
| `android/` | Launcher/settings activity, IME service, microphone lifecycle, API client and Keystore token storage |
| `backend/src/` | Authentication, bounded HTTP handling and real speech/cleanup adapter |
| `backend/public/` | Responsive browser UI and microphone preview |
| `backend/test/` | Authentication, validation, quota, fallback and provider contract tests |
| `docs/ARCHITECTURE.md` | Stack, flows, UI/state design and implementation roadmap |
| `docs/API.md` | Client/server contract |
| `docs/PRIVACY-SECURITY.md` | Data flow, controls, retention boundaries and deployment gates |
| `docs/VALIDATION.md` | What was verified and remaining device tests |
| `deploy/` | Container and HTTPS reverse-proxy examples |

## Verification status

- Windows executable: **compiled successfully**. Core checks passed for native structure layouts, WAV encoding, Unicode event construction, endpoint validation and JSON handling.
- Backend/cloud: **68 tests passed** on 2 November 2026. Automated provider-contract tests use stubs; separate actual synthetic live transport evidence is recorded in the live report.
- Windows microphone capture and cross-app insertion: source implemented; interactive end-to-end testing remains.
- Android: APK is compiled with the local JDK/Android SDK; unit tests, lint, signature and alignment checks are covered in the complete functionality report. Physical-device testing remains.
- Browser visual and microphone testing: remains. The browser is a convenience preview, not the Windows application.

This is a private-alpha implementation. Public distribution work is listed in the roadmap; it includes device coverage, provider evaluations, account/session lifecycle, signing, monitoring and store disclosures.

## Incremental English preview

The included Windows build displays English text as it arrives after speech recognition, with separate speech/rewrite timings. Android supports the same protocol. Current cloud clients also display provisional live speech during recording; see the [live report](../Reports/PESUDA-Live-Transcription.md) for measured synthetic results and their limits. The older optional local-backend updater's `--streaming-preview` mode and setup are documented in [streaming preview](docs/STREAMING-PREVIEW.md).
