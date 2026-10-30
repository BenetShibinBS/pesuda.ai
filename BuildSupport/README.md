# FlowType build support

Current application source and test suites live in `Source`. Retained files here are reusable build/diagnostic source and final verification records. Compiled helper executables and historical migration fixtures were removed.

From the project root:

- Build Android: `python BuildSupport/build_android_apk.py`
- Verify the retained latest APK: `python BuildSupport/verify_android_apk.py`
- Build Windows: run `Source/windows/Build.cmd` from its folder.
- Build Windows installer: `python BuildSupport/build_floating_installer.py`
- Refresh source ZIP: `python BuildSupport/package_project.py`

Android staging is created automatically at `Tools/fa/project`. Build output uses the version declared in the Android project. Keep the SDK, JDK, dependency caches and `Tools/fa/android-user/debug.keystore`. Existing Java/Gradle paths are recorded in `Tools/fa/environment.json`; the shared Gradle distribution remains on C:.

To rebuild C# diagnostic helpers, compile their retained `.cs` source with the .NET Framework compiler, referencing `Source/windows/FlowType.exe` and the system assemblies used by the helper, and place a copy of that app assembly beside the diagnostic executable. Those generated binaries can be removed again after use.

Historical validation details: `Source/docs/VALIDATION.md`. Current completed-work and cleanup report: `Reports/FlowType-Completed-Work-Report.md`.
