# FlowType Android 0.3.4 — mini panels and 30-second icon hide

Install **FlowType-Android-Mini.apk** over the current FlowType app. Google sign-in, permissions and provider settings are retained.

## Smaller voice panels

- Recorder width is **200dp**, down from 288dp. Its height is about **52dp** at standard font size. Cancel/finish circles look smaller while retaining 48dp touch areas.
- Result width is **260dp**, down from 320dp. Its height is about **200dp** at standard font size, with scrollable 14sp English text and Edit/Copy controls.
- **Neutral ▾** in the result header opens Neutral, Casual and Formal. Tone changes still rewrite the same transcript without another speech request.
- Recorder, result and error panels stay near the mic location and are constrained to the usable screen area.

## Auto-hide

1. Tap **Enable shake shortcut**. The small mic appears.
2. After **30 continuous seconds without mic interaction**, only the icon hides. The enabled shake listener keeps running while the phone is unlocked.
3. **Shake again** to reveal the mic at its saved location. The notification's Show icon action and the app's Enable/Show mic controls also reveal it.
4. Tapping/dragging the icon or shaking while it is visible restarts the 30-second countdown. Holding/dragging the icon does not hide it under your finger.
5. Recording, processing, editing and reading the result are not closed by this icon timer. Closing/copying the result restores the icon with a fresh countdown.

Screen-off/lock hides the icon and pauses sensing. Unlocking resumes sensing without automatically revealing an idle-hidden icon; shake to show it. **Turn off shortcut** stops the service and its pending timer. Android can still stop a background service; if that happens, reopen FlowType and enable the shortcut again.

The timer monitors FlowType's own icon interactions only. No touches in other apps, screen contents or motion history are collected. No extra permissions, boot startup or battery-protection override are introduced.

## Validation limits

Automated tests check exact timeout boundaries, reset/drag/cancel behavior, service-level hide/reveal with synthetic shake events, unlock and stop behavior, compact panel sizes, tone-menu callbacks and all existing auth/permission/capture guards. Native UI renders are sample views. Final build, lint, tests and APK verification are checked before delivery. Real-phone size, timing and motion still need device testing.
