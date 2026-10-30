# Faster visible English without changing the models

The updated Windows client requests an incremental English preview after the recorded-audio transcription completes. It displays speech recognition / English writing phases and lets English text appear as the rewrite model generates it. The Android source client uses the same incremental protocol.

The speech model, selected English model, language hints, reasoning effort and meaning-preservation rules remain unchanged. This targets **time to first visible English**, rather than claiming shorter total model execution or guaranteed unchanged model output. A short result may still arrive almost all at once. No live latency benchmark was performed here.

The Windows status displays server processing time and separate speech/English stage durations after completion. These are request-local metadata and are not logged or persisted. They exclude any work performed on the client before the backend receives the request.

Provisional text cannot be inserted, edited or copied using the Windows app's actions until completion. An interrupted or failed rewrite clears provisional output. The final provider response replaces the provisional preview, preventing duplicate or incomplete insertion. Android also disables insertion while processing and clears failed provisional text.

## Install in the existing Windows app

The single-step updater accepts `--streaming-preview`. It closes the FlowType app at the exact installed executable path, backs up the previous executable, installs the newly compiled client plus backend source, restarts the backend and reopens the app. Finish any recording before running it. If a hidden app cannot be closed automatically, it asks you to open/close that app normally and rerun the same command; it never force-kills unrelated applications.

API key, session settings, selected models and language hints are preserved. The same session expiry rules apply. Android needs a new APK build to use the source update; no APK has been built here.

## Protocol

`POST /v1/dictations` retains the JSON request. Clients opt into incremental responses with `Accept: application/x-ndjson`. Normal JSON clients remain compatible.

- `status`: `transcribing` or `writing`.
- `delta`: provisional English text, batched to limit per-event overhead.
- `complete`: canonical final result, source transcript, warning and `timings` (`speechMs`, `rewriteMs`, `totalMs`).
- `error`: sanitized terminal error after streaming has begun.

Validation/authentication failures before streaming use normal HTTP status codes and JSON errors. Edge proxies must allow unbuffered responses. Provider streaming is parsed as SSE internally; no provider token or raw event data is exposed to clients.

## Validation

Windows executable compiled; native core checks include stream event/timing deserialization. The backend's 27 tests include fragmented UTF-8/SSE handling, absent completion, oversized output, incremental event ordering, discarding failed provisional output, and a gated test proving preview data reaches the client before generation completes. Provider calls are stubbed in these tests. Interactive app/network latency and quality must still be measured on real recordings.

References: [OpenAI streaming responses](https://developers.openai.com/api/docs/guides/streaming-responses), [latency guidance](https://developers.openai.com/api/docs/guides/latency-optimization).
