# PESUDA.AI Groq speech trial — 2 November 2026

The owner authorized testing Groq after a Windows sample reported 11.3 seconds of speech recognition for an approximately 11.3-second recording. The existing OpenAI English rewrite is retained, including Fast mode, the translation/meaning instructions, output limits and streaming. The sage palettes, branding, auth, quota, package/signing configuration and installer configuration are preserved.

## Implementation

- Server-only `STT_PROVIDER=openai|groq` selects speech recognition. The cloud entrypoint defaults to `groq` after explicit trial approval and key-presence verification; the standalone local backend defaults to `openai`. Setting `STT_PROVIDER=openai` explicitly restores the original speech service.
- Groq uses the fixed HTTPS endpoint `https://api.groq.com/openai/v1/audio/transcriptions` and model `whisper-large-v3-turbo`.
- Only `GROQ_API_KEY` is sent to Groq. Only the existing `OPENAI_API_KEY` is sent to OpenAI for English rewriting. Both stay on the backend. Redirects remain blocked.
- WAV (Windows) and M4A (Android) use the existing upload path. No app reinstall is needed for the owner's explicitly authorized cloud trial. Android personal-key mode remains OpenAI-only.
- Groq auto-detects the input language. OpenAI's multiple `languages[]` hints are preserved for the original provider but are not sent to Groq, whose optional language parameter is singular.
- Existing Supabase Auth, confirmed-email allowlist, quotas, input limits, cancellation and streamed canonical completion apply to both speech choices. Request bodies cannot override the server's provider or credentials.
- Errors contain safe Groq-specific messages, never raw provider bodies or credentials. Rate limits, outages and missing keys do not trigger retries or paid OpenAI speech fallback.
- Health exposes `speechProvider`, `speechKeyConfigured`, and `groqKeyConfigured` presence flags; it never returns secret values. Client consent copy names both possible speech providers and OpenAI rewriting. Themes and layouts are unchanged.

## Setup and status

Prepared Supabase `flowtype` version 10 while retaining OpenAI speech. After the owner saved `GROQ_API_KEY`, verified its presence without reading or exposing the value. Activated the approved Groq trial as version **12**. Retrieved the deployed source and verified it matches the tested local files. Live health returned `configured: true`, `speechProvider: groq`, `speechKeyConfigured: true`, `groqKeyConfigured: true`, and `apiKeyConfigured: true`. Anonymous POST still returned 401. No real Groq audio request has been made by the agent; live speed and accuracy remain pending the owner's recordings.

1. Create a Groq API key on the **Free** plan at https://console.groq.com/keys.
2. Save it as `GROQ_API_KEY` in https://supabase.com/dashboard/project/xaachcvncuuruxjgooik/functions/secrets. Do not paste the key into chat or source.
3. The Groq trial is now active via the explicitly deployed Groq default. `STT_PROVIDER=groq` can also select it explicitly. The existing OpenAI key and rewrite settings were preserved.
4. Health shows `speechProvider: groq` and `configured: true`. Make the comparison recordings below. Provider key presence is not proof that the key is valid or has speech access.

Rollback: set `STT_PROVIDER=openai`; no database migration or client reinstall is needed. Existing OpenAI speech remains an explicit backup.

Groq Free usage is subject to account-specific request and audio limits. Code cannot establish the account's billing plan from the key, so verify Free in the Groq console. Groq may process audio outside the current provider's region; its published data controls apply. The published minimum billed request duration is 10 seconds on paid plans. Existing OpenAI rewrite charges still apply.

## Validation

59 backend/cloud tests passed. Coverage includes WAV/M4A bytes and MIME types, Groq/OpenAI credential separation, identical OpenAI rewrite requests, default and explicit provider selection, ignored client overrides, missing credentials, sanitized errors, rate-limit behavior without fallback, authentication, quota, streamed preview and canonical final results. All provider calls in automated tests use fixtures; no speech or rewrite generation was submitted.

Windows app compilation and installer payload/install/backup/settings-preservation self-tests passed. Android `assembleDebug`, all 106 unit tests and `lintDebug` passed. APK v2 signature, alignment, existing signing certificate, package `com.flowtype.app`, version and API levels 26–35 were verified. Native source edits change consent wording only; the backend trial works with the owner's existing clients. Updated consent-copy builds are available at `Releases/PESUDA.AI-Windows-Setup.exe` and `Releases/PESUDA.AI-Android.apk`. No provider key is present in source or app binaries.

## Comparison recordings — pending live testing

Use similar 10–15-second recordings and note speech time, English time and correctness for each. Do not infer an accuracy or latency guarantee from provider marketing benchmarks.

| Case | Required check | Result |
|---|---|---|
| English setup/OTP explanation | Negation and activation state preserved | Pending |
| Tamil question about next task | Stays a question | Pending |
| Malayalam question about next task | Stays a question | Pending |
| Tamil + English mixed | Meaning and English terms preserved | Pending |
| Malayalam + English mixed | Meaning and English terms preserved | Pending |
| Names and email address | Correct spelling; no invented content | Pending |
| Times, dates and numbers | Exact values and sequence | Pending |
| “Not activated” / “deactivated” | Correct distinction | Pending |
| Silence / no speech | No invented final text | Pending |
| Professional tone | Meaning retained while style changes | Pending |

## Sources

- Groq speech API, models and multipart parameters: https://console.groq.com/docs/speech-to-text
- Groq account-specific limits: https://console.groq.com/docs/rate-limits
- Groq data controls and retention conditions: https://console.groq.com/docs/your-data
- Supabase secret storage: https://supabase.com/docs/guides/functions/secrets
