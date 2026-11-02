# FlowType Supabase backend

Project: VoiceFlow AI (`xaachcvncuuruxjgooik`), URL `https://xaachcvncuuruxjgooik.supabase.co`. This project replaces the earlier inaccessible project. Only the matching public publishable key is used by the current APK.

The quota migration has been applied and the `flowtype` Edge Function is deployed (version 2). OPENAI_API_KEY has been saved; public health confirmed configuration presence on 29 October 2026. To manage the secret, use [function secrets](https://supabase.com/dashboard/project/xaachcvncuuruxjgooik/functions/secrets). Keep the value out of source/chat. The default allowed app email is the email supplied by the owner, encoded in index.ts. FLOWTYPE_ALLOWED_EMAILS can override it with a comma-separated list; it is optional for this private deployment. Create/confirm the app's Auth user separately from dashboard login.

Models: STT_MODEL defaults to gpt-transcribe; CLEANUP_MODEL defaults to gpt-6.1-terra; REWRITE_EFFORT defaults to none; STT_LANGUAGES defaults to ml,ta,en. Model access depends on the provider account. Both requests remain cloud processing. No transcript/audio storage is performed.

Rewrite speed setting: `REWRITE_SERVICE_TIER=fast` selects OpenAI Fast mode for English rewriting only, retaining the same model and prompt. GPT-6.1 Terra Fast token prices are twice Standard prices. The owner approved this premium on 2 November 2026, so the cloud entrypoint now defaults to `fast`. Set `REWRITE_SERVICE_TIER=default` for Standard. This setting is server-only and is not accepted from client request bodies. The standalone local backend retains its project-tier default. See [the measured baseline and activation notes](../../Reports/PESUDA-Rewrite-Speed.md).

Groq speech trial: `STT_PROVIDER=groq` selects Groq Whisper Large v3 Turbo for audio transcription. Save `GROQ_API_KEY` in function secrets first; `OPENAI_API_KEY` is still required for the unchanged English rewrite. The owner saved the key and authorized the trial on 2 November 2026, so the cloud entrypoint now defaults to `groq`; the standalone local backend still defaults to `openai`. `STT_MODEL` and `STT_LANGUAGES` apply only to OpenAI speech; Groq uses automatic language detection and does not receive OpenAI's `languages[]` parameter. No automatic fallback or retry submits audio to another provider when Groq fails or reaches its free-tier limit. `STT_PROVIDER=openai` restores OpenAI speech. GET health returns provider/key-presence flags only. See [trial status and setup](../../Reports/PESUDA-Groq-Trial.md).

The separate `flowtype-live` WebSocket relay serves updated Windows/Android live clients using `gpt-live-transcribe`, PCM16 mono at 24 kHz, and the same Auth/confirmed-email allowlist/shared quota. It uses the existing server OpenAI key. Native clients pass Supabase JWT/public key in headers; the relay validates identity before upgrading and never accepts upstream configuration from clients. `verify_jwt=false` delegates verification to this explicit Auth check, including asymmetric JWTs. Existing recorded-speech `flowtype` remains available. See [live verification and deployment notes](../../Reports/PESUDA-Live-Transcription.md).

To deploy source changes with a separately installed authenticated Supabase CLI:

```powershell
supabase link --project-ref xaachcvncuuruxjgooik
supabase db push
supabase functions deploy flowtype --no-verify-jwt
```

Run these from the FlowType project root. Inspect migration history before db push: the included quota migration is already applied on this project, so do not blindly apply a duplicate. The function does its own Supabase Auth validation; do not remove it when using --no-verify-jwt. Set secrets through the dashboard rather than exposing key values in command history. No service-role key is needed in the APK or function source.

Request limits: 8MB audio/12MB JSON, 60-second client recording cap, 20,000-character rewrite text, 12 requests/minute and 250/day per authenticated allowed user. These are private-beta limits, not a billing system. The publishable key is public; it is not authorization to spend provider credits. User verification, the allowlist and quota enforce that boundary. Direct client access to quota rows is denied by RLS and revoked privileges.

GET /functions/v1/flowtype exposes configuration-presence booleans only. POST uses user Bearer authorization plus public apikey. The function streams NDJSON preview and canonical completion; incomplete streams are never insertable. Tests: `node --test supabase/test/handler.test.mjs`.

## Google sign-in

Android 0.3.1 includes browser Google OAuth with PKCE. Enable the Google provider and register the callback URLs using [GOOGLE-SIGN-IN.md](../docs/GOOGLE-SIGN-IN.md). Provider configuration is separate from Edge Function secrets. No backend function redeployment is needed for this client addition. Existing server identity/email checks apply to Google users as well.

## Provider authentication diagnosis history

On 29 October 2026, a read-only provider check returned HTTP401 for the configured server OpenAI credential. Replace OPENAI_API_KEY with an active OpenAI API key directly in the dashboard; do not paste it in chat. A prior configured=true health result confirms only secret presence. A real recorded request is still needed after the credential is corrected.

Version5 includes safe provider error categories and stage/status diagnostics in project logs. Raw OpenAI responses, key fragments, recordings, transcripts and user tokens are never logged by this diagnostic code. The configuration-probe helper is testable but is not invoked by the final production entrypoint. Tests: `node --test supabase/test/handler.test.mjs supabase/test/provider.test.mjs`.

Owner follow-up: after correcting the server credential, the owner reported that real voice conversion was working. No additional paid request was made by the agent to verify that report. Android 0.3.3 changes floating UI and motion detection only.
