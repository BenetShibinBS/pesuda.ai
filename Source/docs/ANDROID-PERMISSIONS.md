> Current APK: 0.3.3 adds a smaller side mic and recorder/result placement beside the icon. See the accompanying Compact setup guide or project docs/ANDROID-COMPACT.md. All APK aliases are updated to this build.

# FlowType Android 0.3.2 — first-open permissions

Install **FlowType-Android-Permissions.apk** over your current FlowType app. The package and signing identity are unchanged. Existing sign-in, API key and voice settings are preserved.

## First time you open this update

1. A short **A quick setup. Then just speak.** screen lists Microphone, Floating icon, and Notifications on Android 13 or newer.
2. Tap **Set up access** once. Accept the Android microphone request and, on Android 13+, the notification request if you want shortcut controls in the notification area.
3. Android opens its **Display over other apps** settings. Select FlowType if shown in a list, turn access on, then return to FlowType. Setup checks the real grant and continues automatically.
4. Tap **Continue with Google**, accept voice processing and **Save setup**. Already signed-in users can continue with their saved account.
5. Tap **Enable shake shortcut**. Shake the unlocked phone, tap the mic, speak and tap the checkmark to get English. Review, Edit or Copy as before.

Android's installer does not grant these sensitive permissions for a modern app. Requests happen when you first open FlowType. Floating-icon access requires Android's separate settings page; FlowType cannot approve it for you. Notifications are optional if you decline them. No microphone capture or shake service starts merely by completing permission setup.

## Simple main screen

Google sign-in, voice-processing consent when needed, permission setup and shortcut controls are shown directly. **More settings** contains optional email/password login, personal API key mode, keyboard insertion, design preview, sign-out and local credential deletion. Manual credential fields stay hidden until you open this section.

## Denied or already allowed?

- **Not now** lets you continue without granting access. Recording/floating features stay unavailable until their required permissions are granted.
- Setup does not reopen denied prompts automatically. Tap **Set up app permissions** later to try again.
- If Android no longer offers the microphone prompt, setup opens FlowType's app settings after your tap. Enable microphone there and return.
- If floating access remains off after returning from Settings, setup stays on screen instead of reopening Settings repeatedly.
- Existing grants are skipped. Once setup has been completed or skipped, later app launches open the main screen. The repair setup remains available through **Set up app permissions**.
- Keyboard enable/selection is optional under More settings; Android requires you to choose it yourself. Internet and normal foreground-service declarations do not have runtime permission prompts. No accessibility service, contacts, files, SMS or location access is requested.

## Google return link

This permission update retains the existing Google PKCE sign-in flow. It does not change the Supabase dashboard's redirect settings. If the browser opens localhost after login, add `com.flowtype.app://auth/google?flow_state=*` under your Supabase project's Authentication → URL Configuration → Redirect URLs, save, then start a fresh sign-in from FlowType. See the Google sign-in setup guide for the two callback destinations.

## Validation

Build, Android lint, all 61 Android tests, APK signature/alignment and package checks passed. The included tests cover initial/returning launch routing, grouped runtime-request policy on old/new Android, denied/permanently denied microphone behavior, optional notifications, overlay grant/denial return, skipped setup, no prompt/recording on the welcome screen and collapsed credential fields. Native screen renders and APK build/lint/signature/alignment are checked before delivery. Physical-phone permission dialogs, manufacturer-specific overlay settings and live Google/voice still need device testing.

Android references: [Runtime permission requests](https://developer.android.com/training/permissions/requesting), [Notification permission](https://developer.android.com/develop/ui/compose/notifications/notification-permission), [Special overlay settings](https://developer.android.com/reference/android/provider/Settings#ACTION_MANAGE_OVERLAY_PERMISSION).
