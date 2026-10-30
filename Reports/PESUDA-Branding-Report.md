# PESUDA.AI branding and baseline report

Date: 30 October 2026 (Asia/Calcutta)

## Git backup and delivery

- Private repository: https://github.com/BenetShibinBS/pesuda.ai
- Baseline branch: `main`
- Baseline commit: `b619ebf62ef3476e9a69f6250433ee6b36fceeb3`
- Baseline message: `Initial commit - Existing PESUDA.AI application baseline`
- Baseline: 149 files, including Windows and Android source, Node backend and
  browser UI, Supabase functions and migrations, assets, tests and build helpers.
- Feature branch: `feature/pesuda-branding`
- Repository privacy was checked in GitHub. The baseline branch was pushed and
  its exact SHA verified with `git ls-remote` before branding work began.
- Changes are committed in logical groups without rewriting baseline history.
  The completion message supplies the final pushed feature commit SHA.

The root `.gitignore` excludes local SDKs and dependencies under `Tools`, signing
keys, private environments, local credentials/databases/audio, caches, logs and
compiled/distribution outputs. Example environments and required source/assets
are included. The existing signing key stays local under `Tools/fa/android-user`.
No production secret values were found in the committed text scan; provider
fixtures and Supabase's public publishable key are not server credentials.

## Implemented branding

PESUDA.AI uses the exact tagline **Nee Pesu. Naan Ezhuthuren.**

The user's final theme choice is the **existing sage green combination**. Native
light/dark palette definitions, backdrop treatment and glossy surfaces are
preserved from the baseline. The browser retains its existing green palette.

- Simple speech bubble and three waveform bars, with a soft sage final bar.
- Dominant PESUDA wordmark and a smaller, readable .AI on primary headers.
- New Windows title, tray/menu copy, embedded artwork and application icon.
- Android launcher, splash, keyboard, notifications, setup, recorder/result and
  error-message branding. Recording and result controls keep their existing flow.
- Browser header, tagline, favicon, empty state, visible processing indicator,
  recording styling, validation-error color and accessible pressed/busy states.
- A reproducible asset generator and a brand guide.

### Assets

Under `Source/assets/pesuda/`:

- `pesuda-logo.svg` and `pesuda-logo-dark.svg`: main logo with tagline.
- `pesuda-mark.svg`: scalable standalone speech/waveform mark.
- `pesuda-icon.png`: 512px application icon with transparent outer corners.
- `pesuda-windows.ico`: 16/24/32/48/64/128/256px Windows icon.
- `pesuda-floating.png`: 48px compact mark.
- `favicon.svg` and `favicon.png`: browser icons.
- `BRAND.md`: identity, original sage colors and regeneration instructions.

The existing platform asset filenames remain compatible with current builders.
Android has an adaptive launcher foreground/background, a monochrome notification
mark, native floating-vector rendering and Android 12+ splash resources.
Windows has no existing splash screen, so none was added.

## Preserved functionality and configuration

The following were compared against the baseline:

- Supabase functions, migrations and configuration; Node backend/provider/auth
  and setup/deployment source are unchanged.
- Android client auth/provider changes contain display-name substitutions only.
  Code outside string literals matches the baseline.
- Windows cloud-auth code outside display strings is unchanged.
- Native palettes and surface implementations match the original sage theme.
- Android package IDs, version, SDK targets, Gradle setup, signing state and
  persisted-settings names are unchanged.
- Windows installer source/configuration, executable name, settings paths, IPC
  identifiers and manifest remain compatible. The title lookup matches the new
  app window title for second-launch behavior.

Historical engineering notes and technical filenames retain legacy names so
existing setup references remain useful. Current entry-point instructions and
active application UI use PESUDA.AI. The existing installer UI/configuration is
retained as requested, while its embedded executable and icons are rebuilt.

## Validation actually executed

| Check | Result |
| --- | --- |
| Windows `Build.cmd` | Passed |
| Windows core checks | Passed |
| Windows cloud-auth fixtures | 24 passed |
| Local OAuth callback transport | 11 passed |
| Editor/window lifecycle, reopen and minimum sizes | Passed |
| Floating button interactions and native alpha uploads | Passed |
| 60 alpha redraws / GDI resource check | Passed, resource count stayed 31 to 31 |
| Windows native UI renders, light/dark/default/minimum | Passed; screenshots inspected |
| Android `assembleDebug` | Passed |
| Android unit tests | 106 passed, 0 failed, 0 skipped |
| Android `lintDebug` | Passed; 0 errors, 67 warnings |
| APK signature/alignment/manifest/DEX checks | Passed; existing debug signer; label PESUDA.AI; package com.flowtype.app |
| Backend + cloud-function in-process tests | 46 passed |
| Backend tests over real localhost HTTP | 30 passed, provider stubbed |
| Browser demo conversion | Passed with a local fixture token and fixed sample |
| Browser preview editing / copy / clear / style selection | Passed; copied fixture text matched |
| Browser consent validation / processing display | Passed |
| Browser 360px layout | No horizontal overflow; result controls visible |
| Existing Windows installer build and self-test | Passed: payload integrity, backup, installation and settings preservation |
| Git baseline/source inclusion and integrity | Passed |

The Windows helper script compiles and executes all seven retained helpers. Test
runs needing loopback sockets were rerun outside the restricted sandbox after
sandbox networking blocked them. No paid model request or real recording was
made. Android lint warnings are recorded in the local Gradle reports.

### Local build outputs

- Windows app: `Source/windows/FlowType.exe`.
- Android: `Releases/PESUDA.AI-Android.apk` (also synchronized to the existing
  `Source/android/FlowType-Android.apk` location).
- Existing installer rebuilt: `Releases/PESUDA.AI-Windows-Setup.exe`.
- SHA-256 files accompany the named APK and installer.

Binaries remain excluded from Git. Regenerate them using the retained build
helpers. Screenshots under `Reports/PESUDA-Branding/` use clearly labelled sample
text and UI fixtures; they contain no real transcript or account credentials.

## Remaining device/account checks

No Android device is connected (`adb devices` returned an empty list). Real
phone installation, OAuth consent/return, permission prompts, microphone capture,
live speech conversion and keyboard/cross-app insertion still need a device test.

Windows native form startup and interaction checks passed. The installed older
Windows app already owns the existing single-instance mutex. Launching the rebuilt
executable therefore exited through the existing single-instance path. A full
fresh-process launch of the rebuilt app remains to be checked after exiting the
installed app. Windows real-account login, microphone capture, live cloud speech
and insertion into a real target field also remain unverified in this run.

Backend integration was exercised with fixtures and stubs; production model access
and live-account behavior are not claimed as tested.

## Files added or modified

- `.gitignore`
- `BuildSupport/FloatingUiChecks.cs`
- `BuildSupport/README.md`
- `BuildSupport/build_brand_assets.py`
- `BuildSupport/verify_pesuda_windows.ps1`
- `Reports/PESUDA-Branding-Report.md`
- `Reports/PESUDA-Branding/android-compact-large-text.png`
- `Reports/PESUDA-Branding/android-english-result-night.png`
- `Reports/PESUDA-Branding/android-english-result.png`
- `Reports/PESUDA-Branding/android-floating-mic-smooth-preview.png`
- `Reports/PESUDA-Branding/android-google-sign-in.png`
- `Reports/PESUDA-Branding/android-permissions-setup.png`
- `Reports/PESUDA-Branding/android-recording-pill-night.png`
- `Reports/PESUDA-Branding/android-recording-pill.png`
- `Reports/PESUDA-Branding/web-desktop.png`
- `Reports/PESUDA-Branding/web-mobile-result.png`
- `Reports/PESUDA-Branding/web-mobile.png`
- `Reports/PESUDA-Branding/windows-alpha.png`
- `Reports/PESUDA-Branding/windows-dark.png`
- `Reports/PESUDA-Branding/windows-floating.png`
- `Reports/PESUDA-Branding/windows-icon-scales.png`
- `Reports/PESUDA-Branding/windows-light.png`
- `Reports/PESUDA-Branding/windows-minimum.png`
- `START-HERE.txt`
- `Source/README.md`
- `Source/android/app/src/main/AndroidManifest.xml`
- `Source/android/app/src/main/java/com/flowtype/app/AccessSetupActivity.kt`
- `Source/android/app/src/main/java/com/flowtype/app/CaptureActivity.kt`
- `Source/android/app/src/main/java/com/flowtype/app/DictationClient.kt`
- `Source/android/app/src/main/java/com/flowtype/app/DirectOpenAiClient.kt`
- `Source/android/app/src/main/java/com/flowtype/app/GoogleSignInFlow.kt`
- `Source/android/app/src/main/java/com/flowtype/app/MainActivity.kt`
- `Source/android/app/src/main/java/com/flowtype/app/SageUi.kt`
- `Source/android/app/src/main/java/com/flowtype/app/ShakeOverlayService.kt`
- `Source/android/app/src/main/java/com/flowtype/app/SupabaseVoiceClient.kt`
- `Source/android/app/src/main/java/com/flowtype/app/VoiceImeService.kt`
- `Source/android/app/src/main/java/com/flowtype/app/VoiceUi.kt`
- `Source/android/app/src/main/res/drawable-nodpi/flowtype_brand.png`
- `Source/android/app/src/main/res/drawable/ic_flowtype.xml`
- `Source/android/app/src/main/res/drawable/ic_pesuda_foreground.xml`
- `Source/android/app/src/main/res/mipmap-anydpi-v26/ic_launcher.xml`
- `Source/android/app/src/main/res/values-v31/brand.xml`
- `Source/android/app/src/main/res/values/brand.xml`
- `Source/android/app/src/main/res/values/strings.xml`
- `Source/android/app/src/main/res/values/styles.xml`
- `Source/android/app/src/test/java/com/flowtype/app/VoiceUiTest.kt`
- `Source/assets/pesuda/BRAND.md`
- `Source/assets/pesuda/favicon.png`
- `Source/assets/pesuda/favicon.svg`
- `Source/assets/pesuda/pesuda-floating.png`
- `Source/assets/pesuda/pesuda-icon.png`
- `Source/assets/pesuda/pesuda-logo-dark.svg`
- `Source/assets/pesuda/pesuda-logo.svg`
- `Source/assets/pesuda/pesuda-mark.svg`
- `Source/assets/pesuda/pesuda-windows.ico`
- `Source/backend/public/app.js`
- `Source/backend/public/index.html`
- `Source/backend/public/style.css`
- `Source/windows/FlowType-brand.png`
- `Source/windows/FlowType.cs`
- `Source/windows/FlowType.ico`
