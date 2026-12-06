# Security and compliance

Source: SRS §10.
SEC-SSO-06 (CRM password verification API) and SEC-SSO-07 (CRM HR webhooks) are dropped by LH-D03.

## Requirements (§10.1)

| Id | Requirement |
|---|---|
| SEC-SSO-01 | Lockhead code (themes, modules, admin and account UI extensions) meets OWASP ASVS 4.0 level 2; independent penetration test before production. |
| SEC-SSO-02 | TLS 1.2+, HSTS, cookies `Secure; HttpOnly; SameSite`; login pages with strict CSP and `frame-ancestors 'none'`. |
| SEC-SSO-03 | Admin console and Lockhead admin screens reachable only from office IP ranges or VPN; admins must use passkey or FIDO2; at least two active admins; sealed break-glass admin checked quarterly. |
| SEC-SSO-04 | Secrets (signing keys, client secrets, database passwords, HMAC keys) never in the repository; stored as files with mode 600 or container secrets; rotated per FR-SSO-09.03 and FR-SSO-13.03. |
| SEC-SSO-05 | Reverse-proxy rate limits on `/auth`, `/token`, `/login-actions` (for example 30 requests/min/IP on the login form), in addition to lockout. |
| SEC-SSO-08 | Logs never contain passwords, OTP codes, tokens, authorization codes or recovery codes; IPs shown masked to end users. |
| SEC-SSO-09 | Patch Keycloak security fixes within 7 days (high) or 30 days (medium); watch Keycloak advisories. In this fork that means merging upstream fixes promptly (LH-D02). |
| SEC-SSO-10 | Database backups encrypted before leaving the host. |

## Threats and controls (§10.2)

| Threat | Controls |
|---|---|
| Phishing for password and OTP | Passkey for sensitive groups (FR-SSO-02.02); new-device warning; passwords only on the login host |
| Password guessing, credential stuffing | Lockout per identifier and IP, rate limits, breached-password list, MFA for everyone |
| Token theft via app XSS | BFF pattern, no tokens in browsers, 5-minute access tokens |
| Stolen refresh token | Rotation, reuse detection revokes the session chain |
| Leavers keep access | Scheduled deactivation within 15 min, back-channel logout (no HR sync now: admin must schedule) |
| Admin abuse or admin takeover | Separate `adm-` accounts, passkey, IP restriction, two-person approval, admin log |
| Loss of the single server | Encrypted off-host backups, realm config as code, restore runbook, RTO 2 h |

The SRS threat "legacy password-verification API" is dropped with SSO-F14.

## Compliance (§10.3)

* Personal data of staff (name, email, phone, IP, device) is processed for "information system access management"; the deployment records this purpose and informs staff (Vietnamese Decree 13/2023 in the reference deployment).
* Login logs visible only to `iam.admin` and `iam.auditor`; users can see their own login history.
* Delete or anonymise data at the end of retention (`data-model.md`).
* The deployment owner issues an information security policy covering accounts, passwords, MFA and lost devices (`ops.md`).

## Core changes with security impact

Each needs a **core change** marker (LH-D02): lockout keying (OI-04), back-channel logout retries (OI-18), last-credential guard (OI-19).
Hashed client secrets are deferred (LH-D07); until then secrets are shown once and never redisplayed, and `private_key_jwt` is recommended.
