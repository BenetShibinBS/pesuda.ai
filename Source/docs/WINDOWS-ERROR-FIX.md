# FlowType window-handle fix and clearer icon

30 October 2026 · Android0.3.6/code9

## Windows

Run **FlowType-Sage-Fix-Setup.exe** and install into the existing FlowType installation. The default is D:\FlowType-Windows-Android-MVP\FlowType. The installer keeps backend/.env and encrypted app settings, backs up replaced Windows files, and reopens the app. Finish recording before updating.

The detailed square image is replaced with a flat sage microphone mark, also used in the tray and main screen. The floating Windows control is now48px instead of58px and uses a circular window region so no colour-key fringe or white box is needed.

The previously reproduced Error creating window handle failure came from the editor's unsafe native-scrollbar switching during handle creation/layout. The editor now keeps a standard vertical-scrollbar style and never changes it in handle/size callbacks. The native scrollbar may remain visible for short text. This avoids native window recreation when text arrives or the form changes size.

The prior build failed the native regression with the same Win32 window-handle exception. The corrected build passed24 maximum-length text/resize cycles with zero editor handle recreations, plus4 panels with3 hide/reopen/size cycles each. Core, light/dark/minimum-size, floating controls and installer preservation checks passed.

If an unexpected window error happens again, FlowType exits instead of leaving the generic Continue/Quit crash dialog. It records error type, numeric codes and stack method names to %LOCALAPPDATA%\FlowType\last-error.txt. Exception message contents, dictated text, tokens and provider keys are not logged.

## Android

Install **FlowType-Android-Sage.apk** over the current app to get the matching flat icon. The package/signing identity is unchanged.87 tests, build, lint, signing and ZIP alignment checks passed. No recording/provider/authentication configuration changed; the30-second idle hide remains in place.

The original detailed image remains in Source/assets as an inactive reference. Current SVG, PNG and ICO assets are the flat voice mark. No microphone, live provider call, external-app insertion or physical-phone run was used for these checks. Please try one recording after installation.
