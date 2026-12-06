# Common UI rules and flows

Source: SRS §6.1, §6.2.

## Layout

* End-user pages (login, MFA, activation, recovery): two columns on desktop (left intro, right form 420–460 px), one column on phones from 360 px; built as the `lockhead` login theme.
* Account pages: `js/apps/account-ui`.
* Admin pages: `js/apps/admin-ui`, menu groups Identity, Applications, Security; breadcrumb, title, stat cards, filters, table.

## Rules for every screen

1. Authentication errors never reveal whether an account exists.
2. Destructive or other-user actions (lock, force logout, revoke secret, disable) use a confirmation dialog with a mandatory reason.
3. Secrets are shown once with a copy button and never again.
4. Admin-managed identity fields show a lock icon and are read-only for non-admins.
5. WCAG 2.1 AA contrast, keyboard navigation, labelled inputs.
6. All UI text in message bundles (`vi`, `en`, `km`), never hard-coded.
7. Dates `dd/mm/yyyy HH:mm` in the user's time zone; thousands separator `.` (locale `vi`).

## Flows

| Id | Flow | Screens |
|---|---|---|
| SSO-LU-01 | Passkey login (sensitive user) | MH-01 → 04 → 07 |
| SSO-LU-02 | TOTP login and alternative method | MH-01 → 05 → 06 |
| SSO-LU-03 | Wrong password and temporary lock | MH-01 → 02 → 03 |
| SSO-LU-04 | Forgot and reset password | MH-13 → 14 → 15 → 16 |
| SSO-LU-05 | First activation (admin-created account) | MH-08 → 09 → 10 → 11 → 12 |
| SSO-LU-06 | Self-service account, devices, global logout | MH-18 → 19 → 17 |
| SSO-LU-07 | User admin and manual creation | MH-20 → 21 → 22 |
| SSO-LU-08 | Handle a login alert | MH-33 → 23 |
| SSO-LU-09 | Scheduled deactivation (admin-initiated, was HR) | MH-24 → 25 |
| SSO-LU-10 | Groups and org tree (admin-managed) | MH-26 |
| SSO-LU-11 | Register a connected app | MH-34 → 27 → 28 → 29 |
| SSO-LU-12 | Service accounts and secret rotation | MH-30 |
| SSO-LU-13 | Security policy and external IdP | MH-31 → 32 |

Dropped: SSO-LU-14 and screens MH-35, MH-36 (CRM migration, LH-D03).
