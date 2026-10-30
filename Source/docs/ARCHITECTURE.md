# Architecture and implementation plan

## Android 0.3 Supabase and floating recorder

The current default phone flow is: sign in via Supabase Auth → shake foreground service reveals a draggable mic → tap opens visible CaptureActivity → MediaRecorder AAC/M4A → authenticated Supabase Edge Function → OpenAI transcription → streamed English cleanup → editable result → explicit Copy. The optional IME commits reviewed text through InputConnection. No PC is needed. Personal-key mode remains an optional advanced fallback.

The screen-on accelerometer service is declared specialUse and shows a notification. It never records audio. Screen-off/lock unregisters the sensor and cancels capture. There is no boot receiver, wake lock, accessibility service or ambient microphone. A capture state/generation gate prevents cancelled, partial or stale requests from becoming final results. Tone changes rewrite the transcript without another speech request. Manual edits become the source for later tone revisions.

The edge function independently verifies the user JWT through Supabase Auth, requires a confirmed allowlisted email and applies database-backed per-user quotas (12/minute, 250/day) before provider calls. verify_jwt=false is intentional because verification occurs in the function and supports asymmetric user JWTs. Public publishable settings are in the APK; OpenAI credentials remain in secrets. RLS plus revoked table privileges prevent client access to request counters. Recordings/transcripts are processed in memory and not inserted into the existing transcriptions table.

Android 0.2.0 also includes a personal phone-only mode that calls OpenAI directly using an owner-supplied, Keystore-encrypted API key. The backend-centric flows below describe server mode. See [phone-only setup and security boundaries](ANDROID-STANDALONE.md).

## Product scope

FlowType is a voice-first text input tool for Windows and Android. Users deliberately record, choose a cleanup style, review the transcript, and insert it into an existing text field. There is no ambient listening, screen capture, accessibility-service scraping, or automatic message submission. iPhone support is outside this version's scope.

## Stack

| Layer | Choice | Reason |
| --- | --- | --- |
| Windows | C# 5 / .NET Framework 4.8 / WinForms | Native Windows integration, builds with the included system compiler, small executable |
| Recording on Windows | WinMM `waveIn*`, PCM 16-bit mono 16 kHz | Dependency-free MVP recording, memory-only WAV upload |
| Windows insertion | Global hotkey + UI Automation + Unicode `SendInput` | Capture the target, review locally, check focus before typing |
| Android | Kotlin, platform Activity/View UI, `InputMethodService` | Android IME directly owns the active input connection |
| Recording on Android | `MediaRecorder`, AAC in M4A | Compact native recordings with explicit runtime permission |
| Backend | Node.js 22 standard library | No package-install requirement; shared API and provider credentials |
| Speech | OpenAI Transcriptions API; configurable model | Real recorded-audio transcription with language detection |
| Cleanup | Responses API; `store:false` | Translation and grammar correction into English in every style |
| Auth | Server-issued HS256 JWT, one-hour CLI sessions | Private alpha provisioning; no provider key in clients |
| Secrets | Windows DPAPI / Android Keystore / backend environment | OS-protected client token storage and server-only provider key |
| Deployment | Container + Caddy HTTPS edge | TLS termination, request size cap, loopback upstream |

## Data flow

```mermaid
flowchart LR
  WA[Windows hotkey and recording panel] -->|WAV + session token| API[Shared authenticated API]
  IME[Android visible IME] -->|M4A + session token| API
  API -->|audio, server key| STT[Speech recognition]
  STT -->|raw transcript| API
  API -->|source transcript only| AI[Cleanup]
  AI --> API
  API --> REVIEW[Local preview + original transcript]
  REVIEW --> WIN[Windows: focus check + SendInput]
  REVIEW --> AND[Android: InputConnection.commitText]
```

There is no application-text context sent upstream. Each clip is independent; the server has no transcript database. Audio is buffered in memory on Windows and the backend. Android uses a private temporary cache file removed on completion/cancellation; abandoned files are purged the next time the launcher opens.

## UI and state design

The browser preview uses a cream/green workspace with a capture panel and a text preview. Native apps provide the same choices using native controls.

1. **Setup:** server URL, session token, clear cloud disclosure, microphone permission guidance. Android additionally links to enable/choose keyboard settings.
2. **Ready:** record button, English style (Clean, Faithful, Professional). Windows shows the captured target; Android disables voice in password/private fields.
3. **Recording:** visible recording state, explicit stop, 60-second cap. Android immediately cancels on IME hide/input changes. Windows records until deliberate stop/cap/close.
4. **Processing:** double recording/insertion blocked, bounded upload, cancellable connection, retryable error.
5. **Review:** English text with source available for reference; demo and conversion-error warnings visible. Windows preview is editable; Android inserts the English result.
6. **Insert:** explicit action. Android commits through the current input connection; Windows restores/checks the original field then sends Unicode text events. Successful insertion clears the preview.
7. **Error:** permission denied/revoked, microphone busy, expired token, rate limit, network timeout or speech failure. English-conversion failure retains the source for reference and returns an empty English preview with a warning.

Windows target access is checked locally; no focused text is read. UI Automation support varies, so insertion is deliberately conservative. Protected-target detection depends on the target app exposing correct accessibility metadata. Password/private input on Android is identified from `EditorInfo`; apps must correctly label fields.

## Implemented MVP slice

- Both native client source projects; a compiled Windows executable.
- Session provisioning, token validation and secure client token storage.
- User-controlled capture and a 60-second client limit.
- 8 MiB audio cap, format signature checks and bounded uploads.
- Actual speech/cleanup API adapters and a distinct offline fixture mode.
- Preview, original transcript recovery and explicit cross-app insertion.
- Local browser preview, deployment examples and automated request-handler checks.

## Next implementation milestones

| Milestone | Work | Acceptance criteria |
| --- | --- | --- |
| 1. Hardware validation | Android build, microphone tests on multiple OS/OEM versions; Windows field/focus testing | Complete `VALIDATION.md` device matrix, including revocation, cancellation and target changes |
| 2. Speech quality | Test supported languages, code switching, accents, silence, names, numbers and dictated instructions | English output across source languages; reviewed factual preservation; define quality/latency targets from measured results |
| 3. Input polish | Android text editing/QWERTY; compact Windows panel/tray, shortcut configuration, audio-device selection | Accessible controls, no shortcut conflicts, reliable field actions and Unicode deletion |
| 4. Account lifecycle | Identity provider login, short access tokens, refresh rotation, revocation, per-account daily budget | Stolen sessions revocable without rotating every user's secret; no public mint endpoint |
| 5. Production operations | Persistent distributed quotas, per-user spend caps, metadata-only monitoring, dependency/runtime patching | Horizontal replicas share limits; provider spending bounded; no audio/text in telemetry |
| 6. Distribution | Windows signing/installer/update mechanism; Android release signing; permission/privacy disclosures | Signed artifacts tested on clean installations; public retention policy matches actual configuration |
| 7. Optional improvements | VAD, silence rejection, streaming transcription, custom vocabulary and opt-in local STT | Each adds measurable benefit without background listening or hidden retention |

Audio capture remains stop-to-transcribe. English rewrite output can stream incrementally into the Windows and Android source clients after recognition completes; continuous live-audio transcription is not implemented. Local/on-device STT, login, subscription billing, history synchronization, and production analytics remain separate milestones.

## Google OAuth (0.3.1)

MainActivity checks public Supabase provider availability and launches the browser only after a foreground tap. GoogleSignInFlow produces S256 PKCE and random callback state, stored encrypted by Settings. GoogleSignInActivity accepts only the app callback, validates/consumes the transaction and exchanges the code using the verifier. The existing cloud session client handles later refresh. Google provider configuration stays in Supabase Auth, with no extra runtime Android dependency. See GOOGLE-SIGN-IN.md.

## First-open access (0.3.2)

MainActivity preserves its existing launcher component and routes new/upgraded installs to AccessSetupActivity until its introduction is completed or skipped. Later launches open the main screen directly. AccessSetupPolicy separates required microphone/overlay access from optional notifications and makes runtime-denial progression explicit. AccessSetupActivity makes one grouped runtime request per setup pass, persists in-progress state across recreation, rechecks special settings grants on return and pauses on denial. It never starts recording or the shake service. AccessSetupPreferences stores only introduction/request booleans separately from encrypted credentials. MainActivity offers a repair route and hides optional technical fields under More settings.

## Compact anchored capture (0.3.3)

ShakeOverlayService records the actual mic center in normalized screen coordinates before launching CaptureActivity. FloatingPanelHost measures the compact content and uses FloatingPlacement to position it beside that anchor within the usable display. Panels can scroll if their content exceeds available height. A same-process close callback and generation gate restore the icon without allowing stale close/timer events to reopen another capture. Screen-off, lock and explicit stop retain their existing cancellation behavior. Accelerometer samples use sensor timestamps and a low-pass gravity estimate; a normalized opposite-peak gate handles deliberate motion.

## Icon inactivity and mini panels (0.3.4)

IconIdleState uses monotonic elapsed time for a 30-second visible-icon deadline. A single Handler callback removes only the overlay; the foreground service and sensor registration remain enabled. Pointer-down suspends the timer and pointer-up/cancel starts a fresh deadline. Starting capture removes the icon and cancels its deadline; returning from capture starts a new one. Screen/user-present broadcasts resume sensing without revealing an idle-hidden icon. FloatingSizes defines 200dp recorder and 260dp result/error widths. Result tones are in a small PopupMenu with busy-state gating.
