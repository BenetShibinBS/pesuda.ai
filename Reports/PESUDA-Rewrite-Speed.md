# PESUDA.AI rewrite latency — 2 November 2026

The supplied Windows screenshot reports Total 5.8s, Speech 1.3s, English 4.5s. English rewriting accounts for approximately 78% of this measured processing time. This is one sample, not a latency benchmark. The current cloud pipeline already streams the English response and defaults to no reasoning.

Prepared an optional server setting, `REWRITE_SERVICE_TIER=fast`, for the existing rewrite model. It adds `service_tier: "fast"` only to the Responses request. It preserves the model, meaning/translation instructions, no-reasoning setting, output limits, streaming, `store: false`, authentication, quota and speech request. It applies to both Windows and Android when using this shared cloud function. Android personal-key mode is separate and is unchanged.

The setting defaults to blank: existing project-tier behavior is preserved. `default` explicitly selects Standard processing; `fast` opts into Fast mode. Invalid values fail configuration validation. Client request fields cannot select a premium tier.

OpenAI documents Fast mode at up to 2.5 times faster API speeds, with GPT-6.1 Terra Fast token prices twice Standard prices. These are provider capabilities, not measured PESUDA.AI improvements. The total dictation price will not necessarily double because the speech request is unchanged. No particular end-to-end time is guaranteed.

Sources checked 2 November 2026:
- https://developers.openai.com/api/docs/guides/fast-mode
- https://developers.openai.com/api/docs/models/gpt-6.1-terra

No production deployment, premium-tier enablement or paid generation was performed for this preparation. Enabling Fast mode requires the owner's cost preference. After enabling, compare several similar recordings, including mixed Tamil/Malayalam/English, against the supplied baseline. Check meaning, names, numbers, negation and question intent as well as speed.

Validation: 50 backend/cloud tests passed, including unchanged request content apart from the selected tier, unchanged speech requests, opt-in billing defaults, invalid configuration rejection, streaming completion and prevention of client-selected premium billing. `git diff --check` passed. Native UI sources and application binaries are unchanged.

Roll back by setting `REWRITE_SERVICE_TIER=default` (or removing the setting to restore the project default). No app reinstall is required for cloud-mode clients.
