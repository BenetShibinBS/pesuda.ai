# Optional faster English rewrite trial

The user reported approximately 4.1 seconds of server processing for one test: 1.2 seconds in speech recognition and 2.9 seconds in English rewriting. The streaming preview appeared earlier. These are user-reported single-request measurements, not a controlled benchmark.

For the existing `gpt-6.1-terra` rewrite model, `REWRITE_EFFORT=none` is an optional trial intended to reduce hidden reasoning time. The previous default remains `low`. The selected model, English instructions, speech model, language hints and streaming behavior stay the same. Supported effort values are documented on the [model page](https://developers.openai.com/api/docs/models/gpt-6.1-terra); [reasoning guidance](https://developers.openai.com/api/docs/guides/reasoning) describes the speed/quality tradeoff.

The one-step updater accepts `--rewrite-effort=none`. Repeating it with `--rewrite-effort=low` restores the previous setting. Both operations preserve the API key and session settings and restart the backend. No new Windows executable installation is required if streaming preview is already installed.

Lower effort can change output quality. It is not a guarantee of identical accuracy or a particular latency reduction. Compare the same Tamil/Malayalam phrases for meaning, names, negation, question intent and displayed English-stage duration. If those regress, restore low. No live performance or accuracy comparison has been run here.

Validation includes configuration/model compatibility and a request-level check that the model, input and rewriting instructions are identical across the two effort settings. This verifies the implementation, not model quality.
