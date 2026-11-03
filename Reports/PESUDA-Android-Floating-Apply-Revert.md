# PESUDA.AI — Android floating APPLY revert

Date: 3 November 2026.

The restored workflow is **Record → Convert → Review → Copy**. Floating results
cannot insert into another app. Edit opens the original local edit dialog; Save
updates the preview, Cancel discards edits. Copy copies the reviewed text with the
existing sensitive-clipboard flag, closes the preview, and asks the user to paste
manually. Tone selection, result Close and recorder Cancel remain available.

## Git safety and scope

- Starting branch: `feature/android-floating-apply`; working tree was clean at
  `41f57d5f2844b3323d5c57c07f73c133c1567ed6`.
- Backup branch: `codex/backup-before-floating-apply-revert-20261103`, pointing to
  that original head, also pushed to the existing repository. No history was
  reset, deleted, rewritten or force-pushed.
- Reviewed APPLY-related commits: implementation
  `fbfb8e298a12dfb8f56f2a67f8e1c5d39bb7d818`, documentation `672ad90`, installation
  tooling `808861a`, and physical installation record `41f57d5`.
- Application baseline: `07020de4a1fd921736706798bf5a49abb52eb4e7`, Android
  **0.3.14 / version code 17**. The only application-source difference from that
  baseline is renaming the edit dialog's existing local “Apply” button to “Save”.
- Dedicated commit subject: `revert(android): remove floating APPLY feature`.
  The commit containing this report is the revert commit; its full SHA is given
  in the final delivery and Git history.

## Files restored or removed

Paths below are relative to `Source/android/app/src/`.

| File | Result |
| --- | --- |
| `main/AndroidManifest.xml` | Restored baseline services and permissions; no AccessibilityService declaration |
| `main/java/com/flowtype/app/CaptureActivity.kt` | Removed session ownership, availability polling, inline APPLY editor, external insertion and confirmation; restored original preview/edit/Copy lifecycle |
| `main/java/com/flowtype/app/FloatingApplyService.kt` | Removed completely |
| `main/java/com/flowtype/app/FloatingInsertion.kt` | Removed completely, including target snapshots, node validation, expiry and insertion logic |
| `main/java/com/flowtype/app/FloatingPanelHost.kt` | Restored baseline window behavior |
| `main/java/com/flowtype/app/MainActivity.kt` | Removed APPLY setup/disclosure and target capture |
| `main/java/com/flowtype/app/ShakeOverlayService.kt` | Removed target/session capture while retaining mic gestures and launch behavior |
| `main/java/com/flowtype/app/VoiceUi.kt` | Restored original result component with Edit, Copy, tone and Close; removed APPLY button/state/hints |
| `main/res/values/strings.xml` | Removed APPLY access labels/disclosure |
| `main/res/xml/floating_apply_service.xml` | Removed completely |
| `test/java/com/flowtype/app/FloatingInsertionTest.kt` | Removed feature tests |
| `test/java/com/flowtype/app/FloatingResultApplyTest.kt` | Removed feature tests |

Removed obsolete APPLY setup/delivery reports and their three preview images.
Their original contents remain available through the backup branch and Git
history. Updated `START-HERE.txt`, `Source/README.md` and `BuildSupport/README.md`
to direct users to this restored workflow rather than old APPLY APKs.

Reusable build/verification flags remain available. The build helper now removes
orphaned files only within the checked staging `Tools/fa/project/app/src` tree
before copying current sources, preventing deleted feature code or resources
from leaking into a rebuilt APK. Stable releases are not overwritten.

## Preserved functionality and files

Git comparisons confirm no changes to the optional `VoiceImeService.kt`, keyboard
XML configuration, Settings/encrypted credentials, Google sign-in/auth classes,
recorded/live speech clients, backend/Supabase, Windows source or Gradle package,
version and signing configuration. Application resources and behavior match the
pre-APPLY baseline apart from the edit dialog label described above.

The optional keyboard retains its existing **Insert text** button and Android
InputConnection insertion path. It remains separate from the floating result.
No Accessibility access is required or requested. Sage-green branding, main
Record, floating mic, shake reveal, drag, long-press Close/Cancel and capture
restoration are retained.

## Verification

The baseline build's **132 tests passed**, with zero failures, errors or skips:
all 121 retained tests plus 11 new workflow/keyboard regression tests.

| Coverage | Passed tests |
| --- | --- |
| Floating result edit/save/cancel, exact Copy, Close, recorder Cancel | 6 |
| Optional keyboard insertion | 5 |
| Long-press Close/Cancel, tap, drag and restoration | 11 |
| Floating mic service and idle state | 19 |
| Shake/capture state and late callbacks | 12 |
| Result/recording UI, branding and settings UI | 18 |
| Floating placement | 8 |
| Access setup | 16 |
| Google sign-in flow | 11 |
| Recorded speech clients | 22 |
| Live audio buffer | 4 |

| Baseline build / package check | Result |
| --- | --- |
| `assembleDebug`, `testDebugUnitTest`, `lintDebug` | Passed |
| Lint | 0 errors, 79 warnings; not warning-free |
| Signature and alignment | Passed; v2 signature with existing certificate SHA-256 `7ce0ec249e7657218a3d4c3353890622e8ad7fabe47a3b8a2a4c130388b732b5` |
| Metadata | `com.flowtype.app`, 0.3.14/code 17, min API 26, target API 35 |
| Built manifest/resources/DEX | No APPLY service, Accessibility binding/configuration, target/session or insertion implementation classes; existing keyboard service and `BIND_INPUT_METHOD` retained |
| Baseline APK | 1,680,030 bytes; SHA-256 `8ae548883c66f93e9f4f1f311272c2eca6aa8616c2fecb0698afefe2cee1cc4c` |
| Stable deliveries | All five Android/Windows files listed below match their pre-revert SHA-256 hashes |

The separately packaged phone update also passed `assembleDebug`, all **132
tests** (zero failures/errors/skips) and `lintDebug` (**0 errors, 79 warnings**).
Signature/alignment, standalone/non-debuggable/non-test-only checks passed. Its
built manifest/resources/DEX were separately checked for the same absence of APPLY
and preservation of the keyboard service/binding. Update APK: **1,272,825 bytes**,
SHA-256 `16c45e6f6032ab4b7c76088cb7a7f0a38fab88e4a700f00db9fe731411776567`.
Both APKs use the same existing certificate listed above. All five stable hashes
were checked again after both builds and remained unchanged.

Two focused regression suites were added without changing keyboard production
code: `FloatingCopyWorkflowTest` checks the actual result activity's edit/save,
cancel, exact clipboard, Copy-and-close, provisional-output restrictions, result
Close and recorder Cancel; `VoiceImeInsertionTest` checks exact explicit commit,
no automatic submission, duplicate prevention after success, failed-commit retry,
private/password blocking, hidden keyboard and stale-input cleanup. These use
Robolectric and controlled InputConnection behavior, not real microphone/provider
calls or physical cross-app compatibility tests.

Automated native-rendered result, visually inspected; not a physical-phone image:

![Restored sage result with Edit, Copy, tone selection and Close](PESUDA-Copy-Restored/floating-result.png)

## Delivery and installation boundary

Separate baseline output: `Releases/PESUDA.AI-Android-Copy-restored.apk` with
adjacent SHA-256 file. Package remains `com.flowtype.app`; production source
remains **0.3.14 / code 17** and the existing signing identity is retained.

Separate phone-update output: `Releases/PESUDA.AI-Android-Copy-restored-update.apk`,
**0.3.14-copy.1 / code 19**, non-debuggable and non-test-only with the same signing
identity. The higher code is necessary to offer a normal update over the earlier
code-18 APPLY installation without uninstalling or clearing data. These metadata
and debuggable-flag overrides affect only the staging build, leaving production
Gradle configuration unchanged. As with the earlier non-debuggable candidate,
the development-only loopback HTTP exception is unavailable; HTTPS modes remain.

Stable files `Releases/PESUDA.AI-Android.apk`,
`Releases/FlowType-Android-0.3.14.apk`, `Source/android/FlowType-Android.apk`,
`Releases/PESUDA.AI-Windows-Setup.exe` and `Source/windows/FlowType.exe` are
preserved byte-for-byte. Old local APPLY APKs are historical artifacts, not this
delivery; no installer or APK was deleted or silently replaced.

No phone installation, uninstall, data clear, protected setting change, microphone
capture or paid provider call was performed for this revert. The earlier OPPO
installation was code 18: the code-17 baseline APK is **not** a normal in-place
update over code 18. Use the separate code-19 update package for that phone. Its
installation has not been tested on the physical device during this revert.
Do not uninstall or clear app data merely to install the baseline artifact.

Reproduce from the project root:

```text
python BuildSupport/build_android_apk.py --output Releases/PESUDA.AI-Android-Copy-restored.apk
python BuildSupport/verify_android_apk.py Releases/PESUDA.AI-Android-Copy-restored.apk
python BuildSupport/build_android_apk.py --install-candidate --candidate-version-code 19 --candidate-version-name 0.3.14-copy.1 --output Releases/PESUDA.AI-Android-Copy-restored-update.apk
python BuildSupport/verify_android_apk.py Releases/PESUDA.AI-Android-Copy-restored-update.apk --installable
```
