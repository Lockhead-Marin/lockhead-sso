# SSO-F01 Single sign-on

Source: SRS §4.1.
Users authenticate once at Lockhead and reuse the session in every connected app.
Focus: safe (no account disclosure, anti-guessing), clear (which app, what to do on error), seamless (second app does not ask again).

## Requirements

| Id | Requirement | MoSCoW | MH |
|---|---|---|---|
| FR-SSO-01.01 | Accept `/auth` only with `response_type=code`, `code_challenge_method=S256` and a `redirect_uri` that exactly matches (full string) a registered one; otherwise show an error page and do not redirect. | M | — |
| FR-SSO-01.02 | Login page shows the requesting app's display name. | M | MH-01 |
| FR-SSO-01.03 | Identifier field accepts username or email, trims spaces, case-insensitive, max 100 characters. | M | MH-01 |
| FR-SSO-01.04 | Wrong password shows "Username or password is incorrect" without revealing existence; remaining tries shown only when ≤ 2; median response time difference between unknown user and wrong password ≤ 50 ms. | M | MH-02 |
| FR-SSO-01.05 | Above the SSO-F10 threshold show the temporary-lock page with unlock time and email the owner. | M | MH-03 |
| FR-SSO-01.06 | A valid SSO session meeting the app's ACR goes straight back to the app. | M | — |
| FR-SSO-01.07 | Authorization codes are single use, expire in 60 s; reuse is refused and raises a suspicious `CODE_TO_TOKEN_ERROR`. | M | — |
| FR-SSO-01.08 | First login from a new device or location shows a warning page ("Yes, it's me" / "Not me") and always emails the owner. | S | MH-07 |
| FR-SSO-01.09 | Support `max_age` and `prompt=login` for re-authentication. | M | — |
| FR-SSO-01.10 | Language switcher (Tiếng Việt, English, ភាសាខ្មែរ) keeps the request parameters. | S | MH-01 |
| FR-SSO-01.11 | "Session expired" and "Logged out everywhere" pages have a log-in-again button back to the last app. | M | MH-17 |

## Flows

SSO-LU-01 (passkey login), SSO-LU-02 (TOTP and alternatives), SSO-LU-03 (wrong password and lock); see `screens/login-mfa.md`.

## Acceptance (§4.1)

* Logged into the sample app, opening the second app in the same browser needs no login.
* 200 automated requests with tampered `redirect_uri` (extra path, scheme change, wildcard) are all refused.
* Timing test confirms FR-SSO-01.04.
* TC-SSO-01, 02, 03, 04 pass (`testing.md`).

## Build area

* Realm and client policies (PKCE, exact redirect URIs): `lockhead/realm-config` (LH-002).
* Pages: `lockhead/themes` (LH-004, LH-016).
* Error, remaining-tries and timing behaviour: `lockhead/authenticators` plus a marked **core change** (LH-026, OI-04).
* New-device page: `lockhead/device-trust` (LH-028, OI-06).

## Related

`realm-design.md`, `features/F10-password-mfa-lockout-policy.md`, `features/F12-login-events-alerts.md`.
