# FlowType refined icon and smooth Windows rendering

30 October 2026 · Android0.3.7/code10

## Install

- Windows: finish recording, run **FlowType-Premium-Setup.exe** and install into the existing configured FlowType folder. Backend and encrypted settings are preserved. The installer includes the required display configuration and reopens the app.
- Android: install **FlowType-Android-Sage.apk** over the existing app for the matching icon. The previous package/signing identity is retained.

The refined sage mark has a restrained gradient, subtle rim and soft shadow with a clearer microphone silhouette. Current assets are in Source/assets/flowtype-voice-mark.svg, with512px PNG and multi-resolution ICO build copies.

Windows now uses a32-bit premultiplied-alpha surface with UpdateLayeredWindow. The previous hard elliptical window region was removed; the bitmap's smooth alpha controls the edge. The floating button remains48 logical pixels, with per-monitor DPI awareness in FlowType.exe.config and a Windows10-compatible manifest. State changes redraw the surface while keeping the same HWND. Click, drag, no-activate/topmost behaviour and context-menu actions are retained. No recording or backend change was made.

## Checked

- Native Windows alpha upload succeeded at96DPI/48px. Transparent corners and partial-alpha edges were verified, and the native click action fired once.
-60 native state redraws kept the same HWND and GDI resources remained31 ->31 in the test process.
- Light/dark samples were rendered at48/60/72/96px (100/125/150/200% sizes). These compare rendering sizes; live movement across monitors with different DPI still needs the user's display setup.
- Windows minimum/default light/dark layouts, floating lifecycle, core and installer preservation checks passed. The earlier editor regression again passed24 maximum-length text/resize cases with zero handle recreation, and repeated hide/reopen cycles.
- Android87 tests, build and lint passed; APK version, same signing certificate and ZIP alignment verified. A physical-phone recording/motion test was not performed.

The installer carries the display configuration. Do not copy only the EXE when updating an older installation; use the installer or current project updater. Settings, models and keys are unchanged.

Technical references: https://learn.microsoft.com/en-us/windows/win32/api/winuser/nf-winuser-updatelayeredwindow and https://learn.microsoft.com/en-us/dotnet/desktop/winforms/high-dpi-support-in-windows-forms
