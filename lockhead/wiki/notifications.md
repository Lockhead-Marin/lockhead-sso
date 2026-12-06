# Notifications

Source: SRS §5.4 (INT-SSO-04), trimmed by LH-D03: email only, no Mattermost bot.
Templates live in the `lockhead` email theme (`lockhead/themes`) in `vi`, `en`, `km`, HTML and plain text.
Senders use the server email facility and the realm SMTP settings; SMTP setup itself is ops.
A template id `x-y` is rendered from `html/x-y.ftl` and `text/x-y.ftl` with the subject message key `xYSubject` (for example `lockheadNewDeviceSubject`); LH-001 fixed this convention in `lockhead/common`.

## Catalog

| Template id | Trigger | Source requirement |
|---|---|---|
| `lockhead-activation` | Account created; temporary password or activation link valid 72 h | FR-SSO-06.01 (manual), MH-21 |
| `password-reset` | Reset link, valid 15 min (Keycloak flow email) | FR-SSO-04.02 |
| `lockhead-password-changed` | Password changed or reset | FR-SSO-04.05 |
| `lockhead-credential-changed` | Method added, removed or alternative method used | MH-06, MH-18 |
| `lockhead-new-device` | Login from new device or location, with "Protect my account" link (single use, 24 h) | FR-SSO-01.08, MH-07 |
| `lockhead-locked` | Temporary lock or MFA lock | FR-SSO-01.05, 02.07 |
| `lockhead-was-it-you` | Alert rules a, b, e | FR-SSO-12.04 |
| `lockhead-security-alert` | Alert to the configured security mailbox | FR-SSO-12.04, OI-16 |
| `lockhead-admin-action` | Lock, force logout, MFA reset by an admin | FR-SSO-02.10, MH-23 |
| `lockhead-sponsor-reminder` | Contractor expiry in 14 days; sponsor left | FR-SSO-06.07, MH-21 |
| `lockhead-secret-expiry` | Client or service-account secret expires in 14 days | FR-SSO-09.03 |
| `lockhead-activation-complete` | Activation finished | MH-12 |
| `lockhead-approval-request` | Approval pending or decided | FR-SSO-08.05, 10.05 |

Dropped: migration reminders, Mattermost direct messages (FR-SSO-04.07).

## Rules

* Content never includes passwords, codes or tokens.
* Lock emails go only to accounts that exist (MH-03).
* Links in emails are signed, single use, and expire as stated.
* Rate limit per user and template to avoid floods (§5.4).
