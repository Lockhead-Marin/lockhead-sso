# SSO-F12 Login events and alerts

Source: SRS §4.12.
Event storage and alert rules run inside the server (LH-D04).

## Requirements

| Id | Requirement | MoSCoW | MH |
|---|---|---|---|
| FR-SSO-12.01 | `lockhead-events` records all user events (`LOGIN`, `LOGIN_ERROR`, `LOGOUT`, `CODE_TO_TOKEN`, `REFRESH_TOKEN_ERROR`, `UPDATE_PASSWORD`, `UPDATE_CREDENTIAL`, `REMOVE_CREDENTIAL`, `RESET_PASSWORD`, `IDENTITY_PROVIDER_LINK_ACCOUNT`, …) and admin events within 5 s, with time, user, client, IP, user agent, result, error. | M | MH-33 |
| FR-SSO-12.02 | Never record passwords, OTP codes, tokens or authorization codes. | M | — |
| FR-SSO-12.03 | Rules every minute: (a) login from a country outside the usual list; (b) impossible travel (> 500 km in < 1 h); (c) ≥ 10 accounts failing from one IP in 10 min; (d) `adm-` login outside 07:00–21:00; (e) repeated MFA failure after a correct password; (f) refresh token reuse. | S | MH-33 |
| FR-SSO-12.04 | On alert: email "Was it you?" to the owner for a, b, e; notify the security mailbox (was Mattermost, OI-16). | S | MH-07, 33 |
| FR-SSO-12.05 | Admins filter events by user, IP, type, app, risk, time; view alert detail; act: mark safe, lock and force logout, force password reset. | M | MH-33, 23 |
| FR-SSO-12.06 | "Not me" revokes all sessions and requires a password reset at next login (OI-07). | M | MH-07 |
| FR-SSO-12.07 | Keep events 13 months searchable; monthly export to an encrypted, compressed archive off the server, kept 5 years. | M | — |

Extra rules from MH-33: only admins see detailed failure reasons; mark-safe needs a note and records IP and device to reduce duplicates; high alerts unresolved for 30 min escalate (by email, OI-16); CSV export is logged; "create incident (SYS-08)" is dropped (no SYS-08).

## Flows

SSO-LU-08.

## Acceptance

TC-SSO-11, 12.

## Build area

* Event listener, storage, geo enrichment, query and export API: `lockhead/events` (LH-007); retention and archive (LH-023).
* Alert rules and handling API: `lockhead/login-alerts` (LH-017).
* New-device and "Not me": `lockhead/device-trust` (LH-028).
* Screen: `js/apps/admin-ui/src/lockhead/events` (LH-034).

## Related

`screens/policy-idp-events.md`, `data-model.md`, `tokens-api-events.md`.
