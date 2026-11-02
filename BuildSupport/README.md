# PESUDA.AI build support

PESUDA.AI uses the existing sage theme and platform identifiers. Generate brand
assets with `python BuildSupport/build_brand_assets.py` (Pillow). Run the Windows
build, retained checks and screenshot renderers with
`powershell -File BuildSupport/verify_pesuda_windows.ps1`.
The script uses fixture accounts and launches native preview windows without
recording, provider calls or cross-app insertion. See the current branding report
in `Reports/PESUDA-Branding-Report.md` for exact validation and remaining tests.

Current application source and test suites live in `Source`. Retained files here are reusable build/diagnostic source and final verification records. Compiled helper executables and historical migration fixtures were removed.

From the project root:

- Build Android: `python BuildSupport/build_android_apk.py`
- Separate non-debuggable install trial: `python BuildSupport/build_android_apk.py --install-candidate --candidate-version-code 18 --candidate-version-name 0.3.15-apply.1 --output Releases/PESUDA.AI-Android-APPLY-install.apk`. Overrides affect staging only; keep the existing signing identity and production source version. See [OPPO installation follow-up](../Reports/PESUDA-Android-Install-Diagnostic.md).
- First build after adding pinned dependencies: `python BuildSupport/build_android_apk.py --online`; subsequent builds stay offline by default.
- Verify the retained latest APK: `python BuildSupport/verify_android_apk.py`
- Verify an install trial: `python BuildSupport/verify_android_apk.py Releases/PESUDA.AI-Android-APPLY-install.apk --installable`.
- Build Windows: run `Source/windows/Build.cmd` from its folder.
- Build Windows installer: `python BuildSupport/build_floating_installer.py`
- Refresh source ZIP: `python BuildSupport/package_project.py`

Android staging is created automatically at `Tools/fa/project`. Build output uses the version declared in the Android project. Keep the SDK, JDK, dependency caches and `Tools/fa/android-user/debug.keystore`. Existing Java/Gradle paths are recorded in `Tools/fa/environment.json`; the shared Gradle distribution remains on C:.

To rebuild C# diagnostic helpers, compile their retained `.cs` source with the .NET Framework compiler, referencing `Source/windows/FlowType.exe` and the system assemblies used by the helper, and place a copy of that app assembly beside the diagnostic executable. Those generated binaries can be removed again after use.

Live transcription: [implementation and verified limits](../Reports/PESUDA-Live-Transcription.md). `LiveCloudCheck.cs` uses the existing encrypted Windows sign-in to check the authenticated relay/model without audio. Optional `--synthetic <mono PCM16 24kHz WAV>` exercises billable speech and rewrite APIs with an explicit fixture; `--synthetic-buffered <WAV>` covers audio/Stop before cloud readiness. `LiveWindowChecks.cs` checks buffering, early Stop and cancellation/provisional-text safety without microphone, clipboard or network access. Pass `-ScreenshotDirectory <path>` to the Windows verification script to keep new renders separate from earlier reports. Run `npm run test:cloud` in `Source/backend` for cloud/relay fixtures.

Historical validation details: `Source/docs/VALIDATION.md`. Current completed-work and cleanup report: `Reports/FlowType-Completed-Work-Report.md`.
