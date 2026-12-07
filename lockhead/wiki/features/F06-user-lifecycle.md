# SSO-F06 User lifecycle (admin-side only)

Source: SRS §4.6, trimmed by LH-D03.
There is no HR source: admins create, expire, schedule deactivation of and reactivate accounts.
The SRS design (CRM HR webhooks, nightly reconciliation with CRM) is dropped.

## Requirements kept

| Id | Requirement (adapted) | MoSCoW | MH |
|---|---|---|---|
| FR-SSO-06.01 | Admin-created accounts start as "pending activation"; get groups from the chosen org unit; `expires_at` set for fixed-term contracts; activation email with temporary password or link valid 72 h. | M | MH-08, 20 |
| FR-SSO-06.02 | `employee_id` is the unique link key; a duplicate email or `employee_id` blocks creation with a clear error. | M | MH-20 |
| FR-SSO-06.03 | Admin changes to org unit or title update attributes and groups and emit `user.updated`. | M | MH-22 |
| FR-SSO-06.04 | Admin schedules deactivation (default 18:00 on the last working day, or "terminate now"); impact preview; admin may confirm or execute immediately. | M | MH-24 |
| FR-SSO-06.05 | At the effective time: disable account, revoke all sessions and tokens, unlink external IdPs, emit `user.deactivated`, show per-step results; done within 15 min of the effective time. | M | MH-25 |
| FR-SSO-06.06 | Disabled accounts stay 90 days, then become "archived"; never physically deleted. | M | MH-25 |
| FR-SSO-06.07 | Admin creates contractor accounts with a mandatory sponsor and expiry ≤ 180 days (consultants 90); sponsor reminded 14 days before expiry. | M | MH-21 |
| FR-SSO-06.08 | Admin-managed identity attributes are read-only for users (account portal) and for non-admin roles. | M | MH-22, 18 |
| FR-SSO-06.09 | User list with search, filters (org unit, source, status, MFA) and CSV export. | M | MH-20 |
| FR-SSO-06.10 | Admin lock or unlock with reason; a security lock requires password and MFA reset on unlock. | M | MH-23 |
| FR-SSO-06.11 | Privileged admin accounts are separate, prefixed `adm-`, linked to the same `employee_id`, never used for email or daily work. | M | MH-21 |
| FR-SSO-06.13 | SCIM 2.0 `/Users`, `/Groups` for a future HR system. | C | — |
| Rehire | Reactivate an archived or disabled account, forcing re-activation (SRS §5.3 `reactivate`). | M | MH-22 |

Extra rules from MH-21: contractors auto-disabled at 23:59 on the expiry date; if the sponsor leaves, the account locks after 7 days without a new sponsor; manual accounts may not duplicate an existing employee's email or phone.

## Dropped

FR-SSO-06.12 (nightly reconciliation with CRM), HR webhooks and 5-minute sync targets, `source = crm_hr`.
The "0 orphan accounts" target (§12.3) becomes an admin report of expired or sponsorless accounts.

## Flows

SSO-LU-05 (activation), LU-07 (user admin), LU-09 (deactivation, now admin-initiated).

## Acceptance (adapted)

* TC-SSO-07, 10, 14, 15 (`testing.md`).
* "Terminate now" on a user logged into two apps removes access to both within 15 min.

## Build area

* Model, manual creation, expiry, archive, sponsor rules, rehire: `lockhead/lifecycle` (LH-008); consider built-in workflows (A01).
* Admin actions API (lock, force logout, MFA reset, reset link): `lockhead/lifecycle` (LH-018).
* Scheduled deactivation: `lockhead/offboarding` (LH-019).
* Screens: `js/apps/admin-ui` (LH-024, LH-029, LH-030).
* SCIM: built-in `scim/` evaluation (LH-041).

## Implementation notes (LH-008)

* Admin API `lockhead-lifecycle`: create (`iam.admin`), rehire (`iam.admin`, reason required), user list and stat counts (`iam.admin`, `iam.helpdesk`, `iam.auditor`), CSV export (`iam.admin`, `iam.auditor`, logged as an admin event); refusals are Problem Details naming the field.
* Built-in workflows (A01) were evaluated and not used: they cannot trigger on a date held in a user attribute, and their notify step mails the user, not the sponsor; a cluster-aware scheduled task runs the expiry, reminder, sponsor and archive rules every 5 minutes (SPI option `job-interval`).
* Locking a contractor whose sponsor is gone uses the admin-lock attributes (`data-model.md`), so the account shows as admin-locked and is not archived until an admin resolves it.
* Accounts disabled outside the lifecycle (admin console, permanent brute-force lockout) start their 90 days when the job first sees them.
* An `adm-` account has no email of its own; its activation link goes to the owner's address.
* Until LH-004 ships the `lockhead-activation` and `lockhead-sponsor-reminder` templates, activation falls back to the built-in "update your account" email with the same 72 h link, and sponsor reminders are retried but not sent.
* Users cannot change managed attributes through the account API: the user profile (LH-002) makes them admin-editable only; checked against a running server.
* Not done here: last-login column and `user.updated` events (need LH-007 and LH-039); admin events with Lockhead resource types cannot be filtered by type in the built-in admin-events API (OI-23).

## Related

`screens/user-admin.md`, `data-model.md`, `features/F07-groups-org.md`.
