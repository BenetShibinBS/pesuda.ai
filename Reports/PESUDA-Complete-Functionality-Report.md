# PESUDA.AI — Android and Windows functionality report

Report date: **2 November 2026**. Brand: **PESUDA.AI — Nee Pesu. Naan Ezhuthuren.** The existing sage green theme is retained.

The current Android update adds **long press → Close / Cancel** to the floating microphone. **Close disables the floating mic and shake shortcut until explicitly enabled again.** Windows retains its existing controls and behavior. This report separates implemented features, automated verification and remaining physical-device checks.

## Delivery

| Item | Current delivery |
| --- | --- |
| Android | **0.3.14 / version code 17**, [PESUDA.AI-Android.apk](../Releases/PESUDA.AI-Android.apk) |
| Versioned Android package | [FlowType-Android-0.3.14.apk](../Releases/FlowType-Android-0.3.14.apk) |
| Windows installer | [PESUDA.AI-Windows-Setup.exe](../Releases/PESUDA.AI-Windows-Setup.exe), unchanged by this Android update |
| Windows executable | [FlowType.exe](../Source/windows/FlowType.exe), unchanged by this Android update |
| Source repository | [Private PESUDA.AI repository](https://github.com/BenetShibinBS/pesuda.ai), branch `feature/pesuda-branding` |
| Supported platforms | Android 8.0+ / API 26, target API 35; Windows 10/11 with .NET Framework 4.8 |

Install the Android APK over the existing app to retain settings. Its package ID remains `com.flowtype.app` and the existing debug/test signing certificate is retained. This is a private-alpha APK, not a Play Store release. Installer and APK binaries are local delivery files, excluded from Git; source, tests and reports are backed up in the private repository.

## Android: new long-press and Close behavior

1. Enable **Shake shortcut** in PESUDA.AI and locate the floating mic.
2. Hold the mic without dragging. Android's system long-press timeout opens a sage menu with **Close** and **Cancel**. Releasing your finger after the hold does not begin recording.
3. Choose **Close** to remove both overlays, stop shake sensing and the shortcut foreground service, remove its ongoing notification and save the shortcut as disabled. Pending icon timers and stale capture callbacks cannot restore it.
4. Choose **Cancel**, tap outside, or tap the mic again to dismiss the menu while keeping the shortcut enabled. Its normal 30-second idle timer resumes after dismissal.
5. To use the floating shortcut again after Close, open PESUDA.AI and tap **Enable shake shortcut** or **More settings → Show mic now**.

Close preserves sign-in, processing consent, personal keys and other settings. It does not uninstall the app or disable the optional keyboard. The main **Start recording** button remains usable when setup is complete. Closing the app screen or waking the phone does not automatically re-enable a shortcut explicitly closed by the user.

| Gesture or event | Android result |
| --- | --- |
| Short tap | Opens the recorder using the existing capture flow |
| Hold without moving | Opens Close / Cancel; no microphone capture is requested |
| Drag beyond touch slop | Cancels pending long press, moves the mic, then snaps it to a screen edge |
| Release after a long press | Keeps the menu open; does not record |
| Cancelled touch | Clears the pending hold without recording |
| Close | Turns off the floating shortcut and shake monitor persistently |
| Cancel / outside tap | Dismisses the menu and keeps the shortcut enabled |
| Screen off / lock | Removes overlays and pauses shake sensing; enabled monitoring can resume after unlock |
| Rotation | Dismisses the menu and repositions the mic inside the display |
| Service destruction | Removes menu, mic, callbacks and sensor registration |

The menu reuses the app's sage palette and button components, with at least 48dp action targets and a descriptive accessibility long-click action. It adds no permissions, dependencies, API requests or cloud charges.

Automated native Android rendering of the new menu, inspected after the build (not a physical-device screenshot):

![Android sage Close and Cancel menu](PESUDA-Complete/android-close-menu.png)

## Android functionality

| Area | Implemented functionality |
| --- | --- |
| First-open setup | Guided microphone, floating-overlay and Android 13+ notification access; denied permissions do not loop prompts |
| Account | Google sign-in with PKCE, optional email sign-in/account creation, confirmation-dependent access, automatic cloud session refresh, local sign-out |
| Consent | Explicit acceptance before cloud processing; local consent can be removed in settings |
| Recording entry points | Main app Start recording, floating mic, optional PESUDA.AI keyboard |
| Floating shortcut | 48dp mic, draggable position, edge snapping, saved anchor, 30-second idle hide, shake-to-reveal, new long-press Close menu |
| Shake behavior | Reveals the mic only; does not start recording. Sensor monitoring is limited to enabled, interactive/unlocked operation, with wake/recovery handling |
| Notification | Ongoing shortcut notification offers **Show icon** and **Turn off** |
| Recording panel | Compact waveform/timer, 60-second cap, Cancel and Stop targets; live status distinguishes connecting from ready |
| Live cloud speech | Local recording starts while the cloud connects; bounded PCM buffering, provisional transcript while speaking, final English after Stop |
| Recorded speech | Turn live mode off to use the existing recorded upload pipeline |
| Result card | Review English, **Edit**, **Copy**, close, and Neutral / Casual / Formal tone menu; choosing another tone makes a separate rewrite request |
| Floating-card insertion | Explicit copy to clipboard, then manual paste in the destination app; no automatic overlay injection |
| Optional keyboard | Clean / Faithful / Professional English; Record / Stop; preview; explicit **Insert text**; keyboard switch, Space, backspace and editor action |
| Keyboard protections | Voice disabled for password/private/no-personalized-learning fields; switching input targets or hiding the keyboard cancels its session |
| Personal-key mode | Optional direct OpenAI recorded speech using the user's own API credits; local secret values encrypted with Android Keystore; cloud live toggle is not used in this mode |
| Settings | Enable/show/turn off shortcut, live toggle, permission setup, keyboard setup, microphone-off design preview, sign-out, delete saved keys and sign-in |
| Cleanup | Cancel releases microphone/network resources; temporary recordings are deleted by normal completion/cancellation cleanup; startup also clears matching stale dictation cache files |

The floating recorder itself cannot determine whether the underlying app has a password field. The password/private-field gate above applies to the optional keyboard, which receives Android editor metadata. Users should deliberately select suitable destinations before recording or copying.

## Windows functionality

| Area | Implemented functionality |
| --- | --- |
| Setup and appearance | Native WinForms app and installer, existing sage light/dark colors, PESUDA wordmark/tagline, smooth transparent floating icon and per-monitor DPI support |
| Account | Google sign-in, browser return handling, encrypted local session storage and automatic renewal; account/disconnect controls |
| Recording entry points | **Start recording** button or global **Ctrl + Alt + Space**; shortcut toggles Start/Stop |
| Microphone | Native PCM recording, immediate local capture while live cloud setup runs, 60-second cap |
| Live cloud speech | Provisional transcript while speaking, bounded queued audio while connecting, canonical English finalization after Stop |
| Recorded speech | Account setting turns live mode off and restores the recorded-speech service |
| Writing styles | **Clean English**, **Faithful English**, **Professional English** |
| Review and copy | Editable English preview and explicit **Copy text**; provisional/processing output cannot be copied or pasted as a final result |
| Paste to app | Captures the destination before opening the panel; checks window/process and focused UI Automation element, protected fields and target expiry before Unicode insertion |
| Insertion boundaries | Target expires after five minutes. Windows privilege restrictions and inaccessible/protected fields can prevent insertion. Direct insertion flattens control characters and does not send Enter/Tab or submit a message; Copy preserves preview formatting |
| Floating icon / tray | Open PESUDA.AI, move button to right edge, explicit **Exit PESUDA.AI**; draggable floating mic |
| Window close | X hides the floating-mode panel and cancels active recording/live work. Use **Exit PESUDA.AI** from the existing tray/right-click menu to quit |
| Cancellation | Cancels microphone/cloud work and clears provisional text; stale session completion is prevented from overwriting a newer session |
| Timings | Total is client Stop-to-final wait. English is server rewrite duration; Speech is the remaining interval, including outstanding connection/finalization/transport |
| Advanced mode | Existing optional local Node backend / endpoint-session configuration remains supported |

**The Android long-press menu is not added to Windows.** Windows retains its existing right-click/tray Exit option. Technical executable, installation and callback identifiers remain unchanged for compatibility.

## How speech becomes English

1. A deliberate Record action opens the local microphone after setup/consent checks. In cloud live mode, networking proceeds in parallel.
2. The client authenticates to the Supabase live relay. Server authentication, confirmed-user allowlist and shared usage quota are checked before provider connection.
3. Mono 24kHz PCM16 audio streams to **`gpt-live-transcribe`** after relay/model readiness. Until then, a memory buffer holds up to **16 seconds / 768,000 bytes**. Overflow fails rather than silently dropping opening speech. No audio is forwarded before readiness.
4. Provisional speech can appear while recording. Stop drains accepted queued audio in order and commits the recording. Only the transcript matching the canonical committed item is accepted for rewriting.
5. The existing **`gpt-6.1-terra`** English rewrite runs with reasoning effort `none` and the approved **Fast** service tier. The prompt aims to retain meaning, names, numbers, questions and negation. Results still need review.
6. Final English unlocks the relevant explicit Copy, Paste or Insert action. Cancel aborts network work and clears buffered/provisional content.

Each recording is capped at **60 seconds**. There is no automatic reconnect, replay or paid provider fallback after a failed live request. Very short recordings can still wait for connection setup after Stop; starting the mic immediately removes the need to stay silent during setup, but does not eliminate network latency.

| Processing choice | Speech | English rewrite | How selected |
| --- | --- | --- | --- |
| Cloud live | OpenAI `gpt-live-transcribe` | OpenAI `gpt-6.1-terra`, Fast | Live transcription enabled; default in current cloud clients |
| Cloud recorded trial | Groq `whisper-large-v3-turbo` | Same OpenAI rewrite | Turn live off in account / More settings |
| Recorded OpenAI rollback | `gpt-transcribe` | Same OpenAI rewrite | Server owner changes recorded service `STT_PROVIDER=openai` |
| Android personal key | Existing direct recorded OpenAI path | Direct OpenAI rewrite | More settings → Use my own OpenAI key |
| Optional local backend | Server-configured recorded provider | Server-configured rewrite | Advanced endpoint/session setup |

Malayalam, Tamil and English are configured live language hints. Real Malayalam/Tamil/mixed-language accuracy has not yet been established by the synthetic English verification.

## Cost and speed

The live mode price displayed in the app is **$0.017 per audio minute**, with English rewriting charged separately. At that rate, 60 minutes of speech is **$1.02 before rewriting, taxes or currency conversion**. The approved Fast tier increases rewrite token charges; it does not make speech free. A Groq free-plan speech trial also does not make the OpenAI English rewrite free. The new Android Close menu makes no provider calls.

Current pricing and billing depend on the provider/account. See the [official live model page](https://developers.openai.com/api/docs/models/gpt-live-transcribe) and [the existing Fast rewrite report](PESUDA-Rewrite-Speed.md). No new speech or rewrite model/tier is enabled by this Android update.

Previously verified on 2 November through the actual Windows client and deployed live relay:

| Synthetic English check | Observed result | Interpretation |
| --- | --- | --- |
| Generated fixture streamed approximately in real time | Provisional transcript arrived before Stop; post-Stop Speech **837ms**, English **2691ms**, Total **3529ms** | One successful sample; not a latency benchmark |
| Whole generated fixture queued before connection; Stop before readiness | Opening words preserved; client wait **7719ms** | Deliberate early-Stop stress case validating FIFO buffering, not normal-use timing |

The sample retained the name and negation in “Please do not deactivate Maya's account. Send the code again.” One speech output changed “the code” to “a code”; the final rewrite restored “the code.” Live recognition/rewrite can still change wording. Neither test used a microphone or private recording. Full details are in [the live transcription report](PESUDA-Live-Transcription.md).

## Data, authentication and operational limits

- Cloud provider credentials stay in server secrets; apps use the public Supabase key and the user's authenticated session. Live JWTs travel in headers, not URLs. Android personal-key mode is the explicit exception using the owner's separately entered, encrypted local key.
- Google sign-in uses PKCE; Android local secrets use Keystore and Windows cloud state uses DPAPI. Sign-out/deleting local keys and closing the shortcut are different actions.
- Cloud usage limits share the existing database counter: **12 requests per minute and 250 per day**. A tone change is additional processing and can consume quota/cost.
- PESUDA.AI does not maintain transcript history or log/store live audio/transcripts in its database; recorded clients use temporary audio files with cleanup. This is an application behavior statement, not a claim about provider retention or a guarantee against all OS/crash artifacts.
- Relay inputs, audio duration/chunks/buffers, transcript lengths and finalization time are bounded. Provider errors are sanitized. Clients cannot select arbitrary upstream URLs, controls or premium tiers.
- The live relay and recorded service remain separate. Earlier deployment record: `flowtype-live` version 2; recorded `flowtype` version 12. This Android-only change does not deploy backend code, change secrets, change quotas or migrate the database.

## Verification for this update

| Check | Result and scope |
| --- | --- |
| Android build | `assembleDebug`, `testDebugUnitTest`, `lintDebug` passed with the existing offline Gradle/JDK/SDK toolchain |
| Android automated tests | **121 passed, 0 failures/errors/skips**: 110 retained checks and 11 new gesture/menu/lifecycle checks |
| New gesture coverage | Long hold/release without recording, short-tap capture/restore, drag cancellation/edge snap, cancelled touch, Cancel/idle restart, outside dismissal, Close stopping sensors and blocking wake/stale restore, explicit re-enable, screen-off cleanup, rotation and accessible long-click/button rendering |
| Android lint | **0 errors, 79 warnings**; includes accessibility analysis of custom touch handlers, localization, RTL, drawing and existing configuration warnings. This is a successful lint gate, not a warning-free audit |
| APK verification | v2 signature and alignment passed; app label PESUDA.AI; `com.flowtype.app`, version 0.3.14/code 17, min API 26/target 35; no private key/configuration files packaged |
| Signing compatibility | Certificate SHA-256 `7ce0ec249e7657218a3d4c3353890622e8ad7fabe47a3b8a2a4c130388b732b5`, unchanged |
| Backend/cloud | **68/68 tests passed again for this report**; no server source/configuration changed |
| Windows regression boundary | `git diff --exit-code e1f6429 -- Source/windows` passed; executable and installer SHA-256 match the values captured before the Android update |
| Retained Windows verification | Earlier same-day build and all **8** helpers passed: core, cloud auth, loopback sign-in, window lifecycle, floating UI, icon/DPI, rendering and live cancellation/buffering checks. Not rerun for this Android-only source change |
| Real cloud transport | Earlier same-day authenticated Windows handshake and two synthetic-audio tests described above; no extra provider calls needed for the menu |
| Visual inspection | Native-rendered Close menu inspected; both 48dp actions fit inside the panel and use existing sage colors |

Delivery SHA-256 values:

| File | Bytes | SHA-256 |
| --- | --- | --- |
| `Releases/PESUDA.AI-Android.apk` | 1,680,014 | `912ee7df535d9c0e4e5f4ef99472f1a874051300cfaedc5c86e14d32376d7ffd` |
| `Releases/PESUDA.AI-Windows-Setup.exe` | 384,512 | `2583f9eee37ce0eb023b68452d552834b6fa1308dabcffebf22c3ad61293ab31` |
| `Source/windows/FlowType.exe` | 177,664 | `0ab7e5da5cb6aeb428988694f145c1b0c910b69fbc26f31fcc9e4fbed2aa2a68` |

The versioned Android APK, release alias and `Source/android/FlowType-Android.apk` are byte-identical, with adjacent `.sha256` files. Physical-device behavior remains subject to the checks below.

## Installation and everyday use

**Android:** install the 0.3.14 APK over the existing signed build. Open the app, sign in, accept processing and finish requested permissions. Enable the shake shortcut, tap the mic, speak once recording starts, then Stop. Review/edit/copy the English and paste it into your chosen app. Hold the idle floating mic and choose Close when finished with the shortcut. For direct insertion, enable/select the optional PESUDA.AI keyboard, use it in an ordinary text field, review and choose Insert text.

**Windows:** close the installed PESUDA.AI process using its existing Exit command before updating. Run the current installer, sign in and accept processing. Focus an ordinary destination field, use Ctrl + Alt + Space, speak, Stop, review and choose Paste to app. Copy text is available if the destination cannot be safely targeted. X hides the panel; tray/right-click Exit quits the application.

## Remaining device checks and known limits

- Physical Android: install/update compatibility, hold/release/drag under different densities and accessibility settings, touch routing over other apps, screen lock/unlock, notifications and battery restrictions across manufacturers. Automated overlay tests do not replace these checks.
- Physical microphone quality and live latency on both platforms, including slow networks, short clips and background audio contention.
- Malayalam, Tamil and mixed-language accuracy, with names, numbers, negation, questions and domain terminology reviewed against source speech.
- Windows real destination-app insertion and focus changes during live dictation; Android IME insertion in representative apps and private fields.
- Public distribution: release signing and store/distribution requirements remain outside this private-alpha delivery. Existing Android debug signing and Windows unsigned delivery are preserved.

## Source and related reports

- Android shortcut: [ShakeOverlayService.kt](../Source/android/app/src/main/java/com/flowtype/app/ShakeOverlayService.kt); gesture/lifecycle checks: [ShortcutCloseMenuTest.kt](../Source/android/app/src/test/java/com/flowtype/app/ShortcutCloseMenuTest.kt).
- [Live transcription, startup-delay fix and synthetic tests](PESUDA-Live-Transcription.md).
- [Groq recorded-speech trial](PESUDA-Groq-Trial.md), [Fast rewrite](PESUDA-Rewrite-Speed.md), [Inspo refinement](PESUDA-Inspo-Refinement.md), [branding/baseline](PESUDA-Branding-Report.md).
- Build and install entry points: [START-HERE.txt](../START-HERE.txt), [source README](../Source/README.md), [build support](../BuildSupport/README.md).
