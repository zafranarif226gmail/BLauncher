# Google callback diagnostics — historical previews

**Historical record:** Google login and its callback/diagnostic code were removed from the app at the user's request in 2.10.6. The investigation below describes older releases, not the current startup flow.

- Source: `c58d7640c7d392a641ac314505e37f91ef191719`; version code `200059`.
- [Successful build/test/release run](https://github.com/zafranarif226gmail/BLauncher/actions/runs/47317402903).
- [Public diagnostic preview APK](https://github.com/zafranarif226gmail/BLauncher/releases/download/fix-preview-c58d7640/BLauncher-fix-preview-universal-debug.apk), 458,885,038 bytes.
- A successful live Google sign-in is still unverified; this release does not claim otherwise.

## Report

The phone returned from Google to the startup sign-in screen and displayed the old toast, “Sign-in failed or expired.” The old activity converted **all exceptions** into that one message; it did not demonstrate that the user waited too long or entered a wrong Google password.

Read-only, token-free checks on the dedicated backup project found recent Google PKCE flow records without a completed callback-code issuance, and no completed Google identity at inspection time. These checks did not retrieve provider tokens, secrets, authorization codes, verifier values, email addresses or user IDs. They suggest that the Google-to-backup-server callback still needs diagnosis, but **do not establish its exact cause**. PostgreSQL Auth audit logging is disabled in this project, so an empty audit table is not evidence that no login was attempted.

## Changes

- Recognize Supabase OAuth errors from both query strings and URL fragments, rather than interpreting every callback without `code` as a cancellation/expiry.
- Distinguish provider configuration/exchange failures, server callback failures, denial, genuinely expired/used requests, PKCE mismatch, missing local request, lost internet, network failure and secure-session-storage failure.
- Display a persistent callback error screen with an allowlisted diagnostic name and a Return to BLauncher button. Startup and Backup settings retain the same diagnostic in memory; a new login clears it.
- Never display/log raw callback URLs, authorization codes, token response bodies, verifier values or provider error descriptions. Server text is used only for predefined error classification. Unknown errors remain generic rather than echoing server text.
- Keep the token exchange in a ViewModel so activity recreation/rotation does not restart the exchange or misreport lifecycle cancellation as an expired login. Coroutine cancellation is propagated, not turned into a login failure.
- Serialize callback completion, preserve PKCE, and save tokens only in the existing device-bound encrypted vault. Handle a JSON-null email safely. If the callback is the only activity in the task, return through Splash rather than leaving the user in the browser.

No Google client secret, Supabase provider setting or account was changed to hide the error. No nonce checks, PKCE checks or authentication checks were disabled. These changes improve diagnosis and lifecycle handling; they do **not** prove that a Google provider configuration issue has been repaired.

## Validation

`BackupOAuthTest` covers query-code parsing, query/fragment provider errors, denial vs expiry, errors taking precedence over a code, duplicate/malformed/oversized inputs, safe handling of unknown server errors, token-exchange error classification and the exact local request-age boundary. The existing backup, offline, security and startup tests remain in CI.

Still required on a phone: complete an actual Google login; test a provider error callback, browser cancellation, expired/old browser tab, process death, screen rotation during token exchange, offline return and encrypted-session restoration. Report only the visible diagnostic name if it still fails; never request the user's callback URL or client secret.


## Mirrored callback fix (2.10.5)

A subsequent phone screenshot reported `INVALID_CALLBACK`. Inspection of Supabase
Auth's `internal/api/external.go` → `redirectErrors` showed that it intentionally
copies `error`, `error_code` and `error_description` into both the query and fragment
(and adds an empty `sb` fragment marker). Our 2.10.3/2.10.4 parser incorrectly merged
the sections and rejected this supported wire format as duplicate fields.

The parser now processes the two sections separately. It accepts identical decoded
error metadata mirrored between query and fragment, but still rejects duplicate
fields inside either section, conflicting mirrored fields, and duplicate authorization
codes (even identical ones). Provider errors still fail sign-in; they are never treated
as successful authentication. A normal PKCE code with the empty `sb` marker is accepted.
No raw callback URL or provider error text is exposed. This repairs the proven parser
bug, not any underlying Google/provider configuration error that the bug was masking.

Seven additional regression tests cover the exact mirrored Supabase error format,
encoded-space equivalence, mirrored denial/expiry, conflicting metadata, repeated
codes, successful code plus marker, and prevention of code acceptance/secret leakage
when an error is present. Full phone Google sign-in is still unverified.
