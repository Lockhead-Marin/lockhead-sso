# Realm design

Source: SRS §3.3, §3.4, §3.5, §2.4, renamed per `naming.md`.
Configuration is kept as code in `lockhead/realm-config` (A06).

## Users and login names

* Usernames are case-insensitive; login by username or email is allowed; `email` is unique in the realm (§3.3).
* Extended attributes are defined with the Keycloak user profile; see `data-model.md`.
* Attributes from the (former) HR source are editable by admins only and read-only for users (A02).

## Groups and roles

* `/org/...` mirrors the organisation tree (division, department, team, up to 5 levels); maintained by admins (OI-13).
* `/func/...` are functional groups managed by admins, for example `/func/passkey-required`, `/func/finance-approvers`, `/func/oncall`, `/func/contractors`.
* Coarse realm roles only: `staff`, `contractor`, `iam.admin`, `iam.approver`, `iam.auditor`, `iam.helpdesk` (LH-D06); business roles are not stored here.

| Role | Who | Required authentication (§2.4) |
|---|---|---|
| Staff | ~165 employees | MFA, at least TOTP (`lockhead-mfa`) |
| Sensitive staff | Accounting, treasury, payment approvers, executives, sysadmins (~19) | Passkey only (`lockhead-phr`) |
| Contractor, seasonal | ~15, expiry ≤ 180 days | As staff |
| `iam.admin` | 2–3 IT admins using separate `adm-` accounts | Passkey or FIDO2 key |
| `iam.approver` | Second person for production changes | Passkey |
| `iam.auditor` | Read-only configuration, events, reports | Passkey |
| `iam.helpdesk` | View users, unlock temporary locks | Passkey |
| Service account | System-to-system | Client credentials or `private_key_jwt` |

## Client scopes

* `lockhead.profile`: full name, `employee_id`, org unit, job title.
* `lockhead.org`: `org_unit_code`, org tree path.
* `lockhead.groups`: coarse groups.

## Authentication levels (ACR)

| ACR | Meaning |
|---|---|
| `lockhead-pwd` | Password only; internal intermediate step, never enough for a client. |
| `lockhead-mfa` | Password plus TOTP or email OTP. |
| `lockhead-phr` | Passkey or FIDO2 security key (phishing-resistant). |

ACR values map to Keycloak Levels of Authentication and drive step-up (§3.3).

## Browser flow `browser-lockhead`

1. SSO cookie.
2. Username and password form.
3. Conditional on group or requested ACR: members of `/func/passkey-required`, or clients requesting `lockhead-phr`, get WebAuthn passwordless only; everyone else may use TOTP, WebAuthn or email OTP (email OTP only as an extra method).
4. Required action `lockhead-select-mfa` if the user has no qualifying method.
5. Required action `lockhead-recovery-codes` after the first enrolment.

The SRS step 2 branch for `legacy-crm` is dropped (LH-D03).

## Sessions and tokens

| Setting | Value |
|---|---|
| SSO session idle / max | 30 min / 10 h |
| Remember device | Reduces new-device warnings only; never skips MFA (OI-06) |
| Access token | 5 min |
| Refresh token | Rotating; idle 30 min; max 10 h (client session limits left at 0, which follows the SSO session) |
| Sensitive clients | Re-authenticate after 30 min: `max_age=1800` |
| Signing keys | ES256 preferred, RS256 for RSA-only clients; rotate every 90 days, publish 24 h before, keep old key 24 h |

## Web app integration pattern (BFF, §3.4)

1. App server creates `state`, `nonce`, `code_verifier` and redirects to `/realms/<realm>/protocol/openid-connect/auth` with S256 `code_challenge` and, if needed, `acr_values=lockhead-phr`.
2. Lockhead authenticates and redirects back with `code` and `state`.
3. App server checks `state`, exchanges the code with a client secret or `private_key_jwt`, verifies signature, `iss`, `aud`, `nonce`, `acr`.
4. App maps the user by `sub` (first time by `employee_id`), creates its own `HttpOnly; Secure; SameSite=Lax` session; tokens stay server side.
5. Logout redirects to `/logout` with `id_token_hint`; Lockhead sends back-channel logout to other apps of the session.
6. Sensitive functions without `lockhead-phr` re-authorize with `acr_values=lockhead-phr&max_age=1800` (step-up).

## Environments (§3.5)

| Environment | Example host | Realm | Data |
|---|---|---|---|
| Development | `localhost:8080` (`lockhead/realm-config/dev`) | `lockhead` (set by `LOCKHEAD_REALM`) | Synthetic |
| Staging / UAT | `sso-uat.<domain>` | deployment realm | Anonymised copy |
| Production | `sso.<domain>` | deployment realm | Real; deploy only via an approved pipeline |
