# FlowType Windows cloud voice

## Use the existing Supabase backend

Install `FlowType-Cloud-Setup.exe` into the existing FlowType folder, then choose **Continue with Google** in the app. Use the Google account already enabled for voice on Android. Allow the browser to open FlowType. Accept voice processing when starting your first recording.

Cloud mode does not need the local Node backend, an OpenAI key on the PC, or manual session-token copying. The OpenAI key remains in the existing Supabase Edge Function secret. Windows sends authenticated recordings to that function and automatically refreshes its own user session.

The setup keeps the previous local connection and its files for the optional advanced mode. It backs up replaced Windows files and verifies their hashes. The current project includes the compiled app in `windows/FlowType.exe` and the complete C# source in `windows/FlowType.cs`.

## Google return to Windows

Windows uses a temporary callback listener inside the app at `http://localhost:3000/`. It listens only on IPv4/IPv6 loopback while sign-in is pending, for at most ten minutes. It is not a transcription backend and needs no Node process or OpenAI key. Port3000 must be free before starting sign-in. The existing Supabase Site URL already permits this localhost return. The browser should show a short FlowType return message; switch back to the app to record.

The listener accepts only a bounded GET to the exact localhost host, port and root path, with the app-initiated random state and PKCE code. Wrong hosts, wrong state and other methods cannot complete sign-in. Responses never echo the code, and the listener closes after completion, cancellation or timeout.

Android continues using `com.flowtype.app://auth/**` in Supabase Authentication -> URL Configuration -> Redirect URLs. Keep that mobile entry and other existing entries. The Google provider's web redirect remains the Supabase `/auth/v1/callback` URL.

`flow_state_already_used` means the old Google flow was consumed. Close that error tab and start a new attempt from FlowType. Reusing the old browser URL cannot restart sign-in. Finish account selection in the newly opened page; waiting too long can expire the pending transaction.

## Record and review

After sign-in, choose Start recording, speak, then stop. For another app, focus its text field and use Ctrl+Alt+Space. English arrives as a preview, but only a completed result can be copied or inserted. The floating icon, careful focus checks and protected-field restrictions remain in place.

Click the status badge or press Ctrl+Shift+Comma for account options. **Disconnect this PC** removes the local cloud session; it does not delete the Supabase user or sign out other devices. Local backend settings remain under the advanced option.

## Privacy and implementation

- Only the public Supabase URL and publishable app key are in the executable. No OpenAI or service-role secret is bundled or returned to Windows.
- OAuth uses an S256 PKCE verifier, random state, a bounded pending transaction, strict return-URI validation and a one-use code exchange. New sign-in/disconnect transactions supersede older exchanges.
- Access/refresh credentials and pending sign-in state are encrypted for the current Windows user with DPAPI in the local FlowType settings folder. The app requests a new login if a refresh is rejected.
- The existing Edge Function validates the user with Supabase Auth, requires the configured confirmed-account allowlist, and applies the existing shared quotas before making provider calls. WAV support was added for Windows; M4A remains supported for Android. No database schema or access-policy changes were made.
- The recommended recorded-audio model remains `gpt-transcribe`; natural English rewriting uses `gpt-6.1-terra` with reasoning effort `none`. This preserves the existing streaming output path. Network and utterance length affect latency; no fixed response time is promised.

Official references: https://supabase.com/docs/guides/auth/sessions/pkce-flow and https://developers.openai.com/api/docs/guides/speech-to-text . Validation and on-device limitations are in `docs/VALIDATION.md`.

The final build completed real-account Google sign-in and one synthetic speech/English streaming check through the deployed cloud backend. A single observed clip took about6seconds end to end; timing varies with network, utterance and service load.
