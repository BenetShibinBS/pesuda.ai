# PESUDA.AI — OPPO installation follow-up

Date: 2 November 2026. Device reported by the owner: **OPPO K13 5G, Android 16**.

The owner reports **“App not installed.”** for the floating APPLY candidate, including after uninstalling the existing app. The supplied screenshot shows the standard generic error over WhatsApp, with the APPLY candidate document visible. It does not expose an Android PackageInstaller error code. USB debugging/device access is unavailable, so the actual device-side cause remains **unconfirmed**.

## Findings

- The original `PESUDA.AI-Android-APPLY-candidate.apk` passes signing/alignment/package checks. It is a complete standalone APK for `com.flowtype.app`, min API 26/target 35, version 0.3.14/code 17, with no native architecture-specific libraries or split dependency.
- Its certificate matches the retained stable Android APK. The original is debuggable, but **does not have a true `testOnly` flag**. A debug build alone is not proof of the installation failure.
- Android 16 supports APK Signature Scheme v2; the original APK's valid v2 signature is not, by itself, evidence of incompatibility.
- Reusing version code 17 is not, by itself, proof of failure either. The follow-up uses a higher code to make this a distinct installation/update candidate.
- OPPO installation authorization is specific to the app opening the APK. An attempt opened from WhatsApp uses a different installation source from one opened through File Manager. The documented ColorOS 15+ location is **Settings → Security & privacy → More security & privacy → Installation sources**.

## Separate installation candidate

Output: [PESUDA.AI-Android-APPLY-install.apk](../Releases/PESUDA.AI-Android-APPLY-install.apk).

This follow-up is a controlled packaging trial, **not a confirmed device fix**:

- Version **0.3.15-apply.1 / code 18**, applied only to the staging project.
- `debuggable=false`, with the Gradle test-only injection explicitly disabled.
- Existing signing configuration and certificate, package ID, permissions, app source, UI, auth and speech integration retained.
- Production source version remains **0.3.14 / code 17**. Stable APK aliases and the original APPLY candidate are preserved for comparison.
- No Android protection is disabled. No app data is cleared by the build or verification scripts, and no device uninstall is attempted.
- The existing `BuildConfig.DEBUG` check means the non-debuggable candidate accepts HTTPS advanced backend URLs and does not enable the development-only loopback HTTP exception. Normal cloud and personal-key HTTPS modes are retained.

The build helper's `--install-candidate` option requires an explicit output path and a higher candidate version code/name. All metadata/flag overrides affect `Tools/fa/project` after the source is copied, rather than modifying production Gradle configuration. The verifier's `--installable` option rejects debuggable, test-only and split APKs.

Reproduction:

```text
python BuildSupport/build_android_apk.py --install-candidate --candidate-version-code 18 --candidate-version-name 0.3.15-apply.1 --output Releases/PESUDA.AI-Android-APPLY-install.apk
python BuildSupport/verify_android_apk.py Releases/PESUDA.AI-Android-APPLY-install.apk --installable
```

## Validation

| Check | Result |
| --- | --- |
| Build | `assembleDebug`, `testDebugUnitTest`, `lintDebug` passed for the non-debuggable staged candidate |
| Android tests | **155 passed**, zero failures/errors/skips |
| Lint | Zero errors, 81 warnings; no warning-free audit claimed |
| Metadata | `com.flowtype.app`, version **0.3.15-apply.1 / 18**, min API 26/target API 35 |
| Install flags | Standalone, non-debuggable and non-test-only checks passed |
| Signing / alignment | v2 signature and alignment passed; same certificate SHA-256 `7ce0ec249e7657218a3d4c3353890622e8ad7fabe47a3b8a2a4c130388b732b5` |
| Candidate bytes | **1,284,337** (approximately 1.28 MB), architecture-independent DEX; no native ABI-specific library files |
| Candidate SHA-256 | `3d55816c9f573f40418f429ff2672df4f4fec78043a8060e9b8394f73b737d61` |
| Source boundary | Git comparison against `672ad90` confirms Android application source/configuration, Windows, backend and Supabase unchanged. Only build/verification helpers and delivery documentation change |
| Previous files | Original APPLY candidate and stable Android alias hashes remain unchanged |
| Device | **Not installed/tested here**. Actual OPPO installation failure code and root cause remain unknown |

An adjacent `.sha256` file is provided. Build/support changes and this report are backed up on the existing private `feature/android-floating-apply` branch. APK binaries remain local release artifacts excluded from Git.

## Phone installation steps

1. Transfer the **new** `PESUDA.AI-Android-APPLY-install.apk` as a document and save/download it completely.
2. Open it through the phone's **File Manager**, locating it by filename in Downloads, Recent files or WhatsApp Documents.
3. Allow installations for **File Manager** in Android/OPPO settings if prompted; authorization for a different browser/messaging app does not authorize File Manager.
4. Complete the system installer. After a successful fresh install, sign in again, accept processing, and restore microphone/floating-icon access. Enable optional floating APPLY access separately when desired.

If the same generic error persists, a device-side installation status is needed to distinguish policy, storage, package conflict, file integrity or another platform failure. No physical-device installation success or single root cause is claimed from desktop APK checks.

References: [OPPO third-party installation instructions](https://support.oppo.com/en/answer/?aid=2241417), [Android app versioning](https://developer.android.com/studio/publish/versioning), [Android 16 compatibility definition](https://source.android.com/docs/compatibility/16/android-16-cdd), [Android command-line builds](https://developer.android.com/build/building-cmdline).
