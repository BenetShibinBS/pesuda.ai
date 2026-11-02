# PESUDA.AI — OPPO installation follow-up

Date: 2 November 2026. Device reported by the owner: **OPPO K13 5G, Android 16**.

The owner reported **“App not installed.”** for both APPLY candidates, including after uninstalling the existing app. The supplied screenshots showed a generic error without an Android error code. The phone was subsequently paired over owner-authorized wireless ADB.

**Resolved on the reported phone:** the preserved 0.3.14 APK installed successfully, followed by a normal same-certificate update to the full **0.3.15-apply.1 / code 18 APPLY APK**. The updated app opens successfully. No verifier, security service or permission protection was disabled; app data was retained through the update. The exact verifier's reason for rejecting the earlier fresh-install attempt remains unattributed.

## Findings

- The original `PESUDA.AI-Android-APPLY-candidate.apk` passes signing/alignment/package checks. It is a complete standalone APK for `com.flowtype.app`, min API 26/target 35, version 0.3.14/code 17, with no native architecture-specific libraries or split dependency.
- Its certificate matches the retained stable Android APK. The original is debuggable, but **does not have a true `testOnly` flag**. A debug build alone is not proof of the installation failure.
- Android 16 supports APK Signature Scheme v2; the original APK's valid v2 signature is not, by itself, evidence of incompatibility.
- Reusing version code 17 is not, by itself, proof of failure either. The follow-up uses a higher code to make this a distinct installation/update candidate.
- OPPO installation authorization is specific to the app opening the APK. An attempt opened from WhatsApp uses a different installation source from one opened through File Manager. The documented ColorOS 15+ location is **Settings → Security & privacy → More security & privacy → Installation sources**.

## Separate installation candidate

Output: [PESUDA.AI-Android-APPLY-install.apk](../Releases/PESUDA.AI-Android-APPLY-install.apk).

The packaging change alone did **not** resolve the initial fresh installation. The same candidate later installed successfully through the baseline-then-update sequence recorded below:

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
| Device | **OPPO K13 5G / CPH2729, Android 16 / API 36**, confirmed through the authorized connection |
| First full-candidate device attempt | Failed: `INSTALL_FAILED_VERIFICATION_FAILURE: Install not allowed for file:///data/app/vmdl…tmp` |
| Preserved baseline | Stable **0.3.14 / code 17** installed successfully and MainActivity opened |
| Full APPLY update | Same non-debuggable **0.3.15-apply.1 / code 18** APK installed successfully using a normal `install -r --no-streaming` update |
| Updated launch | `am start -W` returned **Status: ok**, cold MainActivity launch **574 ms**; app process confirmed running |
| Optional service | Installed manifest registers `FloatingApplyService` with `BIND_ACCESSIBILITY_SERVICE`; it was **not enabled by the tools** |
| Protection/data | `verifier_verify_adb_installs` remained **1** before and after; no verification setting changed, no security service disabled, no app-data clear/uninstall command issued. App data-directory identity was retained between the baseline and update |
| Remaining physical checks | Microphone recording, sign-in, live speech, Accessibility opt-in and actual cross-app Apply/Copy behavior were not exercised in this installation check |

An adjacent `.sha256` file is provided. Build/support changes and this report are backed up on the existing private `feature/android-floating-apply` branch. APK binaries remain local release artifacts excluded from Git.

## Physical-device diagnostic result

The phone advertises both Google Play's verification receiver and OPPO's `com.oplus.stdsp` package verification receiver. This establishes the configured verifiers, **not which one rejected the APK**. The initial full-candidate rejection was a package-verification failure, not an inferred signing/version failure from the generic dialog.

The retained baseline succeeded with the same package/signing identity. The full APPLY APK then succeeded as a standard update without changing any verifier settings or granting protected access. This is an observed successful recovery sequence on this device; it does not establish why the verification decision differed, nor prove all fresh installations of the full APK will succeed.

Google documents that sideloaded apps requesting accessibility access may be blocked in some markets. The new AccessibilityService is therefore a plausible factor, **not a proven classification or attribution in this case**. No appeal, APK upload to a scanning/review service, or change to the accessibility-tool designation was performed.

## File installation steps for future testing

1. Transfer the **new** `PESUDA.AI-Android-APPLY-install.apk` as a document and save/download it completely.
2. Open it through the phone's **File Manager**, locating it by filename in Downloads, Recent files or WhatsApp Documents.
3. Allow installations for **File Manager** in Android/OPPO settings if prompted; authorization for a different browser/messaging app does not authorize File Manager.
4. Complete the system installer. After a successful fresh install, sign in again, accept processing, and restore microphone/floating-icon access. Enable optional floating APPLY access separately when desired.

The reported phone now has code 18 installed. Further trials should update that installation without removing its data. The file-manager route remains a separate manual installation path; the confirmed recovery above used authorized wireless ADB. Installation and launch are verified; actual voice/field-insertion functionality still needs deliberate user testing.

References: [OPPO third-party installation instructions](https://support.oppo.com/en/answer/?aid=2241417), [Android app versioning](https://developer.android.com/studio/publish/versioning), [Android 16 compatibility definition](https://source.android.com/docs/compatibility/16/android-16-cdd), [Android command-line builds](https://developer.android.com/build/building-cmdline), [Play Protect developer guidance](https://developers.google.com/android/play-protect/warning-dev-guidance).
