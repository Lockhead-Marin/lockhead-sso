# SSO-F02 Multi-factor authentication

Source: SRS §4.2.
Ensures the person is the account owner even if the password leaks.
Sensitive groups must use passkeys, the only phishing-resistant method: a passkey is bound to the login host and browsers refuse to sign for a fake site.

## Requirements

| Id | Requirement | MoSCoW | MH |
|---|---|---|---|
| FR-SSO-02.01 | Every interactive account has at least one primary MFA method (passkey or TOTP); email OTP is only supplementary, never the only one. | M | MH-09 |
| FR-SSO-02.02 | Members of `/func/passkey-required` (accounting, treasury, payment approvers, executives, sysadmins) may authenticate only with passkey or FIDO2 key; TOTP and email OTP are not shown and are refused server side. | M | MH-04, 06 |
| FR-SSO-02.03 | Passkey registration: WebAuthn with `userVerification=required`, `residentKey=preferred`, RP ID = login host; device name; max 10 passkeys per user. | M | MH-10 |
| FR-SSO-02.04 | TOTP registration shows QR and text key; SHA-1, 6 digits, 30 s; the first code must verify before saving. | M | MH-11 |
| FR-SSO-02.05 | After the first MFA enrolment, generate 10 single-use recovery codes, shown once, downloadable as TXT or printable, stored hashed (format: OI-01). | M | MH-12 |
| FR-SSO-02.06 | TOTP accepts ±1 step; each code usable once within its window. | M | MH-05 |
| FR-SSO-02.07 | 5 consecutive MFA failures lock the MFA step for 15 min and alert the owner. | M | MH-05 |
| FR-SSO-02.08 | "Use another method" lists only methods at or above the user's required strength. | M | MH-06 |
| FR-SSO-02.09 | The session records the actual `acr` and `amr` (`pwd`, `otp`, `hwk`, `swk`) for apps to check. | M | — |
| FR-SSO-02.10 | Admin MFA reset requires a reason and a ticket id; it is logged and the user is emailed (approval needed for privileged users, MH-22). | M | MH-22 |
| FR-SSO-02.11 | A stricter MFA policy allows up to 7 days grace, except for the passkey group (no grace). | S | MH-31 |

## Flows

SSO-LU-01, LU-02, LU-05 (activation); see `screens/login-mfa.md`, `screens/activation.md`.

## Acceptance (§4.2)

* An accounting account can never finish login with TOTP or email OTP on any path, including "another method" and external IdP.
* A fake login page on another domain cannot obtain a passkey signature (test domain).
* 100% of production accounts have MFA registered.
* TC-SSO-01, 02, 05, 24.

## Build area

* Group and ACR conditional flow, method filtering, `amr`: `lockhead/authenticators` and `lockhead/realm-config/flows` (LH-005).
* `lockhead-select-mfa`, grace period, recovery codes, activation order: `lockhead/authenticators` (LH-015, OI-01, OI-20).
* MFA lockout: LH-026.
* Admin MFA reset: `lockhead/lifecycle` (LH-018), approval via `lockhead/governance` (LH-009).
* Pages: `lockhead/themes` (LH-027).

## Related

`realm-design.md`, `features/F10-password-mfa-lockout-policy.md`, `features/F11-account-portal.md`.
