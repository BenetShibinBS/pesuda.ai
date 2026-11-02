# PESUDA.AI rewrite latency — 2 November 2026

The supplied Windows screenshot reports Total 5.8s, Speech 1.3s, English 4.5s. English rewriting accounts for approximately 78% of this measured processing time. This is one sample, not a latency benchmark. The current cloud pipeline already streams the English response and defaults to no reasoning.

Prepared an optional server setting, `REWRITE_SERVICE_TIER=fast`, for the existing rewrite model. It adds `service_tier: "fast"` only to the Responses request. It preserves the model, meaning/translation instructions, no-reasoning setting, output limits, streaming, `store: false`, authentication, quota and speech request. It applies to both Windows and Android when using this shared cloud function. Android personal-key mode is separate and is unchanged.

The standalone local backend defaults to blank, preserving existing project-tier behavior. The cloud entrypoint defaults to `fast` after the owner's explicit approval of the higher rewrite cost on 2 November 2026. `REWRITE_SERVICE_TIER=default` explicitly selects Standard processing. Invalid values fail configuration validation. Client request fields cannot select a premium tier.

OpenAI documents Fast mode at up to 2.5 times faster API speeds, with GPT-6.1 Terra Fast token prices twice Standard prices. These are provider capabilities, not measured PESUDA.AI improvements. The total dictation price will not necessarily double because the speech request is unchanged. No particular end-to-end time is guaranteed.

Sources checked 2 November 2026:
- https://developers.openai.com/api/docs/guides/fast-mode
- https://developers.openai.com/api/docs/models/gpt-6.1-terra

The owner explicitly selected “Enable Fast mode at the higher rewrite cost.” Deployed the approved cloud change as `flowtype` version 9 on 2 November 2026. Retrieved the deployed files and verified they match the tested local source. Public health returned `configured: true`; an anonymous POST still returned 401. Authentication/allowlist/quota code is preserved. No paid generation has been performed during this work. Compare several similar recordings, including mixed Tamil/Malayalam/English, against the supplied baseline. Check meaning, names, numbers, negation and question intent as well as speed. Actual Fast-mode latency and the provider's selected tier remain unverified until a signed-in live recording completes.

Validation: 50 backend/cloud tests passed, including unchanged request content apart from the selected tier, unchanged speech requests, opt-in billing defaults, invalid configuration rejection, streaming completion and prevention of client-selected premium billing. `git diff --check` passed. Native UI sources and application binaries are unchanged.

Read-only advisory review found existing quota-related notices and disabled leaked-password protection, plus an unused transcription index. No database or Auth configuration was changed for this latency task. Existing references: [quota function advisory](https://supabase.com/docs/guides/database/database-linter?lint=0029_authenticated_security_definer_function_executable), [password protection](https://supabase.com/docs/guides/auth/password-security#password-strength-and-leaked-password-protection).

Roll back by setting `REWRITE_SERVICE_TIER=default`. Removing the setting uses the approved Fast cloud default. No app reinstall is required for cloud-mode clients.
