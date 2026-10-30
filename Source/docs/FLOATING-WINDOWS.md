# Floating Windows app

Open `FlowType-Floating-Setup.exe` and click **Install floating mode** to update your existing configured installation. The installer defaults to `D:\FlowType-Windows-Android-MVP\FlowType`. It can ask you to select the existing FlowType folder if it was moved. It preserves the backend configuration and saved session; it does not request an API key or token.

After installation, open `windows/FlowType.exe` whenever needed. The app starts as a small **58 × 58 pixel button** at the screen edge (scaled by Windows display DPI), with a tray icon as a fallback. The main window stays hidden.

- **Click** the button to open the result window. While recording, clicking the button stops and processes the recording.
- **Drag** the button up/down or to another monitor. It snaps to the nearer left or right edge and remembers its position in a separate preferences file.
- **Ctrl+Alt+Space** starts/stops dictation from a text field. Once cloud consent has been accepted, the main window can stay hidden while recording and processing. Open the button afterward to review, copy or paste the result.
- **X / minimize** on the main window returns to the floating button. Closing the main window during a recording cancels that recording and releases the microphone. Processing already submitted can continue while collapsed.
- **Right-click → Exit FlowType** quits the app, unregisters the shortcut and cancels any active capture/request. The tray menu has the same Exit command. Double-click the tray icon to reopen the panel.
- Opening the EXE again brings the existing panel forward instead of starting another floating button for the same Windows user.

The button does not activate or take keyboard focus when first shown or dragged. It uses a small topmost window and does not reserve screen space or create a taskbar entry. The main panel remains an ordinary window when opened. The connection check and hidden local backend startup from the existing version remain available.

The ring indicates recording (red), processing/connecting (purple), connection retry (amber), or ready (green). It is not a speech accuracy score. No background microphone capture or automatic insertion has been added. The backend can remain running after the UI exits, as documented in [Windows UI](WINDOWS-UI.md).

The separate `floating.json` in the current user's local FlowType app-data folder contains only the button's coordinates. It does not replace or modify the encrypted session file. Disconnected-monitor positions are brought back into an available screen's working area.

## Build and validation

Rebuild the app with `windows/Build.cmd`. From the Windows source folder, run `node Build-Floating-Setup.mjs` to build a standalone installer from the current executable/source and run its payload/install/backup preservation checks. The installer embeds no credentials and verifies its embedded payload hashes before replacement. It backs up the previous app/source and attempts rollback if writing fails.

Core checks include edge snapping, off-screen recovery and monitors with negative coordinates. Form checks cover close-to-hide, reopen and explicit exit without microphone/network access. Full hardware interaction, multi-monitor DPI transitions and real speech still require testing on the installed user desktop.
