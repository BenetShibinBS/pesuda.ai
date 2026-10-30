# FlowType — Continue with Google (Android 0.3.1)

The APK now has **Continue with Google** above the existing email/password option. It opens the phone browser, signs in through Supabase Auth and returns to FlowType. No Google password, Google client secret or developer OpenAI key is stored in the APK.

**Provider setup status:** On 29 October 2026, the owner completed the configuration and the live Supabase Auth settings check returned HTTP 200 with Google enabled. Real-account sign-in and the mobile return link still require a phone test. The one-time setup steps below are retained for reference. The connected Supabase tools do not expose Auth provider configuration; configure it in the dashboard. Adding an Edge Function secret is not the same as enabling this Auth provider.

## 1. Google Cloud

1. Open [Google Auth Platform](https://console.cloud.google.com/auth/overview). Select or create the Google Cloud project for FlowType.
2. Configure **Branding**, **Audience** and **Data Access** for basic OpenID/email/profile sign-in. If the app is in Testing, add `benetshibin1@gmail.com` as a test user.
3. In **Clients**, create an OAuth client of type **Web application**. This APK uses the browser → Supabase OAuth flow, so it uses a web client; an Android SHA fingerprint/client is not needed for this flow.
4. Add this exact **Authorized redirect URI**:

```text
https://xaachcvncuuruxjgooik.supabase.co/auth/v1/callback
```

5. Copy the generated Client ID and Client Secret directly into the Supabase Google provider fields below. Do not send the secret through chat or add it to source/APK files.

## 2. Supabase

1. Open [VoiceFlow AI → Authentication → Sign In / Providers](https://supabase.com/dashboard/project/xaachcvncuuruxjgooik/auth/providers).
2. Open **Google**, enter the Google Client ID and Client Secret, enable Google and save. Keep the normal nonce/security checks enabled.
3. Open [Authentication → URL Configuration](https://supabase.com/dashboard/project/xaachcvncuuruxjgooik/auth/url-configuration). Under **Redirect URLs**, add:

```text
com.flowtype.app://auth/google?flow_state=*
```

The trailing `*` permits the app-generated random transaction value. Keep the scheme, host, path and `flow_state=` prefix exactly as written. Preserve your other existing redirect URLs and Site URL. This mobile redirect goes into Supabase; the HTTPS callback above goes into Google Cloud.

## Current APK note

Android 0.3.2 adds the first-open permission checklist. Use the latest Permissions APK; all APK aliases in this delivery are the same current build. Optional email/password and personal key settings are now under More settings. Google sign-in remains on the main screen.

## 3. On the phone

1. Install **FlowType-Android-Google.apk** over your existing FlowType app. Same package/signing identity preserves existing encrypted settings. No uninstall is needed.
2. Open FlowType and tap **Continue with Google**. Select `benetshibin1@gmail.com` and approve sign-in in the browser. If Android asks which app should open the return link, choose FlowType.
3. Back in FlowType, accept cloud processing and tap **Save setup**. Continue with microphone/overlay permissions and **Enable shake shortcut** as before.

No separate app password or token copy/paste is required for Google sign-in. Existing email sign-in remains available. Selecting another Google email can authenticate it, but the voice backend still restricts usage to the owner's allowlisted email. Google sign-in does not broaden access to provider credits.

## Troubleshooting

- **Google sign-in is not available yet:** the app checks the public Supabase Auth settings before opening the browser. Enable/save Google in Supabase first.
- **redirect_uri_mismatch:** use the exact HTTPS Supabase callback in Google's web OAuth client.
- Browser lands on an unrelated website or localhost: add the exact mobile pattern above to Supabase Redirect URLs and start sign-in again.
- **Access blocked / test users:** add the account under Google Audience → Test users while the OAuth app is in Testing.
- Sign-in cancelled, expired, or app process terminated during exchange: return to FlowType and tap Continue with Google again.
- Browser reports success but voice is rejected: select the allowlisted owner email, not another Google account.

## Implementation and privacy

The browser authorization request uses Supabase's `/auth/v1/authorize?provider=google` with SHA-256 PKCE, an encrypted local verifier and a random state in the return URL. The callback Activity accepts only `com.flowtype.app://auth/google`, checks matching state/project/account epoch and a 10-minute local transaction lifetime, then consumes the transaction once. It exchanges the short-lived code at `/auth/v1/token?grant_type=pkce` using the local verifier and public publishable key. Tokens in deep-link fragments are rejected. No Google provider access token is used or saved. Supabase access/refresh tokens remain encrypted with Android Keystore and retain automatic refresh.

Signing out, switching modes, starting another sign-in or deleting credentials invalidates the pending flow. Responses arriving after sign-out cannot restore a session. The callback is omitted from Recents, raw provider error details are not reflected, and the authorization code is removed from the Activity Intent after parsing. A custom-scheme redirect can be claimed by another installed app; PKCE prevents an intercepted code from being exchanged without the local verifier. A verified HTTPS App Link is a future production improvement once an owned domain is available.

## Validation

All 44 Android tests passed, including 11 PKCE/callback tests, 4 OAuth client request/session tests and a native setup-screen render. Build and lint passed; the APK signature/alignment is verified before delivery. Actual Google account consent and return-to-app behavior require the one-time provider setup above and a physical-phone test; they have not been exercised here. No Google client secret or paid OpenAI request was used during implementation.

References: [Supabase Google sign-in](https://supabase.com/docs/guides/auth/social-sign-in/auth-google), [PKCE](https://supabase.com/docs/guides/auth/sessions/pkce-flow), [mobile deep links](https://supabase.com/docs/guides/auth/native-mobile-deep-linking).
