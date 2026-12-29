# Internal 1.0.113 — Google linking via AuthorizationClient (NOT published)

Base: internal 1.0.112 (17 live-chat fixes), branch screenshots-round2
remote head 8a42f7f at start; local files verified byte-identical to
remote before editing. Published remains v1.0.89. No merge to main,
update.json untouched, provider logos untouched, 41 providers + Custom
preserved (require(all.size == 42)), Links page design unchanged.

## Implemented (local working copy)
- `GoogleAuthorization` in oauth/OAuthEngine.kt: Play services
  AuthorizationClient (`play-services-auth:21.3.0`), per-service scopes
  (Gmail/Calendar/Drive/Docs/Sheets/Contacts/Tasks as registered) plus
  userinfo.email, using the registered Android client
  GOOGLE_ANDROID_CLIENT_ID. No client secret, no browser loopback.
- Connect opens Google's own account/consent UI via
  ActivityResultLauncher(StartIntentSenderForResult) in LinksScreen;
  approve/deny/cancel handled in UiState.handleGoogleAuthIntent with
  Arabic messages incl. real Google status codes (cancel, network,
  developer error = signature/registration mismatch, Play services).
- Success: access token saved to ~/.hermes/.env under the service env
  key (same as other links), account verified via userinfo, Connect
  becomes View. Access-token only (no refresh token): silent
  re-authorize once on HTTP 401 while consent stands, else honest
  "انتهت صلاحية رمز Google — اضغط التوصيل للتجديد" error state.
- Disconnect: clearToken + local token/refresh-key removal + account
  forgotten. The Google grant itself is removable only in the account.
- capture-screenshots.sh: new 19g-google-authorization (+19g0 row)
  tapping Gmail Connect unseeded; asserts no registration error and
  Google UI (gms package/account UI) or real Google error dialog.
- screenshots.yml: internal 1.0.113/213, matrix parts [2,3] (links +
  live chat regression), APK signed with the Hermes keystore secrets so
  SHA-1 matches the registered Android OAuth client.

## BLOCKED — push/build/emulator not run
This run executed in a read-only background-preparation session:
GitHub API GETs succeeded (branch head, file SHAs, runs), but the first
POST (create blob) was denied by the runtime
(`backgroundEgressRestrictions: read_only_preparation`). Per rules the
step was left undone with no alternate route. No local Java/Android SDK
exists on this machine, so no local compile either. Therefore:
- NOT pushed to screenshots-round2, no Actions run, no screenshots yet.
- Compile correctness is static-reviewed only (brace/YAML/provider-count
  checks; API surface checked against Google docs).

## Exact next step (one writer, emulator only, do not publish)
Push the 10 files in changed-files.txt to screenshots-round2 via the
Git Data API helper (custom.github-api), watch the screenshots workflow
(parts 2+3), download artifacts, visually inspect 19-links,
19g0-gmail-connect-row, 19g-google-authorization and part-3 live-chat
shots, archive them here under screenshots/, update STATE.md.
Real-account consent + real-device behavior stay unverified until
tested on Riyad's phone (consent screen still in Testing).
