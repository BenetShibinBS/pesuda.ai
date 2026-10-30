# Current icon update

Use FlowType-Premium-Setup.exe for the refined icon and smooth DPI-aware Windows rendering. See PREMIUM-ICON.md in Source/docs, or FlowType-Premium-Setup.md in Releases.

# Current update: clearer icon and Windows crash fix

Android0.3.6 and the Sage Fix Windows installer replace the older detailed icon. Use FlowType-Sage-Fix-Setup.exe for the Windows window-handle fix. See [current fix instructions](WINDOWS-ERROR-FIX.md) in Source/docs, or FlowType-Windows-Fix-Setup.md in Releases. The earlier Sage Mist setup notes below remain background information.

---

# FlowType Sage Mist — Android and Windows

30 October 2026 · Android 0.3.5 (8)

The approved Sage Mist design and your supplied microphone artwork are implemented. Light and dark surfaces follow the system appearance. Recording/model/provider configuration is unchanged.

## Android

1. Install **FlowType-Android-Sage.apk** over your current FlowType app. Keep the app installed so its sign-in and permissions are retained.
2. Open FlowType. Existing Google sign-in and encrypted settings continue to be used. A fresh setup still offers Google sign-in, processing consent and Android permission setup.
3. Use **Start recording** in the main screen, or **Enable shake shortcut** and tap the small floating mic. If the shortcut is already running, the main Start button uses the same recorder/restore path.
4. Press the check button to finish; review, edit or copy the English result. The tone menu retains Neutral, Casual and Formal.

The visible floating icon is still40dp with a48dp touch area. The recorder remains200dp wide/about52dp tall; the result remains260dp wide/about200dp tall. A mic left idle for30 seconds hides; shake reveals it. The idle deadline does not cancel recording or result review. Extra fields stay under More settings; saved users see fewer setup fields. You can expand More settings to change consent, personal-key mode and setup again.

This is a signed test APK using the same debug signing identity as your earlier builds. No new Android permissions were added. Real phone microphone, motion and live conversion should be checked after installing.

## Windows

Finish any recording, then open **FlowType-Sage-Setup.exe** and click its install button. It updates your configured installation at **D:\FlowType-Windows-Android-MVP\FlowType** (or lets you select it). The updater closes that installed app safely, backs up replaced Windows files and reopens it. It preserves backend/.env and the encrypted app settings.

The Windows update includes the compiled app, source, supplied artwork, multi-size icon and matching Build.cmd. The executable embeds its artwork, so no image download is needed when it runs. The smaller window, sage buttons, light/dark palette and floating/tray icon use the new design. Ctrl+Alt+Space, backend startup, session renewal, streaming preview and target checks remain in place.

Your development source is **D:\FlowType-Project\Source**. Use the installer to update the already configured Windows app. The project source folder remains available for building and review.

## Validation

87 Android tests passed with zero failures/errors; assembleDebug and lintDebug passed. APK package/version, same signing certificate and ZIP alignment were verified. Native light/dark recorder/result and main-screen renders were inspected. Windows core checks, minimum/default-size layout checks, close/reopen/floating controls and installer integrity/settings-preservation checks passed. No microphone, live API request or typing into another application was used by those checks.

PNG previews in Releases use sample text/timings. The supplied original artwork is preserved under Source/assets. A physical phone check and live recording are still needed after installation; preview timings are not performance measurements.
