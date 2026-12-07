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

## Implementation notes (LH-007)

* Listener `lockhead-events` sees only realms that list it in `eventsListeners`; `realm-config/base/00-realm.yaml` adds it.
* Rows go to `LOCKHEAD_AUTH_EVENT`, one per user or admin event, with the Keycloak event id as primary key.
  `CATEGORY` is `USER` or `ADMIN`; `TYPE` is the Keycloak event type, or `ADMIN_<operation>` with resource type and path in the details; `RESULT` is `SUCCESS` or `FAILURE`; `RISK` starts at `none` for LH-017 to raise.
* Admin event representations are never stored.
  Detail keys naming passwords, OTP, recovery codes, secrets, cookies and tokens or codes are dropped (identifiers such as `token_id` and `code_id` stay), and JWTs and `code=` or `token=` URL parameters in any value are redacted.
* Writes run on the `lockhead-events` executor in their own transaction, after the event's transaction commits; a failure is logged and the row is lost, never the login.
  Success events of a rolled-back request are not stored, like Keycloak's own store; error events always are.
  At most 10,000 writes wait (`max-pending`); further events are dropped with a warning.
* Location: country ISO code and English city name from a MaxMind DB City file (`--spi-events-listener--lockhead-events--geoip-database=<path>`); none for private addresses or without the file.
* Device fingerprint: SHA-256 of the user agent and the value of cookie `LOCKHEAD_DEVICE` (option `device-cookie`); LH-028 should set that cookie.
* Admin API under `/admin/realms/{realm}/lockhead-events/`: `GET events` (newest first, `first`, `max` ≤ 100), `GET events/count`, `GET events/export` (CSV, at most 10,000 rows).
  Filters `user` (id or username), `ip`, `type`, `category`, `client`, `risk`, `result`, `from`, `to` (epoch ms, ISO instant or date; `to` exclusive).
* Roles: `iam.admin` and `iam.auditor` may search and export, as the role matrix in `tokens-api-events.md` lists both for "search, export"; every export is an admin event with its filters and row count.
  Only `iam.admin` sees the `error` reason of failed events (MH-33); auditors see the result only.
* Other modules read events through `org.keycloak.lockhead.events.EventSearch` (same filters plus session and device fingerprint).
* The JPA entity provider id is `lh-events`: Keycloak names a module's changelog table after the first 10 characters of that id, so ids starting `lockhead-` would share one table.

## Related

`screens/policy-idp-events.md`, `data-model.md`, `tokens-api-events.md`.
