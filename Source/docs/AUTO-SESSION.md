# Windows automatic session renewal

The one-step updater accepts `--auto-session`. It installs the latest Windows client and backend, creates a fresh one-hour access token and a separately scoped seven-day renewal credential, and writes both directly into the current Windows user's DPAPI-encrypted settings. Credentials are passed to the local provisioning helper through stdin, never command arguments, console output or plaintext files. The provider API key and server signing secret remain in the private backend configuration.

The app is closed/reopened during this one-time installation. Existing server URL and settings are retained; provisioning refuses a saved connection to a different remote server. No manual token copy/paste is needed. Cloud-processing consent still requires the user's deliberate choice.

When a recording is submitted and the access token is expired or will expire within a minute, the Windows client calls `POST /v1/session/refresh` first. It saves the new access token encrypted and continues processing the recording. It does not renew on a timer or send audio to the renewal route. A seven-day connection period requires rerunning the setup command afterward; this private-alpha feature does not promise indefinite unattended authentication.

## Security boundaries

- Access tokens have `dictate` scope; renewal credentials have `refresh` scope. They are not interchangeable.
- Both validate signature, issuer, audience, subject and time bounds. The server returns a new one-hour access token only when a valid renewal credential is supplied.
- Renewal has a separate per-subject rate limit and a 1 KiB request-body limit. The route never calls the speech provider.
- The renewal credential has a fixed seven-day expiry. It is stateless and does not rotate or extend on use. There is no individual-token revocation database. Rotating the server signing secret revokes all access and renewal credentials; Forget connection removes local credentials only.
- DPAPI protects saved credentials for the current Windows account, not against other programs running as that user or a compromised OS.
- Use HTTPS outside loopback development. The local installer is an administrator-side bootstrap that requires read access to the private backend environment; the Windows client itself receives no server secret or provider key.
- Public distribution still requires proper login, refresh rotation/reuse detection and individual revocation. Android/browser automatic login is not provisioned by this Windows setup command.

## API

`POST /v1/session/refresh`, `Authorization: Bearer <renewal credential>`, JSON `{}`.

Response: `accessToken` plus `expiresIn: 3600`, with `Cache-Control: no-store`. Missing, expired, wrong-scope or wrong-secret credentials return 401. The app shows reconnect guidance when the seven-day period ends.

## Validation

The backend suite now passes 27 tests, including scoped credential isolation, absolute renewal expiry, key rotation, renewal issuance, no provider calls on renewal, body limits and renewal rate limits. Windows compilation and core checks cover access-token expiry decisions and credential serialization. A full GUI renewal across a real expiry boundary has not been exercised here.
