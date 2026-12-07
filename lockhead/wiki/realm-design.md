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

ACR values map to Keycloak Levels of Authentication 1, 2, 3 through the realm attribute `acr.loa.map` and drive step-up (§3.3).
Every browser login is raised to at least `lockhead-mfa`, so a client sending no `acr_values` (or `lockhead-pwd`) still gets a second factor.
The `acr` claim is the highest requested value the login reached; without `acr_values` it is the highest level reached.

## Browser flow `browser-lockhead`

Configured in `lockhead/realm-config/flows` (LH-005); the conditions and the "require ACR" step are Lockhead providers in `lockhead/authenticators`.

1. SSO cookie; if the session level is below the requested one, login continues at the missing level only (step-up).
2. Username and password (level 1, `amr` `pwd`).
3. Raise the requested level to `lockhead-mfa`; for members of `/func/passkey-required` raise it to `lockhead-phr`.
4. Level 2, only when `lockhead-phr` is neither requested nor required: TOTP (`otp`), security key or passkey (`hwk`).
5. Level 3 when `lockhead-phr` is requested or required: passkey or security key only (`hwk`).
6. Required action `lockhead-select-mfa` if the user has no qualifying method (LH-015).
7. Required action `lockhead-recovery-codes` after the first enrolment (LH-015).

TOTP and email OTP are refused for level 3 because their executions are not in the branch that runs: "Try another way" and a submitted execution id can only reach executions of that branch.
Email OTP joins the level 2 branch with its authenticator (LH-015); `swk` is not issued (OI-23).
After an external IdP login the flow `lockhead-post-broker` repeats steps 3 to 5; every identity provider must set it as its post-broker login flow (LH-036).
A session created before a user joined `/func/passkey-required` is still accepted by SSO for `lockhead-mfa` clients until it ends.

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
