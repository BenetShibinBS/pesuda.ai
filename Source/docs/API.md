# API contract

Base URL: `http://localhost:8787` for desktop development; HTTPS for remote use.

All responses use `Cache-Control: no-store`. All dictation routes require `Authorization: Bearer <session JWT>`. Tokens minted by the administrator CLI have issuer `flowtype`, audience `dictation`, and scope `dictate`. No public bootstrap token-mint or provider-key endpoint exists.

The Windows automatic-session setup additionally provisions a separate seven-day renewal credential. `POST /v1/session/refresh` accepts that credential to issue another one-hour access token; it cannot mint a renewal credential. See [automatic sessions](AUTO-SESSION.md).

## GET /health

Unauthenticated. Returns `{"status":"ok","demo":true}`. Useful to identify fixture mode; it does not test provider connectivity.

## POST /v1/dictations

Content-Type: `application/json`.

```json
{
  "audioBase64": "<standard padded base64, no data-URL prefix>",
  "mimeType": "audio/wav",
  "style": "clean"
}
```

- Audio: maximum 8 MiB after decoding. Accepted types: `audio/wav`, `audio/webm`, `audio/mp4`, `audio/m4a`.
- WAV must have RIFF/WAVE markers; WebM must begin with EBML; M4A/MP4 must contain the `ftyp` marker in the expected header position. These are container sanity checks, not a complete decoder. The provider validates audio content.
- Style: `verbatim`, `clean`, or `professional`; defaults to `clean`. All styles now translate into grammatical English; `verbatim` is the backward-compatible API value for Faithful English and does not bypass conversion.
- Clients cap capture at 60 seconds. The backend enforces bytes, not decoded duration. Add media-duration validation before accepting arbitrary public-client uploads.

Successful response:

```json
{
  "id": "request-uuid",
  "rawText": "um hello maya",
  "text": "Hello Maya.",
  "style": "clean",
  "warning": null,
  "demo": false
}
```

`warning` is non-null when English conversion fails; `text` then stays empty. `rawText` is retained for reference and must not be presented as the English result. Successful responses also contain `outputLanguage: "en"`. Empty transcripts return an empty preview and must not be inserted. If `demo` is true, the response is a fixed sample, never a transcription of the supplied audio.

## POST /v1/demo

Authenticated fixture route available only with `DEMO_MODE=true`. Body: `{"style":"clean"}`. No recording required. Disabled in live mode.

## Errors

`{"error":"Readable recovery guidance.","id":"request-uuid"}`.

| Code | Meaning |
| --- | --- |
| 400 | Malformed JSON, style, encoding, unsupported/empty container |
| 401 | Session absent, invalid or expired |
| 403 | Browser Origin does not match configured WEB_ORIGIN |
| 404 | Unknown route, or fixture route in live mode |
| 413 | Encoded request or decoded audio exceeds cap |
| 415 | Request is not JSON |
| 429 | Per-user rate limit or concurrent request cap; Retry-After provided |
| 502 | Speech recognition provider failed/timed out |
| 503 | Bounded rate-limit table exhausted |

Limits per single process: 20 dictations per minute per subject; 120 requests per minute per socket peer; one concurrent dictation per subject; four concurrent dictations globally; 100 connections. The reverse-proxy socket address is intentionally not replaced with untrusted forwarding headers. At an edge proxy, additionally apply trusted per-client connection/rate controls. In multi-instance deployments replace memory limits with shared accounting.

Provider requests time out after 45 seconds each. Native clients allow 110 seconds for transcription plus cleanup. There are no automatic retries of paid calls or text insertion, to avoid duplicated spending or output.

## Incremental English preview

Clients can send `Accept: application/x-ndjson` to receive phase, provisional text, final result and sanitized error events. Normal JSON clients remain compatible. Results include request-local speech, rewrite and total server processing durations. See [streaming preview](STREAMING-PREVIEW.md) for event shapes and completion/failure handling. Audio is still recorded before upload; this does not implement continuous live-audio recognition.
