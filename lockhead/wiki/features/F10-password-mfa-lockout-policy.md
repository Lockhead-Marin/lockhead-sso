# SSO-F10 Password, MFA and lockout policy

Source: SRS §4.10, with MH-31 details.

## Requirements

| Id | Requirement | MoSCoW | MH |
|---|---|---|---|
| FR-SSO-10.01 | Password 12–128 characters; must not contain username, email or full name; not in a breached list (~100,000 common plus common Vietnamese passwords); not equal to the last 5; no periodic expiry; composition rules: OI-02. | M | MH-31 |
| FR-SSO-10.02 | Hash with Argon2id (Keycloak default) or PBKDF2-SHA512 ≥ 210,000 iterations. | M | — |
| FR-SSO-10.03 | Temporary lock: 5 failures in 15 min lock 15 min per account and IP; repeat within 24 h locks until an admin unlocks (OI-03, OI-04). | M | MH-31 |
| FR-SSO-10.04 | Configure required MFA per group and minimum ACR per client. | M | MH-31 |
| FR-SSO-10.05 | Production policy changes need a second approver; keep policy versions and change history. | M | MH-31 |

MH-31 parameters (defaults): temporary password 72 h; reset link 15 min single use, 3 requests/h; failure counter resets on success or after 12 h; lockout also applies to OTP codes and to unknown identifiers; MFA enrolment at first login, cannot be skipped; remembered devices never skip MFA; IdP logins still need Lockhead MFA; session 30 min idle, 10 h max.
Guards: MFA cannot be disabled for any group; the passkey group cannot be lowered below passkey; a stronger password policy applies at the next change unless the approver chooses "force change".

## Flows

SSO-LU-13.

## Acceptance

TC-SSO-03, 19.

## Build area

* Built-in password policies and Argon2id: `lockhead/realm-config` (LH-002).
* Name check and breached-list sources: `lockhead/password-policy` (LH-006).
* Lockout rules: LH-026 (**core change**, OI-04).
* Versioned policy with approval and guards: `lockhead/governance` (LH-009, LH-020); screen LH-033.

## Related

`screens/policy-idp-events.md`, `features/F02-multi-factor-authentication.md`.
