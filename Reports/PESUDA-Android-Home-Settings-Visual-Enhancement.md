# PESUDA.AI — subtle Home and Settings visuals

Date: 4 November 2026. Phase 1 only; awaiting visual review before Phase 2.

Work started from the clean reviewed branch `feature/android-home-settings-ui`,
commit `ca69d64c6bc1f5b7d8338e9363bf41d47f0b8518`. Previous source, reports,
screenshots, review APKs and stable releases are preserved.

## Visual treatment

- Home and Settings use a very light sage ground with soft radial corner washes
  and low-contrast organic corner forms. Dark mode uses the same restrained sage
  direction. Typography, branding, layout structure and controls are retained.
- The recording card has a warmer, lighter surface with its existing fine border,
  separating it from the tinted background without a heavy shadow.
- A new original dimensional desk-microphone illustration uses soft sound-wave
  arcs in PESUDA.AI sage and ivory. The owner explicitly selected the first
  generated illustration after reviewing the options.
  It fits within the existing card in an 84dp-high decorative area with 8dp padding;
  the recording action remains the dominant control.
- Settings headings gain 24dp sage-tinted icon containers and fine section
  dividers. Header padding compensates for the badges so the list remains compact.
  Controls remain in the existing flat list; sections are not turned into cards.

The Home illustration is static. The existing recorder already animates its waveform
during real recording, and that implementation is unchanged. No recording-state
observer, pipeline callback, idle animation or background work is added.

## Assets and performance

Corner shapes, icon containers and dividers are original native Drawable geometry.
The microphone illustration was created with the **built-in image_gen tool**.
The owner selected the original first output; the later angled/ripple variants
were not selected. No stock asset, downloaded font or
additional dependency is used. Existing brand artwork is retained.

Backdrop paths and gradient shaders are rebuilt on bounds changes and reused
while drawing. The badges use cached Paint/geometry objects. There is no continuous
decorative animation. The generated PNG is archived outside the app; only a
**512 × 256 lossless WebP, 46,316 bytes**, is shipped in `drawable-nodpi`. It retains
genuine alpha transparency, works across densities and needs approximately 512 KiB
when decoded. Optimization resizes/encodes without cropping or recoloring.

Saved asset: `Source/android/app/src/main/res/drawable-nodpi/pesuda_voice_illustration.webp`.
Original and complete generation/edit prompt record:
[assets/generation-prompts.md](PESUDA-Home-Settings-Visual-Enhancement/assets/generation-prompts.md).

## Files and functionality

| File | Change |
| --- | --- |
| `Source/android/app/src/main/java/com/flowtype/app/HomeSettingsArtwork.kt` | New scoped corner backdrop, group badges and dividers |
| `Source/android/app/src/main/java/com/flowtype/app/HomeSettingsUi.kt` | Scoped sage surface colors and optional heading decorations |
| `Source/android/app/src/main/java/com/flowtype/app/MainActivity.kt` | Apply the visual treatment and assign existing Settings group icons |
| `Source/android/app/src/main/res/drawable-nodpi/pesuda_voice_illustration.webp` | Optimized original transparent microphone/ripple illustration |
| `Source/android/app/src/test/java/com/flowtype/app/HomeSettingsUiTest.kt` | Extend existing light/dark contrast assertions to corner tones and the recording surface |
| This report and `Reports/PESUDA-Home-Settings-Visual-Enhancement/` | Updated native screenshots and review evidence |

All **17** existing feature, refresh, navigation and lifecycle callback blocks
match the previous reviewed commit exactly. Authentication, Supabase clients,
backend, recording/speech, settings storage and behavior, permissions/manifest,
optional keyboard, recording results, floating microphone, shared theme, Windows,
package/version metadata and signing configuration are unchanged. No feature,
screen, billing, Premium, AccessibilityService, floating APPLY or automatic paste
is introduced.

## Screenshots

These are native Android View renders from the real Activity layouts in
Robolectric, not physical-phone screenshots. They use signed-out state and empty
credentials; the existing setup guard correctly disables Start recording.

| Screen | Previous refinement | Visual enhancement |
| --- | --- | --- |
| Home, light | ![Previous Home](PESUDA-Home-Settings-Phase1-Refined/phone-home.png) | ![Enhanced Home](PESUDA-Home-Settings-Visual-Enhancement/phone-home.png) |
| Settings, light | ![Previous Settings](PESUDA-Home-Settings-Phase1-Refined/phone-settings.png) | ![Enhanced Settings](PESUDA-Home-Settings-Visual-Enhancement/phone-settings.png) |
| Home, dark | ![Previous dark Home](PESUDA-Home-Settings-Phase1-Refined/night-home.png) | ![Enhanced dark Home](PESUDA-Home-Settings-Visual-Enhancement/night-home.png) |
| Settings, dark | ![Previous dark Settings](PESUDA-Home-Settings-Phase1-Refined/night-settings.png) | ![Enhanced dark Settings](PESUDA-Home-Settings-Visual-Enhancement/night-settings.png) |

Sixteen updated renders also cover lower Settings groups, personal-key mode,
RTL, a 320 × 568dp phone at 160% text size and an 800 × 1280dp xhdpi tablet.
Final light/dark Home and Settings renders were visually inspected for restraint,
surface separation, icon scale, grouping, alignment and readability.

## Verification

| Check | Result |
| --- | --- |
| `assembleDebug` | Passed |
| Full `testDebugUnitTest` suite | **146 passed**, 0 failures, 0 errors, 0 skipped |
| `lintDebug` | Passed: **0 errors, 78 warnings**, matching the prior warning count |
| Accessibility/layout regressions | Existing 48dp touch-height, text bounds, wrapping, scrolling, tablet centering, keyboard-inset, navigation and state checks passed |
| Contrast | Extended light/dark checks pass: secondary text at least 4.5:1 on the strongest corner tone and recording surface; primary text at least 7:1 on both |
| Existing functionality | Full suite retains Google/client, floating mic/idle/shake, Close/Cancel, recording/result/edit/Copy and keyboard insertion checks |
| APK | Signature/alignment passed; existing certificate, package `com.flowtype.app`, 0.3.14/code 17, min API 26/target API 35 |
| Package contents | Native backdrop/badges and exact selected WebP verified; no unused prototype motif, full-size source PNG, APPLY configuration or test classes packaged |
| Previous deliveries | All **36** pre-existing delivery files retain their original SHA-256 hashes after the build |

Existing lint warnings remain. No physical OPPO, microphone, live cloud/sign-in or
gesture result is claimed; no actual phone installation, permission grant or live
app dictation/auth request was performed. Built-in image generation was used only
for the explicitly requested visual asset.

## Separate review artifact

`Releases/PESUDA.AI-Android-Home-Settings-Phase1-visual-review.apk`

Size: **1,852,589 bytes**. SHA-256:
`2cfd8a8ec4e5d3f1cc49d74559a50544e8ba96761a60e8eb94efac2af450f1de`.
The packaged WebP matches the optimized selected asset byte-for-byte, and the
archived PNG matches the first generated illustration byte-for-byte.
An adjacent `.apk.sha256` file is provided. Existing certificate SHA-256:
`7ce0ec249e7657218a3d4c3353890622e8ad7fabe47a3b8a2a4c130388b732b5`.

Production source stays at **0.3.14/code 17**. This review artifact is not a normal
in-place update over a higher-code phone build; do not uninstall or clear data to
install it. Stable APKs, prior review artifacts and Windows installers were not
overwritten. Binaries remain local delivery files excluded from Git.

The commit containing this report records the enhancement; the final delivery
provides its SHA. Phase 2 has not been started.
