# Official implementation references

Reviewed 28 October 2026. Pinned toolchain versions are deliberate compatibility choices, not a claim to be the latest releases. Provider model names are configurable.

- [Android: create an input method](https://developer.android.com/develop/ui/views/touch-and-input/creating-input-method) — `InputMethodService`, declaration, lifecycle and committing input.
- [Android: MediaRecorder overview](https://developer.android.com/media/platform/mediarecorder) — dangerous microphone permission, capture setup and foreground restrictions.
- [Android Gradle Plugin 8.9 compatibility](https://developer.android.com/build/releases/agp-8-9-0-release-notes) — API 35, JDK 17 and Gradle 8.11.1.
- [Microsoft: RegisterHotKey](https://learn.microsoft.com/en-us/windows/win32/api/winuser/nf-winuser-registerhotkey) — global hotkey registration and failure handling.
- [Microsoft: waveInOpen](https://learn.microsoft.com/en-us/windows/win32/api/mmeapi/nf-mmeapi-waveinopen) — native audio input and PCM format/callback behavior.
- [Microsoft: SendInput](https://learn.microsoft.com/en-us/windows/win32/api/winuser/nf-winuser-sendinput) — text event injection, modifier state, and integrity-level restrictions.
- [Microsoft: IsPasswordProperty](https://learn.microsoft.com/en-us/dotnet/api/system.windows.automation.automationelement.ispasswordproperty) — local protected-field metadata.
- [OpenAI: file transcription](https://developers.openai.com/api/docs/guides/speech-to-text) — multipart Transcriptions API and the documented `gpt-transcribe` workflow. The implementation uses just model and file; no legacy model-specific language fields.
- [OpenAI: text generation](https://developers.openai.com/api/docs/guides/text) — Responses API instructions and user-content separation.
- [OpenAI: GPT-4.1 mini](https://developers.openai.com/api/docs/models/gpt-4.1-mini) — configurable cleanup model baseline.
- [OpenAI: data controls](https://developers.openai.com/api/docs/guides/your-data) — endpoint-specific retention and limitations of `store:false`.


## Android floating shortcut and Supabase

- [Foreground service types](https://developer.android.com/develop/background-work/services/fgs/service-types)
- [Foreground start restrictions](https://developer.android.com/develop/background-work/services/fgs/restrictions-bg-start)
- [Background activity starts](https://developer.android.com/guide/components/activities/secure-bal)
- [Supabase function secrets](https://supabase.com/docs/guides/functions/secrets)
- [Supabase function authentication](https://supabase.com/docs/guides/functions/auth)
- [Supabase API key types](https://supabase.com/docs/guides/getting-started/api-keys)

## Google browser sign-in

- [Supabase Google provider configuration](https://supabase.com/docs/guides/auth/social-sign-in/auth-google)
- [Supabase PKCE flow](https://supabase.com/docs/guides/auth/sessions/pkce-flow)
- [Mobile callback configuration](https://supabase.com/docs/guides/auth/native-mobile-deep-linking)
- [Supabase Auth JS implementation](https://github.com/supabase/auth-js/blob/master/src/GoTrueClient.ts): verified /authorize query and /token?grant_type=pkce JSON contract.
- [Supabase Auth redirect validation](https://github.com/supabase/auth/blob/master/internal/utilities/request.go): redirect allowlist matches the mobile URL including query before callback code is appended.
- [Current changelog](https://supabase.com/changelog): reviewed Auth-relevant breaking entries. Upcoming legacy CBC cipher removal does not require app-specific cipher overrides; Android uses its platform HTTPS stack.

## First-open permission setup

- [Android runtime permission workflow](https://developer.android.com/training/permissions/requesting): modern apps request dangerous permissions at runtime; denial must be handled.
- [Android 13 notification permission](https://developer.android.com/develop/ui/compose/notifications/notification-permission): POST_NOTIFICATIONS is runtime and is not a prerequisite for starting a declared foreground service.
- [Overlay special-access settings](https://developer.android.com/reference/android/provider/Settings#ACTION_MANAGE_OVERLAY_PERMISSION): launch the system page and recheck canDrawOverlays on return.

## Compact floating mic

- [Android motion sensors](https://developer.android.com/develop/sensors-and-location/sensors/sensors_motion): accelerometer readings include gravity; filtering separates motion.
- [Accessible Views](https://developer.android.com/guide/topics/ui/accessibility/views/apps-views): retain a 48dp touch area while a visual icon is smaller.
