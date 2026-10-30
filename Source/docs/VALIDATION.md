# Validation record

Date: 28 October 2026. This record distinguishes source checks from hardware testing.

## Completed

- Compiled `windows/FlowType.cs` to the included `windows/FlowType.exe` with the Windows .NET Framework C# compiler and standard OS framework assemblies. No third-party packages.
- Executed Windows core checks: 32/64-bit-dependent `INPUT`/`WAVEHDR` layouts, PCM WAV header and sizes, UTF-16 event construction, control-character flattening, server URL restrictions, and API response deserialization. These checks do not open a microphone or send input to another application.
- All 27 backend tests passed against the actual handler using in-process request/response objects. They cover JWT signature/claims/expiry, failed configuration, required bearer authorization, distinct fixture mode, live adapter orchestration, English-conversion failure handling, all-style translation routing and empty transcript behavior, style/MIME/base64/signature validation, size caps, Origin/content-type/JSON rejection, response headers, provider-error sanitization, concurrent requests, user quota, and provider request/response shape.
- JavaScript syntax checks passed for backend and browser scripts.

## Environment limits

- Initial loopback checks returned `EACCES`. After granting network permission for validation, all 27 backend tests passed over real HTTP using `FLOWTYPE_HTTP_TESTS=true`. A separate C# integration check started the actual Node backend in a hidden window, reused it without launching a duplicate, and completed an authenticated streamed demo request after the helper exited. These checks used no paid provider requests.
- Android build updated 29 October 2026: downloaded and verified Microsoft JDK 17 and Android command-line tools in the workspace; compiled with SDK/build-tools 35, Gradle 8.12, Android Gradle Plugin 8.9.2 and Kotlin 2.1.20. `assembleDebug` and `lintDebug` passed. APK signature v2, ZIP alignment, minimum SDK 26, target SDK 35, IME declaration and permission/package checks passed. The signed debug APK is included. Physical-phone microphone and insertion behavior have not been exercised.
- No live OpenAI key was provisioned and no paid request was made. Provider contract tests use a stubbed response, not a live service.
- Native GUI, microphone and browser-rendering behavior were not exercised interactively. The included Windows executable is compiled and source-checked, not an end-to-end certified release.

## Device acceptance checklist

| Area | Required checks |
| --- | --- |
| Windows setup | Clean Windows 10/11 user profile, .NET 4.8, Node 22, token creation/expiry, saved settings, forget settings, shortcut conflict |
| Windows microphone | Permission enabled/disabled, default device absent/busy/unplugged, 60-second stop, rapid start/stop, closing during capture/request |
| Windows insertion | Notepad, browser text field, multiline editor, Unicode/emoji, protected field, elevated target, changed focus, closed target, held modifiers, partial input failure |
| Android build | Gradle wrapper generation, debug APK build/install, release manifest cleartext rules and backup setting |
| Android keyboard | Enable/select/switch, text commit, space/backspace/editor action, password/number-password/private flags, TYPE_NULL fields |
| Android lifecycle | Hide keyboard, switch input app/field, permission revoke, process death, recorder busy, cancellation during upload, cleanup failure, token expiry |
| Networks | USB reverse, emulator gateway, HTTPS with a physical phone, offline mode, TLS failure, timeout, 401/429/502 recovery |
| Speech quality | Silence/noise, short clips, accents, multiple languages/code switching, names, dates, numbers, literal dictated instructions; compare original vs cleanup |
| Browser | Narrow/wide viewport, keyboard navigation, denied permission, 60-second stop, consent withdrawal, navigation cancellation, copy fallback |
| Privacy | No provider key in clients/ZIP; no payloads in app/edge logs; temp recordings removed on normal paths; no automatic clipboard usage |

## Reproduce core Windows checks

From `windows/`, first run `Build.cmd`, then use the .NET Framework compiler to build `CoreTests.cs` with `/r:FlowType.exe` and `/out:CoreTests.exe`. Keep the resulting test executable beside `FlowType.exe` and run it in a terminal. It performs no recording or external-app insertion.

Full smoke test: start the local demo backend, provision a token, open the browser sample, then use the Windows shortcut/Android keyboard in a real text field. Demo text must always be labeled as a fixed sample. Repeat in live mode with an authorized provider key before considering speech recognition validated.

## Android phone-only update — 29 October 2026

Version 0.2.0 adds direct, owner-key OpenAI mode. `assembleDebug`, `testDebugUnitTest` (10 tests) and `lintDebug` passed. APK signature v2, alignment, SDK 26/35 manifest, permission and package-content checks passed. Provider responses were mocked; no paid requests or physical-phone microphone checks were run. No real API key or private signing key is embedded in the delivered APK.

## Android 0.3 / Supabase — 29 October 2026

- `assembleDebug`, `testDebugUnitTest` and `lintDebug` passed. All 28 Android tests passed: 10 direct-provider, 7 shake/capture-state, 8 Supabase-session/stream and 3 native UI tests. Cases include expiry refresh, rejection without retry loops, logout races, signup with/without confirmation, partial-output rejection, explicit copy/edit callbacks and recorder touch target sizes.
- Native recorder and English-result views were rendered through Robolectric native graphics and visually inspected. They are sample renders, not physical-device screenshots.
- All 7 Supabase edge-handler tests passed. Coverage includes closed configuration/auth, confirmed-email allowlist, invalid audio/style, quota failure, streamed canonical completion, tone changes without STT, silence and sanitized errors.
- APK version 0.3.0/code 3: signature scheme v2, ZIP alignment, package/SDK26/35, universal DEX/no native ABI dependencies and absence of private-key/config files verified. It is debug-signed for beta installation.
- Applied flowtype_voice_usage_limits migration and deployed flowtype function version 2 to VoiceFlow AI. Verified RLS/client privilege restrictions. Public HTTPS health returned 200; last result reports apiKeyConfigured=false, allowlistConfigured=true. Provider processing remains blocked until the owner sets OPENAI_API_KEY. The app sign-in account must also be created/confirmed.
- No real-phone sensor, microphone, overlay, IME insertion, email-delivery or live OpenAI request was tested. No paid calls were made. Speech accuracy/latency are not measured by these tests. Production release signing, store policy review and device acceptance remain release work.

### Server secret follow-up

On 29 October 2026, after the owner saved the secret, live HTTPS health returned HTTP 200 with configured=true, apiKeyConfigured=true and allowlistConfigured=true. This verifies secret presence only, not OpenAI key validity, credits, model access or real speech. No paid provider call was made.

## Google sign-in addition — 29 October 2026 (Android 0.3.1)

- Added Continue with Google and retained email/password sign-in. Browser OAuth uses Supabase Auth S256 PKCE; no client secret or new runtime dependency is bundled.
- All 44 Android tests passed: the prior 28, plus 11 PKCE/state/callback tests, 4 Auth settings/token-exchange tests and 1 native setup-screen render/check. They cover the RFC7636 challenge vector, fixed origin/callback, state matching, replay, expiry/future timestamps, account/project changes, duplicate parameters, rejected implicit tokens, cancellation/redacted errors, rotated pending flows and session-write rejection after sign-out.
- The native setup screen was rendered and inspected. The Google button is above email sign-in and has a 52dp height. The build remains a signed debug APK for physical-device testing; it can update the existing package using the same signing identity.
- Public Supabase Auth settings reported external.google=false; the owner confirmed Google provider setup is not yet done. The connected tools do not expose Google OAuth provider configuration. A project-specific setup guide provides Google's HTTPS callback and Supabase's mobile redirect pattern.
- No real Google account login/consent, provider configuration change, return-to-app device test or paid OpenAI request was performed. These remain dependent on the owner's Google Client ID/Secret setup in Supabase. The existing server allowlist is unchanged.

### Google provider configuration follow-up

On 29 October 2026, after the owner completed Google setup, the public Supabase Auth settings endpoint returned HTTP 200 with external.google=true. This confirms the provider is enabled. OAuth consent, Google client-secret validity and the mobile return link have not been tested with a real account. No provider credentials were read or stored in source.

## First-open access / simplified fields — Android 0.3.2, 29 October 2026

- All 61 Android tests passed: 8 access-policy, 8 access Activity/launch lifecycle, 10 direct-provider, 11 Google PKCE, 7 shake/capture-state, 12 Supabase client and 5 UI tests. Added cases verify initial/returning launch routes, no welcome-screen request/recording, explicit runtime requests, denial without repeated prompts, overlay grant/denial return, skip and collapsed credential fields.
- Native SDK28 permission-introduction and simplified-main renders were inspected. Modern notification behavior is covered by SDK-level policy fixtures; real Android 13+ permission dialogs still need a phone test.
- assembleDebug, testDebugUnitTest and lintDebug passed. APK code5/version0.3.2, min26/target35, v2 signature and ZIP alignment verified. The signing identity and MainActivity launcher component match earlier builds for in-place updates. No new manifest permissions were added.
- Local build initially could not connect to its daemon until network access was granted, then hit host native-memory exhaustion. A one-worker, bounded-heap build with reduced Java compiler memory completed successfully. This was build-host behavior; no phone/server runtime change was made for it.
- No physical-phone OS dialogs, microphone, overlay lifecycle, live OAuth return or paid OpenAI requests were tested here. The prior localhost callback report still requires the owner's correct Supabase mobile redirect setting and a fresh in-app login; permission setup alone does not change that dashboard configuration.

## Provider authentication diagnosis — 29 October 2026

The owner reported an Android NDJSON provider failure after recording. Edge logs showed a streamed HTTP200 response; the prior handler intentionally hid the underlying provider error. Added safe status/category/stage logging and client-safe error descriptions without raw provider messages, keys, audio or transcripts. All 14 edge/provider tests passed (8 handler and 6 provider/probe tests).

A temporary startup check made one read-only GET to OpenAI's models endpoint using the existing server secret. It logged only `{event:flowtype_provider_check,code:provider_auth,status:401}`. This confirms that the configured credential was rejected by that endpoint; no speech or text generation was submitted. The temporary probe invocation was removed immediately afterward. The final active flowtype deployment is version5 and retains the existing auth, allowlist and quota protections. No APK reinstall is required for these server changes. The owner must correct OPENAI_API_KEY in Supabase Secrets before a fresh real recording can validate conversion; key presence alone is not credential validity.

## Compact anchored recorder and shake updates — Android 0.3.3, 29 October 2026

- All 73 Android tests passed. Eight placement/shortcut-state cases cover both sides, every screen edge, portrait/landscape bounds, keyboard-constrained areas, invalid anchors, duplicate launch blocking, stopped-service behavior and stale close events. Shake cases now cover gentle opposite peaks, gravity-axis orientation, cooldown, slow rotation, large impacts, invalid/order-violating samples and normal movement. Native UI checks verify compact height, 48dp action targets and top/left anchor placement instead of bottom gravity. Existing permission/auth/provider/capture checks remain included.
- Compiled with SDK35/min26 and passed assembleDebug, testDebugUnitTest and lintDebug. APK code6/version0.3.3, v2 signing identity, ZIP alignment and unchanged permissions/launcher verified. Native recorder/result views were rendered and visually inspected at 288dp/320dp width.
- The initial build invocation needed granted network access for its local Gradle daemon. A later lint finding on a legacy custom broadcast receiver was resolved by using a generation-checked same-process restore callback; no lint suppression, extra permission or exported custom receiver was introduced.
- No physical-phone motion, window insets, keyboard/rotation behavior or microphone/network generation was exercised by this update. Shake reliability remains device-dependent; the icon now appears on explicit enable and restores after capture so it is usable without relying on shake. The owner previously reported live voice conversion working after correcting the server credential; this update leaves provider/model/auth settings unchanged.


## Mini recorder/result and idle mic hiding — Android 0.3.4, 29 October 2026

- All 83 Android tests passed with zero failures or errors, including five idle-state cases and four real service/overlay lifecycle cases. These cover the exact 30-second boundary, interaction reset, a held drag, fresh Enable/Show requests, shake reappearance, no automatic reveal on unlock, and stopped-service callback cleanup. Native UI tests cover the smaller panels, 48dp action hit areas, tone dropdown and busy states. Existing auth, permission, placement and provider-client cases remain included.
- assembleDebug, testDebugUnitTest and lintDebug passed on the final source. APK version0.3.4/code7, min26/target35, v2 signature, ZIP alignment, unchanged permissions and original MainActivity launcher were verified. The signing identity matches earlier builds for in-place updates.
- Native SDK28 sample renders were inspected: recorder 200dp wide and about52dp tall, result260dp wide and about200dp tall. The existing40dp visible mic retains its48dp touch target. Screen bounds still constrain the panels. The tone choices remain available through a compact dropdown.
- The 30-second deadline applies only while the floating mic is visible. Touch/drag refreshes it; active recording, processing and result review are not dismissed by this deadline. Hiding keeps the enabled foreground service and screen-on shake detector alive. Shake reveals the icon without starting the microphone; explicit Enable also reveals it. No new permissions or monitoring of touches in other apps were added.
- No physical-phone sizing, shake reliability, OS background lifecycle, microphone or live provider request was tested for this update. The owner previously confirmed live conversion working. Model, backend and authentication settings were unchanged.


## Sage Mist UI and supplied artwork — 30 October 2026

- Implemented the approved sage palette and original supplied microphone icon in Android main/setup views, launcher and floating shortcut, and Windows main/hero/floating/tray/EXE/installer surfaces. The unmodified image is preserved under assets; build copies only resize/convert it. No generated replacement artwork or extra runtime dependency was added.
- Android0.3.5/code8 passed all87 tests, assembleDebug and lintDebug. Added day/night contrast/icon/main-setup coverage and a main-button-to-existing-shortcut capture/restore case. Existing speech/auth/permission/idle/shake/placement checks remain included. Tests verify200dp recorder/260dp result and48dp action targets; native day/night sample renders were inspected.
- The new main Start button retains credential/consent/microphone gating. A running floating shortcut reuses its generation-checked capture path and restores the icon afterward. Save/consent controls stay available when More settings is expanded; sign-in/provisioning/provider implementations were not changed.
- APK v2 signing identity matches the previous release (certificate SHA256 7ce0ec249e7657218a3d4c3353890622e8ad7fabe47a3b8a2a4c130388b732b5), min26/target35 and MainActivity launcher are unchanged. ZIP alignment and no packaged private key/configuration files were verified. No new manifest permissions were added.
- Windows compiled with .NET Framework tooling. Core checks passed. Native default/minimum-window light/dark renders and small topmost-window close/hide/reopen/exit checks passed; previews were inspected. The supplied PNG is embedded in the EXE, with matching multi-resolution ICO and source-project resource configuration. The installer now includes artwork/icon/build files alongside the app/source, verifies all payload hashes and preserves settings/backups in its fixture self-test.
- The first restricted Android build could not reach its local Gradle helper; the build succeeded with approved helper access. An initial night test used the wrong resource-qualifier order; that test setup was corrected before the final87-test run. A clipped Windows status badge was corrected and the final native layouts rechecked.
- No physical phone install, microphone/motion run, real OAuth/provider request or external-app insertion was performed for this UI update. Windows preview processes used no backend or clipboard. Models, API credentials and deployed cloud backend were not changed. Installer binaries were built, not applied to the user's existing Windows installation by the agent.


## Clearer flat icon and native window-handle fix — 30 October 2026

- Reproduced the previous Windows Error creating window handle failure in the off-screen native editor regression. The process failed with a Win32Exception during native TextBox creation. The old editor changed its ScrollBars property from handle/size callbacks; that window-recreation path is removed. ModernEditor now uses the standard TextBox implementation with a stable vertical scrollbar style.
- The corrected build passed24 alternating24,000-character/short-text size changes with zero editor HandleCreated events, plus4 main panels with3 minimum/large-size, long/short-result and hide/reopen cycles each. Light/dark/minimum layouts and floating close/reopen/exit checks passed. The initial oversized stress run was shortened because its repeated maximum-length word wrapping consumed unnecessary CPU; only the project test helper was stopped.
- Replaced the detailed image with a code-native flat microphone mark. Windows floating control48px, circular native region, no magenta colour key. Main, tray, EXE/installer and Android launcher/hero/floating assets use the clearer mark. The supplied original is retained as an inactive reference. Native previews were inspected.
- Windows core tests and installer hash/update/backups/settings-preservation self-test passed. Updated current installers and embedded-payload updaters include the corrected EXE/source/icon. Native unexpected-error diagnostics store only type/error codes/stack method names; no raw exception messages, speech or credentials.
- Android0.3.6/code9 passed87 tests and assembleDebug/lintDebug. APK v2 signing certificate matches previous builds; min26/target35, permissions and launcher remain unchanged. ZIP alignment and package contents were verified. Only Android icon/version assets changed in this follow-up.
- No real microphone/provider request, physical-phone install or other-app insertion was exercised. The user's exception Details had already been closed; diagnosis is supported by the reproduced native failure and passing corrected regression. Binaries are built; the user must run the updater to apply them to the configured Windows installation.


## Refined voice mark / smooth layered icon — 30 October 2026

- Replaced the flat mark with a code-native sage vector/build asset using restrained shading, a subtle rim and soft alpha shadow. Removed FloatingButton's hard elliptical Region, which clipped antialiased pixels. The48-logical-pixel window now uploads a premultiplied32-bit ARGB surface with UpdateLayeredWindow/ULW_ALPHA. DC/bitmap resources are released after every upload.
- Added .NET Framework per-monitor DPI configuration and Windows10 compatibility metadata. The installer now includes FlowType.exe.config and App.config. Build.cmd and regenerated updaters carry the configuration, with installer hash/backup/settings-preservation checks passing. Native icon updates preserve HWND, no-activate/tool-window flags and existing interaction handlers. Initial placement is clamped after scaling.
- Native checks passed at96DPI: alpha surface uploads, no hard Region, transparent corners, partial-alpha edges and native mouse-message click routing.60 redraws kept the same HWND and GDI resource count31 ->31. Light/dark icon samples inspected at48/60/72/96px. Those are render sizes, not a live multi-monitor DPI test.
- Rechecked Windows core/layout/floating lifecycle and the previous handle regression:24 maximum-length text/resize transitions, zero editor handle recreation and4 panels with3 hide/reopen/size cycles each. Native minimum/default light/dark previews inspected. No audio, backend, clipboard or external-app input used.
- Android0.3.7/code10 passed87 tests, assembleDebug/lintDebug, v2 signature, package/version and ZIP alignment checks. The signing identity, min26/target35, permissions and launcher are unchanged. Only the shared artwork/version changed on Android in this update. No live phone/provider run performed.


## Content-sized glossy Android overlays - 0.3.8/code11, 30 October 2026

- Final assembleDebug, testDebugUnitTest and lintDebug passed. All 93 Android tests passed with zero failures, errors or skipped cases. Six new cases cover short/long result height, text retention and scrolling, density/font-aware width, narrow large-text reflow, short landscape height limits, dark short-result rendering and visible native button labels (the existing busy-state test was also extended). No new runtime dependencies or permissions were added.
- Native SDK28 previews were inspected in light/night modes and at 1.6x font scale/208dp width. Normal short results render at 240x135dp, long results at up to about180dp high, with a 72dp scrolling text viewport (96dp with larger text). Recorder remains 200x52dp. Button faces are about34dp high with separate at-least48dp targets. Header/footer reflow preserves labels at narrow widths. System bars/keyboard and screen edges still constrain host placement; content size changes trigger re-positioning.
- Initial native preview inspection caught offscreen labels in detached single-line Button rendering and background-provided padding replacing label padding. Compact buttons now disable horizontal scrolling and apply explicit padding after the inset background. A native pixel/text-layout assertion verifies that every result action label is visible within its own bounds. Final light/dark/large-text previews were re-inspected after this correction.
- The final APK is Android0.3.8/code11, min26/target35 with the same package and MainActivity launcher. v2 signature and ZIP alignment passed; signing certificate SHA256 matches prior APKs: 7ce0ec249e7657218a3d4c3353890622e8ad7fabe47a3b8a2a4c130388b732b5. No packaged signing keys or private environment files were found. Install over the existing app to preserve its data. Current APK and SHA256 are delivered with the updated source package.
- Gloss is a local antialiased gradient and fine border. No screen capture, background blur permission, backend/model/auth configuration or Windows behavior was changed. Native rendering and headless activity/service checks are not a physical phone test: device-specific insets, real keyboard/rotation, shake and microphone/network behavior still need an on-device check. No live provider request was made for this UI update.


## Android shake recovery and Windows cloud route - 30 October 2026

- Android0.3.9/code12 passed all102 tests, assembleDebug and lintDebug. Nine new motion/service cases cover lighter deliberate reversals, 50ms strokes, different sample cadences, recovery after an isolated impact, opted-in restart without auto-recording, disabled restart refusal, failed/stale sensor reattachment, wake and stale offscreen placement. Existing privacy/permission/auth/provider/UI/30-second idle cases remain included. Sampling is unbatched, a six-second screen-on check can reattach stalled delivery, and START_STICKY plus a stored opt-in restores only an enabled monitor. No new permission, wake lock, boot receiver or background microphone capture was added. APK signature, original signer, alignment, min26/target35, launcher and no packaged private key were verified. Physical shake/OEM lifecycle testing remains outstanding.
- Diagnosed Windows local provider access using two fixed read-only OpenAI model GETs with the existing saved credential. Both returned401/invalid_api_key. No key or raw upstream response was printed. Added sanitized backend error categories for rejected keys, credits, model access and transient failures; all30 Node tests passed. New local setup defaults match gpt-transcribe plus gpt-6.1-terra/reasoning none. The optional backend repair fixture verifies intended-process restart, byte-identical preserved .env, source backups/hash equality and an authenticated streaming demo. An actual old backend restart was denied by Windows process access controls; no attempt was made to bypass that control.
- At the owner's request, Windows now supports Google sign-in and calls the existing Supabase Edge Function directly, avoiding the local backend and any need to retrieve/copy the server's OpenAI key. The client uses S256 PKCE, random pending state, strict callback validation, a single-use code exchange, transaction generation checks, bounded pending lifetime and current-user DPAPI storage. Nineteen standalone Windows auth/serialization cases passed, along with the existing core checks. Native default/minimum light/dark renders were inspected; the prior24-change editor and12 close/reopen lifecycle regression passed with zero editor handle recreations. Installer payload/hash/backup/settings-preservation self-tests passed.
- Compared the live Edge Function version7 entrypoint/provider with the saved source before deployment: they were identical. Only handler WAV-container acceptance, MIME/extension forwarding and stage timing output changed. All16 cloud handler/provider tests passed, including WAV/M4A mismatch rejection before quota and the existing auth/allowlist/quota failure cases. Deployed flowtype version8 with the existing verify_jwt=false configuration because the function itself validates user access with Supabase Auth. Live read-only health returned200/configured; unauthenticated POST remained401. No schema, RLS, account allowlist, Google provider credentials or provider-secret changes were made. Existing security-advisor notices were reviewed; the authenticated quota RPC and direct-table-denial design were preserved.
- Installed the cloud-capable Windows executable with the tested installer logic and opened it; existing local connection/settings and replacement backups were retained. The owner saw localhost3000/flow_state_already_used on Google return. The owner then saved the app redirect allowlist entry com.flowtype.app://auth/**, confirmed by their dashboard screenshot. The app's pending encrypted state and Windows URL handler registration were checked using boolean-only diagnostics. A fresh Google transaction was opened without printing its URL/state/verifier. Final real-account callback and live speech verification are pending owner completion; no synthetic or user-audio provider generation has been performed by the agent in this update.


### Windows browser return hardening

The owner confirmed the mobile callback allowlist, but Firefox still ended on a consumed-state error and no app callback arrived. Replaced the new Windows sign-in return with an in-process, dual-loopback TCP listener at localhost:3000 (the existing configured Site URL). This avoids a browser external-protocol handoff; mobile and legacy URI validation remain supported. No Supabase Auth setting or service credential was changed by the agent. The listener runs only during a bounded ten-minute sign-in and validates Host, method, path, state and code, with capped headers and a per-request deadline. It never reflects codes and closes on completion/cancel/exit.24 Windows PKCE/URI/session-schema checks and11 local transport checks passed, including wrong-host/method/nonce rejection, cancellation and immediate port release. Existing Windows core and installer checks were retained. Final real-account sign-in and speech verification still require the owner's browser completion.


### Final live cloud result

After the loopback update, read-only encrypted-session diagnostics confirmed Windows signed in successfully, with no pending transaction/callback. The temporary return listener had closed normally. One approximately2.7-second synthetic English WAV generated locally with Windows SAPI (no microphone or speaker output) completed against the authenticated deployed Supabase function. Streamed preview arrived and a nonempty canonical English result completed: observed client time5998ms, server speech2344ms and English2398ms. The user session remained encrypted; no key, token, code, real user audio or transcript was printed. This was one small paid provider request using the existing server configuration; it verifies the Windows WAV/cloud route, not multilingual microphone accuracy or guaranteed latency. Final Windows cloud installer and signed Android0.3.9 APK/source archive were prepared with checksums. Android physical shake/OEM testing remains for the owner.


### Android 0.3.10 delayed-unlock recovery (2026-10-30)

Reproduced the prior service failure with a new Robolectric test: SCREEN_ON/USER_PRESENT arrived before KeyguardManager became unlocked; no later event was sent. Version 0.3.9 failed the assertion "Late unlock must resume without another broadcast". The monitor now schedules a lightweight 1.5-second state check even while locked, without a wake lock or screen-off sensor collection. An explicit stop immediately clears the foreground monitoring flag, rejects queued sensor callbacks and cancels recovery. Reopening an already-running monitor checks its health. No speech/auth/backend/model or permission changes.

All 105 tests passed (0 failures, errors or skips), including the reproduced delayed-unlock case, missing screen broadcasts, eight repeated hide/wake/shake cycles and disabled recovery. assembleDebug and lintDebug passed. APK versionName0.3.10/versionCode13; original signing certificate, APK alignment, package identity and absence of packaged private key/config files verified. Versioned delivery: Releases/FlowType-Android-0.3.10.apk; current aliases and checksums updated. No physical phone confirmation or microphone/cloud-generation test performed; OEM process termination and force-stop still require the owner to reopen/enable FlowType.


### Android 0.3.11 smooth floating microphone (2026-10-30)

Replaced floating-mic bitmap resampling with code-native antialiased circles, smooth gradients, a restrained rim and a white rounded microphone path. No clip-path hard boundary or baked raster rim is used for the floating shortcut. Preserved the visible footprint, 48dp touch target and existing app launcher artwork. No service/speech/auth/backend/permission changes; includes 0.3.10 shake recovery. Initial render inspection caught low microphone opacity inherited from the highlight paint; reset to opaque before drawing the mic and added a contrast assertion. Final native previews visually reviewed against light/dark surfaces.

All 106 tests passed (zero failures/errors/skips), including multi-size transparent-edge and white-microphone checks. assembleDebug and lintDebug passed. Version0.3.11/code14; original signer certificate, APK alignment and absence of private key/config files verified. Delivered Releases/FlowType-Android-0.3.11.apk and SHA256; current aliases/source APK updated. Phone-specific hardware rendering remains for user confirmation.
