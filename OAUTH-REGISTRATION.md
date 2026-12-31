# OAuth app registration — one-time, by the app owner (not per user)

Public client_ids only go into `HermesOAuthClients` in
`app-scaffold/app/src/main/java/com/hermes/android/oauth/OAuthEngine.kt`.
Never put any client_secret in the APK or repo. App name everywhere:
`Hermes Android`. Homepage: https://github.com/rodfin009/hermes-android

## GitHub (device flow, no secret)
Settings → Developer settings → OAuth Apps → New OAuth App.
Name `Hermes Android`, homepage above, callback `http://127.0.0.1`
(unused by device flow), tick **Enable Device Flow**, register.
Copy Client ID → GITHUB_CLIENT_ID. Scopes requested: repo, read:org.

## GitLab (PKCE public client, no secret)
Preferences → Applications → Add new application.
Name `Hermes Android`, redirect URI `hermes://oauth/gitlab`,
tick **Confidential = OFF** (public client), scopes `api`, `read_repository`.
Copy Application ID → GITLAB_CLIENT_ID.

## Slack (PKCE public client, user scopes only, no secret)
api.slack.com/apps → Create New App (from scratch), name `Hermes Android`,
pick any workspace you own. OAuth & Permissions: add redirect URL
`hermes://oauth/slack`, add **User Token Scopes** `channels:read`,
`chat:write` (no bot scopes — custom-scheme PKCE cannot request them),
enable **PKCE** (one-way switch marking the app a public client).
Copy Client ID → SLACK_CLIENT_ID.

## Linear (PKCE, secret optional with PKCE)
linear.app → Settings → API → Your Applications → New application.
Name `Hermes Android`, redirect URI `hermes://oauth/linear`.
Copy Client ID → LINEAR_CLIENT_ID. Do not copy the secret anywhere.

## Google (Gmail/Calendar/Drive/Docs/Sheets/Contacts/Tasks)
Needs a Google Cloud project + OAuth consent screen (External; while in
Testing only listed test users can connect; publishing needs Google
verification for sensitive/restricted scopes like gmail).
Registered 2026-12-28: project `hermes-android-links`, consent screen in
Testing (owner is a test user; public release still needs Google
verification for sensitive/restricted scopes, and Testing refresh tokens
typically expire in 7 days), Android-type client (package
`com.hermes.android`, SHA-1
`09:8B:0B:8A:73:73:52:6D:ED:BA:ED:38:A0:B8:C5:4B:1C:0D:81:4E`), APIs
enabled: Gmail/Calendar/Drive/Docs/Sheets/Contacts/Tasks. Client ID is
`GOOGLE_ANDROID_CLIENT_ID` in HermesOAuthClients (public value).
Implemented 2026-12-29 (internal 1.0.113, emulator only, NOT published):
Connect for each Google service runs Play services AuthorizationClient
(`GoogleAuthorization` in oauth/OAuthEngine.kt) with that service's
scopes plus userinfo.email; consent/account UI is Google's own, result
(approve/deny/cancel) handled in UiState/LinksScreen, access token saved
to `~/.hermes/.env` like other links, account verified via userinfo,
Connect becomes View. AuthorizationClient returns a short-lived access
token only (no refresh token): on 401 the app silently re-authorizes
once while consent stands, else asks the user to tap Connect again.
Disconnect clears the cached token and deletes it locally; the grant
itself remains removable only in the Google account. Emulator APKs in
the screenshots workflow are signed with the Hermes key so the SHA-1
matches the registered Android client. Real-account consent and
real-device behavior remain unverified until tested on Riyad's phone.

## Outlook / Microsoft (public client PKCE, no secret)
entra.microsoft.com → App registrations → New registration.
Name `Hermes Android`, supported account types: personal + organizational
(common). Authentication → Add platform → Mobile and desktop
applications, redirect URI `http://localhost`. Advanced settings:
Allow public client flows = Yes. API permissions (delegated):
Mail.Read, Mail.Send, Calendars.ReadWrite, User.Read, offline_access.
Copy Application (client) ID → OUTLOOK_CLIENT_ID.

## Notion / Meta AI
Notion OAuth requires client_secret at token exchange (no PKCE) →
impossible secretless without a backend. Meta AI has no public OAuth.
Both stay unavailable in the app, stated honestly.

## After registration
1. Fill client_ids in HermesOAuthClients (public values only).
2. Push to screenshots-round2, emulator screenshots of Links + connect
   dialog per service, archive versions/.
3. Merge to main, signed release (same certificate), verify update.json.
4. Real account connect test per service on device before claiming done.
