# FlowType Android 0.3.11 - smooth floating mic

Install `FlowType-Android-0.3.11.apk` over the existing app, then open FlowType and tap **Enable shake shortcut**. Keep the existing installation so sign-in and settings are preserved.

The floating mic now draws its green glossy surface, subtle rim and white microphone directly at the screen resolution. This removes the resampled bitmap edge and avoids a hard clipping boundary. The visible size and 48dp touch target are retained.

The 0.3.10 shake/wake recovery, 30-second idle hide, compact recorder/result UI and working cloud voice remain in this version. The app launcher artwork is retained; this change targets the floating microphone shown over other apps.

No new permissions or backend changes are required.

Validation: all 106 Android tests passed; assembleDebug, lintDebug, signature and alignment checks passed. Native rendered previews were visually reviewed on light/dark backgrounds. Edge transparency and white microphone contrast checked at multiple pixel sizes.
