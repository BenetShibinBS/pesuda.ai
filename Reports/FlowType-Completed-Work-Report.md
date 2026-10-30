# FlowType — completed work and project cleanup

**Status date:** 30 October 2026  
**Project:** `D:\FlowType-Project`  
**Current Android:** 0.3.11, version code 14  
**Current Windows:** FlowType Cloud installer and native Windows app

## What is ready

FlowType records deliberate speech, recognizes the source language, converts it into natural grammatical English, and shows a result for review, editing and copying or insertion. Windows and Android are supported. Both can use the existing Supabase cloud backend with Google sign-in, so the OpenAI key stays on the server.

| Area | Completed work |
| --- | --- |
| Speech and English output | Multilingual recognition, Tamil/Malayalam/English hints, English translation and grammar cleanup, tone choices and streamed preview. The source defaults are `gpt-transcribe` for recorded speech and `gpt-6.1-terra` with reasoning effort `none` for rewriting. |
| Windows recording | Native C#/.NET Framework app with Start/Stop, editable English result, Copy, Paste to app, global Ctrl+Alt+Space shortcut, floating microphone and processing times. |
| Windows cloud connection | Google sign-in through Supabase; automatic session refresh; Windows-user encrypted credentials; temporary localhost callback during sign-in. This resolved the browser return problem without needing a local transcription server. |
| Windows reliability | Fixed editor/window-handle recreation failure, improved provider error messages, protected-field/focus checks before insertion and per-monitor DPI support for the floating icon. |
| Android recording | Standalone APK, Google sign-in, deliberate microphone capture, compact recorder and editable/copyable result. Optional IME keyboard supports insertion through Android's input connection. |
| Android shortcut | Draggable side mic, shake-to-reveal and 30-second idle hide. Shake reveals the icon; tapping starts recording. Screen lock/off pauses sensing and capture. |
| Android shake recovery | Lighter deliberate reversal detection; recovery from failed/stalled sensor delivery; persisted opt-in service recovery. Version 0.3.10 fixed a reproduced delayed-unlock gap that could leave sensing paused. |
| Android icon and UI | Sage light/dark palette, compact adaptive panels, rounded glossy controls and adequate touch targets. Version 0.3.11 draws the floating mic with smooth native curves instead of scaling a bitmap rim. |
| Permissions | Guided setup for microphone, notifications and overlay access; optional keyboard setup. Android still requires users to grant permissions in its own screens. |
| Backend security | Supabase Auth validation, confirmed-account allowlist, per-user quotas, bounded audio requests, sanitized provider errors and server-side OpenAI credentials. Windows WAV and Android M4A are supported. |
| Privacy | Explicit recording and cloud-processing consent; no ambient microphone recording or automatic message submission. Pending previews cannot be inserted as completed results. Temporary Android audio is removed after processing/cancellation; cloud voice processing does not store transcript history in the database. |

The optional local Node backend source remains available for advanced use. Normal cloud operation does not need a Node window, a provider key on the PC/phone, or manual token copying.

## Verification already completed

| Check | Recorded result |
| --- | --- |
| Latest Android tests | **106 passed**, zero failures/errors/skips. |
| Android build and static checks | `assembleDebug` and `lintDebug` passed for 0.3.11. |
| Android package | Signature and alignment verified, original signing identity retained, Android 8+ minimum/Android 15 target, no private signing key or environment file bundled. |
| Smooth icon | Native rendering inspected on light and dark backgrounds; transparent edges and bright microphone checked at multiple pixel sizes. |
| Shake regression | A delayed-unlock test failed on the previous service and passed with the fix. Missing wake broadcasts, repeated lock/unlock/hide cycles and explicit shutdown were also checked. |
| Windows OAuth | 24 PKCE/URI/session checks and 11 local callback transport checks passed. Real Google sign-in completed on this PC. |
| Windows UI/lifecycle | Core checks, native UI previews and installer checks passed; repeated editor changes did not recreate its window handle, and reopen cycles were tested. |
| Local/backend tests | 30 local backend tests and 16 cloud handler/provider tests passed in the earlier backend update. |
| Live cloud route | One synthetic English recording completed through Windows and the deployed Supabase function with streamed preview and a final result, taking approximately 6 seconds in that single check. |

Automated results do not establish a measured speech-accuracy percentage or guaranteed latency. Final shake behavior depends on the phone's motion sensors and background restrictions. A force-stopped app must be reopened; manufacturer battery controls can also stop the shortcut. The notification's **Show icon** action provides a fallback. The latest icon appearance received positive user feedback.

## Files to use now

- Android installer: `Releases\FlowType-Android-0.3.11.apk`
- Windows installer: `Releases\FlowType-Cloud-Setup.exe`
- Source package: `Releases\FlowType-Windows-Android-MVP.zip`
- Android instructions: `Releases\FlowType-Android-Smooth-Icon-Setup.md`
- Windows instructions: `Releases\FlowType-Windows-Cloud-Setup.md`
- Full engineering history: `Source\docs\VALIDATION.md`

Install the Android APK over the existing app, open FlowType and enable the shake shortcut after updating. Existing sign-in/settings are preserved by the matching signing identity. Windows cloud mode uses Google sign-in and the configured server access rules.

## Cleanup completed

Removed **874 files across 173 targets**, freeing **262.2 MiB** (approximately 275 MB in decimal units).

Removed items included older APK versions and duplicate aliases, superseded Windows installers, old UI screenshots, completed migration/repair bundles, one-time development scripts, compiled helper binaries, obsolete logs, generated test fixtures, Android build staging/crash files and temporary native test libraries.

Retained the latest releases and checksums, current source ZIP, selected current previews/guides, full application source and tests, reusable build/diagnostic source, final validation logs, Android SDK, Java, offline dependencies and the original signing key. Before updating documentation, **174 retained source/release/signing files** were checked against their pre-cleanup SHA-256 hashes with no differences. No deletion failed or remained partial.

Cleanup stayed inside `D:\FlowType-Project`. The separately installed Windows application, its user settings and backend secrets were outside this cleanup. No Supabase data or secrets were changed. `Tools` contains private signing material and should remain local.

The generated `Tools\fa\project` staging directory is recreated from `Source\android` by the build helper when needed. Reusable dependencies were kept to allow offline rebuilding. Historical source documentation was retained for maintenance; current setup instructions are listed above.

## Remaining practical checks

- Test repeated shake/hide/lock/unlock behavior on the actual phone; use Show icon if the phone stops the sensor service.
- Continue checking Tamil/Malayalam/mixed-language phrases with the real microphone. There is no formal multilingual accuracy benchmark yet.
- This is an MVP build. The APK uses the existing development signing identity; store distribution and commercial release hardening are separate future work.

Detailed deletion records are in `Reports\CLEANUP-PLAN.json` and `Reports\CLEANUP-RESULTS.json`. The earlier drive-move verification record is also retained in Reports.
