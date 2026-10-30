# FlowType Android 0.3.8 - compact glossy panels

## Install

Install `FlowType-Android-Compact-Gloss.apk` over the current FlowType app. Do not uninstall first: using the matching signing certificate keeps the existing sign-in and settings. No API key or server reconfiguration is required.

Open FlowType, enable the floating shortcut if it is off, then shake to reveal the mic. Tap the mic, speak, and tap the check mark. Review the English result, Edit if needed, then Copy. The result panel stays near the shortcut, within the available screen area.

## UI changes

- A short result now wraps its content instead of reserving a large blank text area. Longer results use a scrollable text region, retaining the full text for editing and copying.
- Normal result width is 240dp; narrow screens and larger system text adjust that width. Header and footer controls reflow when necessary. The text viewport also respects the available height.
- Edit/Copy/tone buttons use smaller visible rounded surfaces, with separate touch targets of at least 48dp. The normal button face is about 34dp tall. The recorder remains 200dp wide and about 52dp tall, with clearer finish/cancel marks.
- Subtle satin gradients and fine borders follow the existing sage light/dark palette. These are drawn inside the app; no screen capture, backdrop blur or extra permission is used.
- The final result hides the redundant status subtitle. Recognition/English progress remains visible while processing; Copy/Edit/tone remain disabled until completion.

The speech models, cloud backend, Google sign-in, stored credentials, permissions, 60-second recording limit and 30-second idle mic hiding behavior are unchanged. Shake reveals the icon; it does not start recording.

## Source and build

Android source is in `Source/android` in the project, or `FlowType/android` inside the source ZIP. The principal UI files are `VoiceUi.kt`, `CompactOverlayUi.kt` and `FloatingPanelHost.kt`. Build with Java 17, Android SDK 35 and Gradle 8.12 using `assembleDebug testDebugUnitTest lintDebug`. The local build helper is `BuildSupport/build_android_apk.py`.

For Android touch guidance see https://developer.android.com/guide/topics/ui/accessibility/apps#touch-targets . Visible controls may be smaller than their non-overlapping touch areas.

Validation results for this update are recorded in `docs/VALIDATION.md`. Native sample renders verify layout, while a physical phone check is still needed for device-specific insets, system font settings, microphone and shake behavior.
