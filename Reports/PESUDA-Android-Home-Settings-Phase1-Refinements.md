# PESUDA.AI — approved Phase 1 visual refinements

Date: 3 November 2026. Scope: the requested small Home/Settings visual pass only.
Phase 2 is not started and requires the owner's next approval.

The working tree was clean at approved commit
`7c3b166f587acece213e08f2e789b5e99cc201ce`. Work continues on
`feature/android-home-settings-ui`; the approved version remains in Git history
and its screenshots, report and review APK are preserved.

## Visual changes

- Home: Start recording uses 17sp medium text and a 54dp minimum height, keeping
  the existing sage fill and 360dp width cap. Its disabled appearance is slightly
  stronger (60% opacity), with the original disabled state and readiness guards.
- The existing microphone glyph is centered at 36dp in a 68dp area, with balanced
  space above/below. Card padding and caption spacing are adjusted slightly; the
  approved card, branding, typography family and layout structure remain.
- Home shortcut titles, icons, order and 56dp row treatment are unchanged.
- Settings: row/switch titles use 15sp medium type. Action rows have a 58dp minimum
  height; switches have 68dp minimum height with aligned trailing padding. Text
  uses balanced native wrapping at larger font sizes, including long action labels.
- Supporting account, consent and live-mode copy is 13sp; the Settings introduction
  is 14sp. Existing sage text colors and contrast are retained.
- Save setup remains compact and trailing-aligned, with 12dp above, 8dp below and
  a 4dp trailing inset. Google continuation retains its clear outlined treatment.
- The existing destructive-action group gets a little more separation (32dp above
  its heading). No new card, illustration, setting or screen is introduced.

## Files and behavior preservation

Only these two application files change:

- `Source/android/app/src/main/java/com/flowtype/app/MainActivity.kt`
- `Source/android/app/src/main/java/com/flowtype/app/HomeSettingsUi.kt`

All 16 existing recording, shortcut, mode, auth, Save, sign-out, key-deletion,
keyboard, preview, navigation and lifecycle callback bodies were compared with
the approved commit and match. The refresh block differs only in disabled-button
opacity; its enabled state, visibility rules and settings behavior are unchanged.

Manifest, permissions, settings persistence/encryption, authentication/Supabase
clients, backend, speech/recording implementation, recording results, floating
microphone, optional keyboard, shared theme, Windows, Gradle metadata and signing
configuration are unchanged. Tests are unchanged and run in full. No subscriptions,
Premium, billing, payment, AccessibilityService, floating APPLY or automatic paste
is added.

## Updated screenshots

These are native Android View renders from the existing Robolectric UI suite,
not physical-phone screenshots. They use empty credentials and signed-out state;
Start recording is correctly disabled until setup is complete.

| Screen | Approved Phase 1 | Refined |
| --- | --- | --- |
| Home, light | ![Approved Home](PESUDA-Home-Settings-Phase1/after/phone-home.png) | ![Refined Home](PESUDA-Home-Settings-Phase1-Refined/phone-home.png) |
| Settings, light | ![Approved Settings](PESUDA-Home-Settings-Phase1/after/phone-settings.png) | ![Refined Settings](PESUDA-Home-Settings-Phase1-Refined/phone-settings.png) |
| Home, dark | ![Approved dark Home](PESUDA-Home-Settings-Phase1/after/night-home.png) | ![Refined dark Home](PESUDA-Home-Settings-Phase1-Refined/night-home.png) |
| Settings, dark | ![Approved dark Settings](PESUDA-Home-Settings-Phase1/after/night-settings.png) | ![Refined dark Settings](PESUDA-Home-Settings-Phase1-Refined/night-settings.png) |

Additional updated renders cover lower Settings groups, personal-key mode, RTL,
the small 320 × 568dp phone at 160% font size, and the 800 × 1280dp xhdpi tablet.

## Build, test and delivery results

| Final check | Result |
| --- | --- |
| `assembleDebug` | Passed |
| Full `testDebugUnitTest` suite | **146 passed**, 0 failures, 0 errors, 0 skipped; unchanged source tests |
| `lintDebug` | Passed: **0 errors, 78 warnings**, the same warning count as the approved baseline |
| Touch targets / text | Existing checks passed for at least 48dp control heights, wrapping without clipping or ellipsis, scrolling, and centered tablet action |
| Light / dark | Updated Home and Settings renders visually inspected in both appearances; existing contrast tests passed |
| Responsive coverage | Small phone at 160% text size, standard phone, xhdpi tablet, RTL and API-35 keyboard-inset/navigation checks passed |
| Existing behavior regressions | Full suite includes floating mic, shake/idle, long-press Close/Cancel, recording/result/edit/Copy, keyboard insertion and auth/client tests |
| APK signature / alignment | Passed with the unchanged signing certificate and package metadata |
| Preserved deliveries | All **34** pre-existing delivery files match the pre-edit SHA-256 snapshot after the final build |

The larger Settings type initially exposed a long-label wrapping failure at 160%
font size. Balanced wrapping resolved it without reducing the type or changing
the existing test assertions. The legacy `Layout` constant is used for older
Android compatibility; a scoped `WrongConstant` lint annotation documents its
equivalence to the newer `LineBreaker` constant (both verified as value 2 in the
local SDK). No API requirement or behavior change is introduced by that annotation.

Sixteen updated native renders are saved in the refined folder. This is automated
Android View verification, not physical OPPO/cloud/microphone testing; no such
device/live-provider result is claimed. Existing lint warnings remain and are
outside this small visual pass.

Separate new review output:
`Releases/PESUDA.AI-Android-Home-Settings-Phase1-refined-review.apk`.

Production source remains **0.3.14 / code 17**, package `com.flowtype.app`, with the
existing signing identity. This code-17 review artifact is not a normal in-place
update over a higher-code phone package. No phone installation, uninstall, data
clear, permission grant or live provider call is part of this visual pass.

APK size: **1,849,625 bytes**. SHA-256:
`d0ad8bb5bea7f2c971b471773054804110f15523c9e2f34a54ade58ede753b35`.
The adjacent `.apk.sha256` file is provided. Existing certificate SHA-256:
`7ce0ec249e7657218a3d4c3353890622e8ad7fabe47a3b8a2a4c130388b732b5`.

All 34 pre-existing delivery files under Releases and the retained Android/Windows
source binaries were hashed before editing and are verified again after the final
build. The approved review APK and all stable release files are preserved.

The commit containing this report records the refinements; the final delivery
provides its SHA. Awaiting owner review before Phase 2.
