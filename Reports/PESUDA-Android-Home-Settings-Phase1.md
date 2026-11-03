# PESUDA.AI — Home and Settings, Phase 1

Date: 3 November 2026. Status: Phase 1 complete and ready for visual review; Phase 2
requires the owner's approval. No other screen is redesigned in this branch.

## Architecture and safety

The Android app uses the platform View toolkit in Kotlin, with programmatically
built layouts and native Activities; it does not use Compose, AndroidX navigation
or a third-party UI library. `MainActivity` previously combined Home with a hidden
“More settings” column inside one ScrollView. `Settings` owns existing preferences
and encrypted credentials. Separate components own access setup, auth callbacks,
recording/results, floating mic and the optional input-method service.

Work started from clean commit `4fd6349adc65d3862bf6379aef2fa816886085a5`, after the
completed Floating APPLY revert, on the requested new branch
`feature/android-home-settings-ui`. No user changes were discarded and no Git
history was reset or rewritten. The commit containing this report is the Phase 1
implementation commit; its SHA is included in the final delivery.

## Home

- Existing PESUDA.AI mark, tagline and sage-green palette, with a clean light
  background and matching dark appearance.
- Clear headline hierarchy and one restrained recording area. Its status reflects
  setup/readiness; the existing recorder still presents actual recording and
  conversion progress in its unchanged interface.
- Original Start recording action, readiness/consent guards and Google continuation
  action. No microphone capture or provider request occurs merely by opening Home.
- Compact permission, shake-shortcut and More settings rows with consistent line
  icons; the existing idle/lock/long-press explanation remains scrollable below.
- No history, account tier, subscription, Premium, billing or other new product
  feature was introduced.

## Settings

- A dedicated visible pane within the **same MainActivity**, entered through More
  settings or its gear shortcut. Fewer settings and system Back return to Home;
  no Activity, manifest entry or dependency was added for this navigation.
- Groups: Account, Voice processing, the existing optional email controls,
  Floating microphone, Keyboard insertion (optional), App and On this phone.
- Existing individual control names are retained. Native switches expose actual
  persisted mode/live selections, with compact action rows and small chevrons.
- Existing personal-key field, consent and Save setup behavior are retained.
  Inputs are reused across pane changes rather than rebuilt. Secret storage and
  its encryption are unchanged; no new credential persistence was added.
- Sign out and Delete saved keys and sign-in are separated from routine settings
  and use a readable, restrained destructive-action color.
- The pre-existing optional email sign-in/create-account controls were retained
  to satisfy functionality preservation. They were **not added by this redesign**.
- Existing live-speech cost information remains the existing setting caption;
  no pricing or payment screen was created.

Android 13+ registers the platform back callback only while Settings is open and
unregisters it on Home. This follows the [Android back-navigation guidance](https://developer.android.com/guide/navigation/custom-back/predictive-back-gesture)
and leaves root-screen Back with the system. Settings-pane visibility survives
Activity recreation. System/IME insets and resize behavior keep fields scrollable.

## Components and assets

| Modified/added file | Purpose |
| --- | --- |
| `Source/android/app/src/main/java/com/flowtype/app/MainActivity.kt` | Home/Settings layout and pane navigation; reuse original feature callbacks and controls |
| `Source/android/app/src/main/AndroidManifest.xml` | Enable modern system Back for MainActivity only; permissions and service registrations unchanged |
| `Source/android/app/src/main/java/com/flowtype/app/HomeSettingsUi.kt` | Launcher-only typography, flat rows, switches, fields, responsive column and native line-icon drawables |
| `Source/android/app/src/test/java/com/flowtype/app/HomeSettingsUiTest.kt` | Native rendering, touch/text bounds, navigation, state/persistence, existing routes, contrast, insets and modern Back checks |
| This report and `Reports/PESUDA-Home-Settings-Phase1/` | Before/after visual evidence and verification |

The line icons are original source-drawn Android Drawable geometry. Existing brand
artwork is reused. No generated raster illustration, stock imagery, external font,
icon package or additional build dependency was added. No image-generation tool
was used. The earlier Superflow images were not available in this attachment;
the supplied design direction and existing PESUDA.AI design system guided the work.

## Functionality boundaries

Git comparisons confirm that `Settings`, Google auth classes, Supabase/recorded/live
speech clients, backend, Windows, permissions/service registrations, Gradle/package/version and
signing configuration, shared `SageUi`/`VoiceUi`, recorder/result activities,
`ShakeOverlayService` and `VoiceImeService` remain unchanged.

The existing recording, shortcut enable, cloud/personal-mode selection, Google
sign-in, optional email sign-in/signup and Save setup callback bodies were also
compared against the starting commit and remain unchanged. Sign-out, local key
deletion, permission setup, keyboard setup/picker and microphone-off preview keep
their original calls.

There is no AccessibilityService, floating APPLY, automatic insertion or automatic
paste. Optional keyboard Insert text remains independent and unchanged. Speech
language support, tone selection, result Edit/Save/Cancel/Copy, floating drag,
shake/idle behavior and long-press Close/Cancel are outside this redesign.

## Before/after screenshots

These are **native Android View renders from Robolectric**, captured with the real
Activity layouts. They are not phone screenshots or HTML mockups. Test state is
signed out with empty credentials; no real user data or keys appear. The old
Settings image shows the expanded column scrolled to its original controls.

| Screen | Before | Phase 1 |
| --- | --- | --- |
| Home, 360 × 800, mdpi | ![Home before](PESUDA-Home-Settings-Phase1/before/home.png) | ![Home after](PESUDA-Home-Settings-Phase1/after/phone-home.png) |
| Settings, 360 × 800, mdpi | ![Settings before](PESUDA-Home-Settings-Phase1/before/settings.png) | ![Settings after](PESUDA-Home-Settings-Phase1/after/phone-settings.png) |

Additional native renders in the `after` folder cover lower settings groups,
personal-key mode, night mode, a 320 × 568dp phone at 160% text size, an 800 ×
1280dp tablet at xhdpi, and an RTL device configuration. RTL checks preserve the
existing English UI labels; they do not claim new translations.

Visual review checked spacing, typography, alignment, readable sage contrast,
48dp minimum touch heights, wrapping labels, scroll access and the separation of
destructive actions. No change to recording-result/floating UI was needed.

## Build and tests

| Final check | Result |
| --- | --- |
| `assembleDebug` | Passed |
| `testDebugUnitTest` | **146 passed**, 0 failures, 0 errors, 0 skipped: all 132 retained checks plus 14 new Home/Settings checks |
| Existing regressions | Floating mic/idle/shake, long-press Close/Cancel, recording/result/edit/Copy, optional keyboard insertion and Google/client tests all included in the successful full run |
| `lintDebug` | Passed: **0 errors, 78 warnings** |
| Responsive rendering | Phone 360 × 800dp; small phone 320 × 568dp at 160% font scale; tablet 800 × 1280dp at xhdpi; light/night and RTL configurations |
| Touch/text geometry | Visible controls retain at least 48dp height; labels wrap without ellipsis/vertical clipping or horizontal overflow; tablet recording action centered |
| Contrast | Normal secondary/destructive text checked at 4.5:1 minimum in light and dark palettes |
| Navigation / keyboard | Pane changes, unsaved input retention, recreation, legacy Back, API-35 callback registration/removal, system/IME insets and resized viewport checks passed |
| Native visuals | 2 before and 16 after renders captured; final light, dark, large-text, tablet and RTL layouts visually inspected |
| APK signing/alignment | Passed; existing v2 signing certificate SHA-256 `7ce0ec249e7657218a3d4c3353890622e8ad7fabe47a3b8a2a4c130388b732b5` |
| APK metadata | `com.flowtype.app`, 0.3.14/code 17, min API 26/target API 35, architecture-independent DEX |
| APK contents | Native Home/Settings code present; no test classes, Floating APPLY or Accessibility binding/configuration; keyboard service remains registered |
| Stable deliveries | All 7 earlier Android/Windows/restoration files retain original hashes after the final build |

The API-35 back test explicitly models predictive-back-enabled platform metadata
inside the test VM because Robolectric does not populate that native opt-in from
the manifest adapter. It tests real registered callback objects and their removal;
it is not a physical predictive-gesture animation test. No production hidden API
or platform-metadata override is used.

Lint is not warning-free. Remaining categories include existing hardcoded UI
strings, drawing allocations, RTL padding, view constructors, launcher/data-backup
recommendations and existing access/service findings. One expected warning notes
that the new MainActivity Back opt-in applies only on API 33+: older devices use
the guarded legacy Back path. No permission or service behavior was altered to
silence unrelated warnings.

The tests use local controlled clients/Android framework behavior. They do not
constitute a live Google sign-in, real microphone/cloud conversion, physical
keyboard or OPPO/OEM gesture test. No live account operation, paid dictation call,
phone installation, permission grant or security-setting change was performed.

## Review delivery

Separate review artifact:
`Releases/PESUDA.AI-Android-Home-Settings-Phase1-review.apk`.

Production source remains **0.3.14 / code 17**, package `com.flowtype.app`, with the
existing signing configuration. The review APK has code 17 and is not a normal
in-place update over the earlier code-18/code-19 phone packages. It is a build
verification artifact for this review; do not uninstall or clear data to install
it. No phone update was attempted as part of this UI phase.

Review APK: **1,849,130 bytes**; SHA-256
`de73da2d95da484131589be00e0c18b6bb146f995b683afdbc9d8acd6a77996a`.
An adjacent `.apk.sha256` file is provided. APK binaries remain local artifacts
outside Git; source, this report and screenshot evidence are committed for review.

All seven earlier stable/restoration Android and Windows delivery files were
checked against their original SHA-256 hashes and are unchanged. Existing release
APKs, installers, signing material and the prior revert deliverables were not
overwritten. Only the separate new review artifact is produced.

Phase 1 ends with Home/Settings review. No Profile, result, floating-mic or other
screen redesign is started. Awaiting the owner's review before Phase 2.
