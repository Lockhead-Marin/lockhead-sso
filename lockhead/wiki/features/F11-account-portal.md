# SSO-F11 Personal account portal

Source: SRS §4.11.
Built by extending `js/apps/account-ui` (LH-D04).

## Requirements

| Id | Requirement | MoSCoW | MH |
|---|---|---|---|
| FR-SSO-11.01 | User sees account info; admin-managed fields are read-only with a lock icon and guidance to ask HR or IT to change them. | M | MH-18 |
| FR-SSO-11.02 | Change password; add, rename, remove passkeys; re-enrol TOTP; regenerate recovery codes; toggle email OTP (only for non-passkey groups). | M | MH-18 |
| FR-SSO-11.03 | Cannot remove the last qualifying method (server side, OI-19). | M | MH-18 |
| FR-SSO-11.04 | Changing authentication methods requires authentication within the last 5 minutes, otherwise re-authenticate. | M | MH-18 |
| FR-SSO-11.05 | See devices and sessions, revoke sessions (FR-SSO-05.05); see 30 days of security activity. | M | MH-19 |
| FR-SSO-11.06 | Choose language and time zone. | S | MH-18 |

Extra rules from MH-18: every method change emails the user and records `UPDATE_CREDENTIAL` or `REMOVE_CREDENTIAL`; TOTP and email OTP show "Not applicable" for the passkey group; unlink Google (IdP) keeps password and passkey login.

## Flows

SSO-LU-06.

## Acceptance

TC-SSO-08.

## Build area

* Personal info, signing-in methods, security activity: `js/apps/account-ui` (LH-035), with a server-side last-method guard (**core change** or hook, OI-19).
* Devices and sessions: `js/apps/account-ui` (LH-038), backed by `lockhead/device-trust` (LH-028).

## Related

`screens/account-portal.md`, `features/F05-sessions-global-logout.md`.
