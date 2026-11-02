# PESUDA.AI — Android floating APPLY + COPY

Date: **2 November 2026**. Android-only feature candidate based on the verified **0.3.14 / code 17** checkpoint. Existing sage green light/dark styling, package identity and signing configuration are preserved.

## Delivery status

The floating result now supports inline editing, explicit **APPLY** to a validated original field, and independent **COPY** that keeps the edited preview open. APPLY is hidden when a safe target cannot be verified. The user approved adding an optional AccessibilityService after inspection established that none existed in the baseline.

Candidate APK: [PESUDA.AI-Android-APPLY-candidate.apk](../Releases/PESUDA.AI-Android-APPLY-candidate.apk). This is a separate test delivery; the existing stable 0.3.14 APK aliases and Windows installer are preserved. The production version remains **0.3.14 / code 17** while physical-device compatibility is evaluated. No production backend deployment or store publication is performed.

Installation follow-up: the owner reported generic OPPO/Android 16 installation failures. The separate **0.3.15-apply.1 / code 18 non-debuggable APPLY build is now installed and opens on the reported OPPO K13 5G** after restoring the baseline and applying a normal update. Verification remained enabled and data was retained. See [the installation report](PESUDA-Android-Install-Diagnostic.md) for the actual failure code and successful recovery. Voice capture and real cross-app insertion remain untested in that device check.

## Architecture discovered

| Component | Existing responsibility / finding |
| --- | --- |
| `ShakeOverlayService` | Foreground accelerometer monitor and nonfocusable floating mic; tap opens `CaptureActivity`. Long press Close, drag/edge snap, idle hide, wake handling and notification controls remain |
| `CaptureActivity` | Translucent floating recorder/result Activity; existing MediaRecorder or live AudioRecord pipeline, CaptureGate generation checks, cancel/stop/60-second handling and tone rewrite |
| `FloatingPanelHost` | Positions the Activity panel beside the mic, clamps to available display/keyboard area and scrolls when needed |
| `VoiceResultCard` | Existing sage result UI with Edit and Copy; baseline Copy closed the preview. Enhanced with an opt-in inline editor and APPLY/COPY layout for the actual floating workflow |
| `VoiceImeService` | Separate optional Android keyboard; inserts only through its current `InputConnection`. It cannot supply a general external-app target for the floating Activity |
| `Settings`, Google/Auth and speech clients | Existing encrypted credentials, cloud/direct modes, auth and speech conversion. These implementations are unchanged |
| Accessibility / target capture | **Absent in the baseline manifest and source.** The floating workflow retained an on-screen anchor, not an external editable-node target |
| Build/test | Native Kotlin, min API 26/target API 35, Gradle/JDK toolchain, Robolectric/JUnit tests and Android lint; no additional runtime dependency needed |

The clean baseline was commit **`07020de4a1fd921736706798bf5a49abb52eb4e7`**, branch `feature/pesuda-branding`. A separate **`feature/android-floating-apply`** branch was created before source modifications. No existing user changes, history resets or force pushes were involved.

## Optional access and setup

1. Install the candidate APK over the existing app using the same signing identity.
2. Open **More settings → Set up floating APPLY**.
3. Read the disclosure. **Open Android settings** opens the system Accessibility page; explicitly enable **PESUDA.AI floating APPLY** there if desired. The app does not enable the service itself.
4. Return to the external app and select the intended editable text field/cursor before tapping the floating mic.
5. Record and stop normally. Edit the final English directly in the floating preview.
6. Choose **APPLY** for the original field, or **COPY** for manual pasting. Neither recording completion nor opening/editing the preview inserts text.

Leaving access disabled keeps the floating workflow usable through COPY and the existing keyboard. No new dangerous runtime permission is requested. The new service is system-bound using `BIND_ACCESSIBILITY_SERVICE`, with only window-content retrieval, view IDs and relevant focus/window/text events. It requests no gestures, global actions, screenshots or key filtering, and does not claim the accessibility-tool designation.

The disclosure explains selected-field reading, explicit insertion, local session context, password/protected-field blocking, and the Copy/keyboard alternative. Idle accessibility events return immediately without inspecting their source nodes when there is no pending target.

## Target capture and validation

- The deliberate floating-mic tap captures context **before** opening the recorder Activity. Starting from PESUDA.AI's own main screen cannot infer an earlier external field and normally offers Copy only.
- Capture reads the active external root's input-focused node. Password/protected/unknown-input metadata is rejected before retaining its text. No field is selected by guessing labels, view IDs, coordinates or another app's current focus.
- A session retains the original remote node identity, package, window ID, class/view ID, text and UTF-16 selection range in memory. A process-randomized session sequence identifies each recording; no pending target is saved to preferences, disk or the backend.
- At preview display, periodically while ready, and again on the APPLY click, validation refreshes the original node. It verifies the service connection and unlocked screen, original package/window/identity, enabled/visible/editable/focused state, supported `ACTION_SET_TEXT`, nonprotected metadata, unchanged text and selection, and a fresh input-focus node equal to the original node in the original application window.
- Another active external application, different focused field, missing window, stale reference, changed field content/cursor, invalid/unknown selection, service interruption, lock, rotation or expiry blocks Apply. Field context expires after **five minutes** from capture. Structural/pane replacement events are rejected conservatively, even if that means Copy in a particular app.
- The recorder/preview's own focus and editing events are excluded from external-target selection; input-method windows are not treated as replacement application targets. They do not authorize a new target. Every actual insertion still revalidates the original one.
- Cancelling or closing releases the target. A stale Activity's close/rotation cannot release a newer session's target. Service reconnection/recreation invalidates pending access. Recreated recorder Activities do not restore a pending Apply.
- A failed recording releases its target. An explicit Try again creates a fresh session; because the recorder then owns focus, that retry can safely fall back to Copy rather than guessing the previous external field.

## APPLY implementation

For original text `before`, captured selection `[start, end]`, and current edited preview `value`, the action sends:

```text
before[0:start] + value + before[end:]
```

An empty selection inserts at the original cursor. A nonempty selection replaces only that explicitly selected range. Unselected prefix/suffix text is retained exactly; invalid UTF-16/surrogate boundaries and excessive field lengths are rejected.

The single explicit APPLY click consumes the target before the mutation IPC, revalidates once more, and uses `ACTION_SET_TEXT`. A refresh must confirm the expected full field text for success. Supported selection restoration is attempted at the end of the inserted text. The app does not send Enter/Tab, click Send, submit forms, switch to another app, request a different field's focus, or synthesize gestures.

On confirmed success: **Applied**, close the preview and use the existing return-to-mic behavior. On failure or uncertain confirmation: keep every edited word, keep COPY enabled, hide Apply and explain that the destination should be reviewed. Another APPLY attempt is not allowed for that target, even if the platform returned false; the action might already have reached the app and a retry could duplicate text.

There is deliberately **no automatic paste fallback** after an attempted set-text action. Unsupported set-text fields use Copy. Clipboard-based insertion into an inactive external field cannot be verified reliably enough here to justify risking duplicate or redirected insertion. This is the safe Copy fallback requested for unsupported apps.

## COPY and editable preview

- The actual floating result uses an inline `EditText`, keeping the existing sage surfaces, typography, tone menu and close action. The optional keyboard's UI and insertion behavior are unchanged.
- APPLY is the primary sage button; COPY is secondary. When unavailable, only COPY appears, with the relevant explanation, including: **“No editable text field detected. Please select a text box and try again.”**
- Processing/provisional output cannot be edited/applied/copied as final English. Completion unlocks review; no insertion action is triggered by completion.
- COPY reads the editor's current exact text, including whitespace, Unicode and line breaks. It uses the existing sensitive clipboard flag, shows **Copied**, and keeps the preview and edits open. It never calls APPLY.
- Both actions retain at least 48dp touch targets and reflow at larger text sizes. The existing panel host adapts to keyboard/display space. The keyboard does not open automatically merely because a result arrives.

Automated native-rendered previews, visually inspected; these are **not physical-device screenshots**:

| Valid target | Copy fallback | Dark appearance |
| --- | --- | --- |
| ![Sage editable result with APPLY and COPY](PESUDA-Apply/floating-apply.png) | ![Editable result with COPY and no target message](PESUDA-Apply/floating-copy-only.png) | ![Dark sage editable result](PESUDA-Apply/floating-apply-night.png) |

## Supported scenarios and limits

Normal EditText fields and external Compose/browser/messaging/email/document fields can qualify **only when** Android exposes the complete original editable identity, text, selection, focus, window and set-text action required by these checks. WhatsApp, Gmail, Chrome, Messages and Microsoft Word are intended device-test targets, not verified compatibility claims.

Read-only/disabled/hidden/password/platform-sensitive fields, unknown input types, missing selection, inaccessible browser/rich editors, stale nodes and unsupported actions fall back to Copy. Apps can filter or asynchronously alter set-text requests; uncertain results are not retried. Platform access restrictions, Android/OEM behavior and app accessibility metadata remain binding.

`ACTION_SET_TEXT` preserves surrounding **characters**, not a promise to retain rich-text styling, attachments or arbitrary editor state. Older Android versions may expose less sensitivity metadata. Android provides no atomic compare-and-set transaction with another app's UI; validation immediately before the action reduces races but cannot guarantee universal editor behavior. Conservative structural-change handling can make Apply unavailable after navigation/layout changes. COPY remains the recovery path.

## Files changed

| File | Purpose |
| --- | --- |
| `FloatingInsertion.kt` — new | In-memory target/session ownership, expiry, single-attempt Apply and selection composition |
| `FloatingApplyService.kt` — new | Optional service, original-node capture, platform/window validation, protected-field checks, explicit action/confirmation and cleanup |
| `res/xml/floating_apply_service.xml` — new | Minimal service event/capability configuration |
| `AndroidManifest.xml` | Declare system-bound optional service |
| `res/values/strings.xml` | Service label and access disclosure |
| `MainActivity.kt` | Optional setup/disclosure and session token on direct recorder entry |
| `ShakeOverlayService.kt` | Capture a session target immediately before launching the recorder; clean up if launch fails |
| `CaptureActivity.kt` | Editable result, availability refresh, exact Copy, explicit Apply, session cleanup and lifecycle protection |
| `VoiceUi.kt` | Reuse result component with optional inline editing, Apply/Copy actions and fallback explanation; legacy design preview callers remain compatible |
| `FloatingPanelHost.kt` | Keep automatic keyboard opening suppressed; existing placement/inset behavior retained |
| `FloatingInsertionTest.kt` — new | Node/selection validation, exact insertion and session safety tests |
| `FloatingResultApplyTest.kt` — new | Actual recorder result/clipboard actions, fallback, lifecycle, size/night rendering tests |
| `BuildSupport/build_android_apk.py` | Optional `--output` for candidate builds without overwriting stable versioned APKs |
| Report / README / START-HERE | Candidate setup, architecture, verification and delivery links |

Windows code/binaries, backend/Supabase functions and migrations, Google/Auth implementation, encrypted Settings, speech clients, optional keyboard implementation, package ID, Gradle version/signing configuration and production version are unchanged. The only new platform access is the explicitly approved optional service.

## Verification

| Final check | Result |
| --- | --- |
| Build | **Passed**: `assembleDebug`, `testDebugUnitTest`, `lintDebug`; final build completed successfully |
| Android tests | **155 passed**, zero failures/errors/skips: all 121 baseline checks plus 34 new Apply/session/result tests |
| Lint | **Zero errors, 81 warnings**. Warnings include custom touch accessibility analysis, localization, RTL, drawing and existing configuration items; this is not a warning-free audit |
| APK | **1,836,235 bytes**, v2 signature and alignment verified, architecture-independent DEX; no private key/configuration files packaged |
| Identity / version | `com.flowtype.app`, PESUDA.AI, **0.3.14 / code 17**, min API 26 and target API 35 |
| Certificate | SHA-256 **`7ce0ec249e7657218a3d4c3353890622e8ad7fabe47a3b8a2a4c130388b732b5`**, matching the existing installation/test-signing identity |
| Protected source boundary | Git comparison against `07020de` confirms Windows, backend/Supabase, Gradle/package/version/signing, encrypted Settings, Google/Auth, speech clients and keyboard source unchanged |
| Existing deliveries | Stable Android aliases still hash to `912ee7df535d9c0e4e5f4ef99472f1a874051300cfaedc5c86e14d32376d7ffd`; Windows installer remains `2583f9eee37ce0eb023b68452d552834b6fa1308dabcffebf22c3ad61293ab31` |
| Visuals | Native light, dark and Copy-only renders inspected; narrow large-text action layout tests pass |
| Credential scan | No provider token, GitHub token or private-key pattern findings in the source/report scan; values were not printed |
| Physical device | Installation and MainActivity launch of **0.3.15-apply.1 / code 18** passed on OPPO K13 5G / Android 16. No microphone/live-speech or actual Accessibility/IME insertion compatibility is claimed as passed |

Candidate SHA-256: **`a28ea0459d150aa84d31eeb4b037d5bd1b9177cc886bc40d93dcd7ea361360e6`**. Adjacent checksum: `Releases/PESUDA.AI-Android-APPLY-candidate.apk.sha256`.

Implementation commit: **`fbfb8e298a12dfb8f56f2a67f8e1c5d39bb7d818`** on **`feature/android-floating-apply`**. The following documentation commit records this verification, checksum and previews. The feature branch is backed up to the existing [private repository](https://github.com/BenetShibinBS/pesuda.ai/tree/feature/android-floating-apply); the final delivery message identifies the latest branch commit. APK binaries remain local deliveries excluded from Git.

Automated acceptance coverage:

| Required scenario | Check |
| --- | --- |
| Editable target → APPLY + COPY | Actual recorder result UI, inline EditText and 48dp actions |
| No target → COPY only | Exact helpful message, no enabled/visible APPLY |
| Read-only/disabled/hidden/unfocused | Node validation rejects without mutation |
| Password/protected metadata | Password flags, text/numeric password variations and unknown input type rejected |
| Stale target | Refresh failure blocks action |
| App/window or field changes | Missing original window / different remote node / external window event blocks old target |
| Exact edited insertion | Unicode/newline payload and preserved original prefix/suffix verified |
| Exact COPY | Clipboard text, whitespace and Unicode match the current editor; preview stays open |
| APPLY failure | Edited text and COPY preserved, APPLY hidden |
| Double APPLY | At most one mutation attempt for confirmed, false and uncertain outcomes |
| Cancel recording | Actual recorder Cancel releases session target |
| Old session | Cannot insert into, close or invalidate a newer target |
| Close preview | Target released and inaccessible afterward |
| Service unavailable/interrupted | Copy fallback and preserved preview |
| Unsupported app/action | No set-text support means no action/paste attempt |
| Extra lifecycle checks | Expiry, changed cursor/text, rotation, recreation and invalid UTF-16 selection |
| Appearance/regressions | Light/night/narrow large-text result checks plus retained Android suite |

Rebuild without changing stable delivery files:

```text
python BuildSupport/build_android_apk.py --output Releases/PESUDA.AI-Android-APPLY-candidate.apk
python BuildSupport/verify_android_apk.py Releases/PESUDA.AI-Android-APPLY-candidate.apk
```

## Physical-device test plan

Installation and MainActivity launch have passed on the reported OPPO. Before promoting this candidate, test real focused fields and cursor/selection replacement in WhatsApp, Gmail, Chrome, Messages, Word, a standard EditText app and an app with incomplete metadata. Include existing text, nonempty selections, Unicode, preview edits, unsupported/private fields, app/field switching, keyboard open/close, rotation, lock/unlock, access off/interruption, cancel/retry, Copy after failure and repeated Apply taps. Confirm no Send/Enter/form submission occurs and verify the destination after every action.

Android 8+ and OEM-specific window/IME behavior require device coverage. The automated suite uses Robolectric nodes and a simulated window/focus environment for insertion-policy cases; it does not prove cross-app Binder interactions or third-party compatibility on hardware.

## Android API references

- [AccessibilityService: user-enabled system binding and interactive windows](https://developer.android.com/reference/android/accessibilityservice/AccessibilityService).
- [AccessibilityNodeInfo: refresh, editable/password state, selection and supported actions](https://developer.android.com/reference/android/view/accessibility/AccessibilityNodeInfo).
- [Creating and configuring an optional accessibility service](https://developer.android.com/guide/topics/ui/accessibility/service).
