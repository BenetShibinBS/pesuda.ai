# Simple Windows interface

The app now starts as a small floating edge button and tray icon. Click it to open the result panel below; closing/minimizing the panel returns to the button. See [floating Windows mode and the EXE installer](FLOATING-WINDOWS.md).

The Windows client now opens in a 520 × 650 client area with a pastel glass style: an original pink-and-cyan sphere, pill buttons and a softly outlined English result card. The English editor, Copy text and Paste to app remain the main controls. It reads the Windows app light/dark preference when launched and uses a matching palette. Restart FlowType after changing that Windows preference. There is no extra theme selector on the main screen. See [design asset provenance](DESIGN-ASSETS.md).

Total, speech and English times show the backend's measured processing durations after a successful response; they exclude recording duration and client/network overhead. They are not accuracy scores. There is no automated accuracy measurement or invented confidence percentage.

The main screen does not display a server URL, token, model selector, saved credentials or source transcript. The existing connection is loaded from the same current-user DPAPI-encrypted settings. The Windows client continues to request the same clean-English style with the same backend, models, speech-language hints, streaming preview and automatic session renewal. Android is unchanged.

## Install on the existing computer

Finish your current recording, then run the separate `FlowType-UI-Update.cjs` with Node. This updater targets the existing `D:\FlowType-Windows-Android-MVP\FlowType\windows` folder, closes only the matching app, backs up and replaces the executable and source, then reopens it. The updater does not read or modify backend settings, API keys or encrypted sessions. The new app checks its connection and starts a stopped local backend automatically. If closing the app fails, close its window using X and run the same command again.

## Automatic local backend startup

On opening the app, and before submitting each recording, FlowType checks the saved server's health. It reuses a responding FlowType backend. For a saved loopback HTTP connection, it can launch the sibling `backend` project using installed Node.js, with a hidden window. The backend reads its own existing `.env`; provider keys and the server signing secret are never read by the GUI or passed as command arguments. Relevant inherited environment overrides are removed when starting the backend.

The check sends no audio and makes no provider calls. A remote HTTPS server is never started locally. A service that responds with an unrecognized health result is left alone. The loopback `localhost` address can fall back to IPv4/IPv6 at the same port; a working equivalent is saved with the existing encrypted credentials. Startup and retry budgets are bounded.

The background backend can remain running after the GUI closes so other clients can keep using it. No Windows service, scheduled task, startup-at-login entry or microphone listener is installed. If an older backend terminal is closed, the next submission can restart the backend in the background. Initial setup still requires Node.js 22+, the sibling backend files and a valid local `.env`. Expired seven-day renewal credentials still require reconnecting through the setup command.

## Use

- Start recording, then Stop recording. Review and optionally edit the English result, then Copy text.
- For direct insertion, first focus a text field in the other app and press Ctrl+Alt+Space. Stop with the same shortcut or the button; review, then Paste to app. The same protected-field, focus and expiry checks still apply. Ordinary recordings can always use Copy text.
- The first recording asks permission to send audio to the connected backend and OpenAI in live mode. Acceptance is saved encrypted and can be removed in connection setup. No background listening or transcript history was added.
- For initial manual setup or recovery only, Ctrl+Shift+Comma opens the connection dialog. Save or forget the connection there. Everyday use does not require opening it. A provisioned seven-day renewal session continues to renew automatically; this UI update does not extend its expiry.

## Validation

The updated source compiles with the included Build.cmd. Windows core checks cover cold-start recovery, server reuse, localhost fallback, failed startup bounds, remote-server outages, unrecognized services and cancellation. A real localhost integration check exercised the C# launcher against the actual Node backend: cold start, reuse, survival after the helper exited and an authenticated streamed demo dictation all passed. All 27 backend tests also passed over real HTTP, with provider behavior mocked.

The actual WinForms controls were rendered at default and minimum window sizes, in both theme palettes, and inspected for layout. No microphone, paid provider request or external text insertion was used during validation. The preview image contains a sample phrase and illustrative timing values, not a new speed benchmark. User recordings are needed to confirm the full interaction on the installed copy.
