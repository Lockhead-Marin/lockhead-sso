# SSO-F04 Self-service password reset

Source: SRS §4.4.

## Requirements

| Id | Requirement | MoSCoW | MH |
|---|---|---|---|
| FR-SSO-04.01 | Forgot-password page always shows one neutral message whether or not the account exists. | M | MH-13, 14 |
| FR-SSO-04.02 | Reset link has a random token ≥ 128 bits, single use, valid 15 min, sent to the account's verified email; a new request invalidates older links. | M | MH-14 |
| FR-SSO-04.03 | If the user has MFA, the link requires the MFA step before setting a new password. | M | MH-15 |
| FR-SSO-04.04 | New password is checked against SSO-F10 policy with live rule feedback. | M | MH-15 |
| FR-SSO-04.05 | On success revoke all sessions and email a confirmation; expired or used links show a page with "request a new link". | M | MH-16 |
| FR-SSO-04.06 | Limit 3 requests per hour per account and 20 per hour per IP (OI-05). | M | — |

Dropped: FR-SSO-04.07 (reset via Mattermost for accounts without email, LH-D03).
Accounts without a verified email contact IT; admins can send an activation or reset email to a new address (MH-22).

## Extra rules from screens (MH-13 to 16)

* Admin-locked and disabled accounts get no email; temporarily locked accounts may reset, and success clears the temporary lock.
* Reset does not remove or change MFA.
* Over the rate limit, the same page shows but no email is sent.

## Flows

SSO-LU-04; see `screens/recovery-session-end.md`.

## Acceptance (§4.4)

* Existence cannot be inferred from content, timing or HTTP status.
* A second link invalidates the first.
* After reset, sessions in apps end within 5 minutes.
* TC-SSO-06.

## Build area

* Reset-credentials flow configuration and hardening (latest-link-only, rate limits, lock handling): `lockhead/reset-credentials` (LH-022).
* Pages: `lockhead/themes` (LH-037).

## Related

`features/F10-password-mfa-lockout-policy.md`, `notifications.md`.
