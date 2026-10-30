# Privacy, security and deployment

## Android 0.3 Supabase and floating recorder

The current default phone flow is: sign in via Supabase Auth → shake foreground service reveals a draggable mic → tap opens visible CaptureActivity → MediaRecorder AAC/M4A → authenticated Supabase Edge Function → OpenAI transcription → streamed English cleanup → editable result → explicit Copy. The optional IME commits reviewed text through InputConnection. No PC is needed. Personal-key mode remains an optional advanced fallback.

The screen-on accelerometer service is declared specialUse and shows a notification. It never records audio. Screen-off/lock unregisters the sensor and cancels capture. There is no boot receiver, wake lock, accessibility service or ambient microphone. A capture state/generation gate prevents cancelled, partial or stale requests from becoming final results. Tone changes rewrite the transcript without another speech request. Manual edits become the source for later tone revisions.

The edge function independently verifies the user JWT through Supabase Auth, requires a confirmed allowlisted email and applies database-backed per-user quotas (12/minute, 250/day) before provider calls. verify_jwt=false is intentional because verification occurs in the function and supports asymmetric user JWTs. Public publishable settings are in the APK; OpenAI credentials remain in secrets. RLS plus revoked table privileges prevent client access to request counters. Recordings/transcripts are processed in memory and not inserted into the existing transcriptions table.


Android 0.2.0 also includes a personal phone-only mode that calls OpenAI directly using an owner-supplied, Keystore-encrypted API key. The backend-centric flows below describe server mode. See [phone-only setup and security boundaries](ANDROID-STANDALONE.md).

## Data boundaries

| Data | Location and lifetime |
| --- | --- |
| Provider API key | Backend environment only; never sent to clients |
| Session token | One-hour bearer credential; DPAPI-encrypted on Windows, AES-GCM with Android Keystore on Android; browser holds it in memory |
| Windows audio | In-memory PCM/WAV until request completion or cancellation; never deliberately written to disk |
| Android audio | App-private temporary cache file, deleted on request completion or recording cancellation; crash remnants purged when the launcher next opens |
| Backend audio/text | Request memory only; no application database, temporary recording files or payload logging |
| Native transcript preview | Local memory until clear/insert/process exit; no transcript history feature |
| Copied text | System clipboard only after explicit Copy; OS clipboard history/sync may retain it |
| Provider data | Governed by provider account/endpoint controls; separate from this application's storage choices |

Memory release is subject to managed garbage collection and OS behavior. There is no claim of forensic erasure or protection from a compromised OS/user session. Android backups are disabled for the app. Windows token encryption is scoped to the current Windows user, not to this executable; other processes running as that user remain trusted.

Transcription receives audio. Cleanup receives the raw transcript only. Existing application text, screenshots, contacts and screen contents are never uploaded. The app does not run an Android AccessibilityService and does not implement global keystroke logging. Windows uses accessibility metadata only to check the target field; this is not a screen-reading feature.

## Provider retention

Responses requests set `store:false`. This does **not** itself establish organization-wide Zero Data Retention. Endpoint-specific provider retention, abuse monitoring and eligible account controls must be evaluated for the deployed account. The current OpenAI data-controls documentation describes different handling for audio transcription and Responses; check it before publishing a retention promise. [OpenAI data controls](https://developers.openai.com/api/docs/guides/your-data).

## Implemented controls

- Explicit capture and cloud-processing disclosure; no background trigger beyond the user's global shortcut.
- Runtime microphone permission on Android, desktop privacy guidance on Windows.
- Recording caps and lifecycle cancellation; password/private input guards; user review before insertion.
- Server rejects missing/weak configuration and live mode without a provider key.
- Random HS256 signing secret; signature comparison in constant time; issuer/audience/scope/time/subject validation. No embedded shared application credential.
- Byte caps, strict base64 validation, container sanity checks, per-user quotas, bounded rate-limit memory, concurrency and connection caps.
- Provider timeouts, no redirects with bearer credentials, no automatic paid-call retry, sanitized errors.
- Browser CSP, same-origin checks, no CORS wildcard, no storage/cookies for browser tokens.
- Cleanup treats dictation as data and has no tools. Prompt constraints cannot guarantee perfect meaning preservation or injection resistance; preview/original recovery are part of the safety boundary.
- Windows checks the saved window, process, field, focus, password metadata and modifier keys before input. No elevation request. Insertion can still race with another process changing focus at the OS boundary; always verify important text. Partial insertion is reported and never automatically retried.

## Private HTTPS deployment

1. Keep `HOST=127.0.0.1` for a reverse proxy on the same machine. Set `DEMO_MODE=false`, a unique secret, the provider key, and `WEB_ORIGIN=https://your-domain`.
2. Use the Caddy example in `deploy/Caddyfile`. Configure your domain/DNS and run the backend as an unprivileged service. Serve only TLS publicly and leave port 8787 private.
3. Provision separate subject tokens per tester from the administrator CLI. Tokens are sent only over HTTPS outside loopback development. Do not put the signing secret or provider key in a mobile build, browser bundle, repository, container image or distributable ZIP.
4. Rotate `AUTH_SECRET` to revoke all current sessions if compromised. There is no individual refresh/revocation database in this version.
5. Configure provider project budget alerts/caps, restricted provider credentials, edge connection/rate limits, secret storage, patching and metadata-only monitoring. Never enable body/header payload logging.

The optional container uses a private env file at runtime. A live server inside a container may bind `0.0.0.0`; publish its port only to host loopback. Demo mode deliberately refuses non-loopback binding and is intended to run directly with Node.

## Before a public launch

Replace administrator-issued sessions with real identity/login, rotation and revocation; implement daily spending controls and distributed quotas; validate audio duration on the server; measure speech/cleanup reliability; complete device/focus/accessibility tests; sign releases and updates; publish accurate store disclosures and a privacy policy that names your operator and provider handling. A generated development project is not an independent security audit or store approval.

## Google sign-in update

Google OAuth runs in the system browser through Supabase using SHA-256 PKCE. The APK stores an encrypted short-lived verifier and state, validates the narrow custom callback URI and consumes it once. Tokens in callback fragments are never accepted. Session writes are guarded against concurrent sign-out. Google passwords and client secrets are never entered into or bundled with FlowType. The existing server allowlist remains in force. See GOOGLE-SIGN-IN.md for setup, validation limits and the production App Link improvement.

## First-open permission setup

Permissions are requested after a deliberate setup action on first open. A grant is never treated as consent to record or upload: explicit mic actions and the existing cloud-processing consent remain required. The access introduction can be skipped, denied requests do not automatically loop and no services start during setup. Notification denial does not prevent the permitted foreground shortcut; its notification declaration is still required by Android. Existing manifest permissions are unchanged. Optional manual credentials are collapsed by default.

## Provider error diagnostics

Provider failures may log only an application-controlled category, processing stage and HTTP status. Raw provider error messages are discarded because they can contain key fragments or request data. No recordings, transcripts, credentials or user tokens are included. The owner-only investigation used a temporary read-only models check, then removed its invocation; the deployed entrypoint does not run recurring credential probes.

## Compact mic behavior

The side icon is shown on explicit shortcut enable and restored after a user-initiated recorder closes. A shake or restored icon never starts the microphone. Only normalized icon coordinates are saved; no screen contents or motion history are stored. Sensing remains screen-on/unlocked only. No additional permission, wake lock, boot receiver or battery-setting override is added. Capture restoration is app-scoped and generation-checked; stopping the service prevents late events from bringing it back.

## Idle-hidden shortcut

Thirty-second hiding removes the icon but intentionally leaves the user-enabled shake listener active while unlocked. Recording and server processing do not start or stop because of this timer. Only icon interactions reset the countdown; no global touch monitoring or accessibility access is introduced. Stopping the service removes timer callbacks, and screen-off still pauses sensing.
