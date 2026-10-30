# Malayalam, Tamil and English recognition hints

The speech model supports optional expected-language hints independently of the English rewrite model. Configure `STT_LANGUAGES=ml,ta,en` to give Malayalam, Tamil and English as possibilities when testing these languages and code-switching. Leave it empty for automatic language detection across other inputs.

The adapter submits these values as multipart `languages[]` fields for `gpt-transcribe`, following the [official file transcription guide](https://developers.openai.com/api/docs/guides/speech-to-text). It does not send the legacy singular `language` field. Syntax is validated locally; support for the specified codes is ultimately checked by the provider.

The one-step updater accepts `--languages=ml,ta,en`. It preserves the selected rewrite model and API key. This is a recognition experiment, not a guarantee of Malayalam accuracy. Test a fresh full sentence and compare the source transcript with the intended words to identify whether remaining errors arise before or after English conversion.

Speech context now includes Malayalam alongside Tamil and English. No example greeting is forced into the transcript, and no specific personal name is injected as a keyword.
