# SSO-F09 Service accounts

Source: SRS §4.9.

## Requirements

| Id | Requirement | MoSCoW | MH |
|---|---|---|---|
| FR-SSO-09.01 | Create a service account (client with only Client Credentials) with active human business and technical owners, purpose, and allowed IP ranges. | M | MH-30 |
| FR-SSO-09.02 | Support `client_secret_basic` and `private_key_jwt`; recommend `private_key_jwt` for finance integrations. | M | MH-30 |
| FR-SSO-09.03 | Secrets expire after 180 days (choice 90 or 180 on rotation); owners reminded 14 days ahead; rotation with 1–72 h overlap or immediate revoke. | M | MH-30 |
| FR-SSO-09.04 | Service accounts cannot log into UIs, get no refresh token, access token 5 min. | M | MH-30 |
| FR-SSO-09.05 | When an owner leaves, the service account goes to an owner-transfer queue (default new owner: the leaver's manager) and is not disabled. | M | MH-24 |
| FR-SSO-09.06 | Initial service accounts: adapted — none are required by the product; the SRS list (`svc-iam-sync`, `svc-crm-legacy`, `svc-crm-hr`) is dropped (LH-D03, LH-D04). | — | MH-30 |

Extra rules from MH-30: tokens issued only to requests from declared IP ranges; expired secrets auto-disabled; rotation needs a reason (≥ 10 characters) and optional change ticket; immediate revoke because of suspected leak opens an incident (an alert).

## Flows

SSO-LU-12.

## Acceptance

TC-SSO-18.

## Build area

* `lockhead/clients` (LH-021): IP allow-list (client authenticator or client policy), expiry and reminders, overlap rotation (prefer the built-in client secret rotation policy, A01), owner queue.
* Owner-leaves hook from `lockhead/offboarding` (LH-019).
* Screen: `js/apps/admin-ui/src/lockhead/service-accounts` (LH-032).

## Related

`screens/apps-service-accounts.md`, `features/F08-client-registration.md`.
