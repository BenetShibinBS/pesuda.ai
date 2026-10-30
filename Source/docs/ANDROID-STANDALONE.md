> Historical 0.2 guide. Current 0.3 APK defaults to Supabase. Use **More settings → Use my own OpenAI key** for personal direct mode; the old Phone-only switch is replaced. See [current setup](ANDROID-SHAKE-SUPABASE.md).

# FlowType phone-only APK — 0.2.0

Install `FlowType-Android-Standalone.apk` on Android 8 or newer. It can update the earlier FlowType APK without uninstalling it. This is a signed personal-use test build.

1. Open **FlowType** and keep **Phone-only mode (no PC)** enabled.
2. Paste your own OpenAI API key into the app once. Do not send the key through this chat. Accept cloud processing and tap **Save setup**.
3. Tap **Allow microphone**, then **Enable FlowType keyboard**, then **Choose FlowType keyboard**.
4. Tap the app's test field or a text field in another app. Select FlowType, tap **Record**, speak, then **Stop & transcribe**. Review the English result and tap **Insert text**.

You need internet, a valid OpenAI API key and available API usage/credits. Your Windows PC, Node server, USB forwarding and backend session tokens are not needed in phone-only mode. The app sends each deliberate recording directly to OpenAI for transcription, then rewrites the transcript into natural English. It does not run the speech models offline on the phone.

## Personal key and privacy

No real API key is included in the APK. You enter your own key at runtime, and it is encrypted at rest using an Android Keystore AES-GCM key. The API key is sent only in HTTPS authorization headers to the fixed api.openai.com origin; redirects are blocked. Android settings screenshots and app-switcher previews are blocked while the setup activity contains the key. Credentials can be deleted in the app.

This is a personal-use BYOK build. Encryption at rest does not make a compromised or rooted phone safe. For public commercial distribution with a developer-owned/shared key, retain a hosted backend and proper user authentication. Do not preload or share a real developer key inside an APK. See [OpenAI's production API-key guidance](https://developers.openai.com/api/docs/guides/production-best-practices).

The app uses `gpt-transcribe` for the recording and `gpt-6.1-terra` for English rewriting, with Malayalam/Tamil/English hints and no extra reasoning effort. The Responses request sets `store:false`; provider data policies still apply. See [file transcription](https://developers.openai.com/api/docs/guides/speech-to-text), [model documentation](https://developers.openai.com/api/docs/models/gpt-6.1-terra), and [response streaming](https://developers.openai.com/api/docs/guides/streaming-responses). Access to the models depends on the supplied API account.

## Behavior and validation

Recording remains explicit, capped at 60 seconds, and cancelled when the keyboard hides. Password/private fields disable voice. Partial English previews cannot be inserted; only a completed response becomes available to Insert. Input app text is not scraped. Temporary recordings are removed after use, and no transcript history is saved.

The advanced server mode remains available by switching Phone-only mode off. Its older URL/session-token setup is optional and separate from the personal OpenAI key. Upgrading does not copy your Windows API key into the phone.

Build, Android lint, APK v2 signature, ZIP alignment and manifest checks passed. Ten unit tests passed with mocked HTTP responses, covering UTF-8/CRLF streaming, canonical completion, interrupted/incomplete/oversized responses, cancellation, fixed HTTPS routing and key/error redaction. No paid OpenAI calls or physical-phone microphone tests were run here; live speech quality and device lifecycle behavior still need testing on your phone.
