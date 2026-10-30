# Recommended model experiment for natural English

The inspected installed configuration uses `STT_MODEL=gpt-transcribe` and `CLEANUP_MODEL=gpt-4.1-mini`. The latest natural-English prompt update is already present in the installed provider source.

Recommendation: keep `gpt-transcribe` for recorded speech and try `gpt-6.1-terra` for rewriting the transcript into fluent English. This is a workload-based recommendation, not a measured Tamil translation benchmark. OpenAI describes Terra as efficient for clear, natural writing and text revision. [Official model documentation](https://developers.openai.com/api/docs/models/gpt-6.1-terra).

The adapter uses `reasoning.effort=low` and an 8192-token output budget for this optional model. Low effort is a latency/cost starting choice for short dictation, not a claim that it maximizes quality. The same English-only, question-preserving prompt remains active.

As of 28 October 2026, published standard text prices are $1 per million input tokens and $5 per million output tokens, with speech transcription billed separately. Account access is not verified; the same API key works only if its project can use the selected model. [Pricing on the model page](https://developers.openai.com/api/docs/models/gpt-6.1-terra).

The one-step updater accepts `--cleanup-model=gpt-6.1-terra`. It updates the existing configuration when the user runs it, preserves the API key and authentication secret, and restarts the local backend. No paid call is made by the installer. The first recording tests actual model access.

Compare the same short recordings before and after changing models. If the source transcript already has the wrong words or question intent, changing the rewrite model cannot reliably recover the missing meaning. [Speech transcription guidance](https://developers.openai.com/api/docs/guides/speech-to-text).
