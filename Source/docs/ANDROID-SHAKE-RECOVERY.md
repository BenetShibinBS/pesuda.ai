# FlowType Android 0.3.10 - wake and shake recovery

Install `FlowType-Android-0.3.10.apk` over the existing FlowType app. Do not uninstall first. Open FlowType and tap **Enable shake shortcut** once after updating.

## What changed

Fixed a wake/unlock timing gap: the previous monitor could stop retrying if Android still reported the phone as locked when SCREEN_ON or USER_PRESENT arrived. A small scheduled check now resumes the sensor after unlock, including when the broadcast is missed. The check does not keep the phone awake or collect motion while locked/screen-off. Stalled sensor delivery is still reattached after six seconds.

Turning the shortcut off cancels recovery immediately, including late wake events. Reopening FlowType also checks the existing monitor instead of assuming an already-running service is healthy.

The mic still hides after 30 seconds idle. Shake reveals it; tapping starts recording. Wake alone does not reveal it. Google sign-in, voice processing, UI and existing permissions are unchanged.

## Check on your phone

1. Enable shake, then wait for the mic to hide after 30 seconds.
2. Give the unlocked phone a deliberate back-and-forth shake; the mic should return.
3. Lock/unlock the phone, wait two seconds, then repeat. Try several cycles.
4. If it misses, check whether the **FlowType voice shortcut is on** notification is still present. **Show icon** in that notification is an immediate fallback.

If the notification disappears, Android may have stopped the app. Open FlowType again; check the phone's FlowType app battery settings for permission to run in the background. Force-stop and manufacturer-specific background restrictions cannot be overridden by this fix.

Automated tests cannot establish reliability on the user's physical phone. No microphone recording or paid cloud requests are needed for this fix.

Validation: 105 tests passed; Android build/lint and APK signature/alignment checks passed. Version 0.3.10 (13), using the existing signing identity.
