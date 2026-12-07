# Tokens, API and events

Source: SRS §8, with the `iam-sync` API moved into the server (LH-D04).

## Standard OIDC endpoints (§8.1)

Base `https://<sso-host>/realms/<realm>`; discovery at `/.well-known/openid-configuration`.
Endpoints: `/protocol/openid-connect/auth`, `/token`, `/userinfo`, `/logout`, `/certs`, `/token/introspect`, `/revoke`; SAML at `/protocol/saml` and `/protocol/saml/descriptor`.
The admin API is reachable only from the internal network and the admin IP range (SEC-SSO-03).

## Token content (§8.2, FR-SSO-13.01, 13.06)

Access token: JWT, ES256 (RS256 per client, OI-08), 5 minutes.
Claims: `iss`, `sub`, `aud`, `azp`, `exp`, `iat`, `jti`, `sid`, `acr`, `amr`, `employee_id`, `org_unit_code`, `groups`, `preferred_username`, `locale`.
`amr` values: `pwd`, `otp`, `hwk`, `swk` (FR-SSO-02.09).
ID token adds `name`, `email`, `email_verified`, `nonce`, `auth_time`.
Logout token (Back-Channel Logout 1.0): `iss`, `aud`, `iat`, `jti`, `sid`, `events`.
Never in tokens: phone, birth date, salary, fine-grained permissions.
Apps must check `iss`, `aud`, `exp`, signature by `kid`, and `acr` for sensitive functions.
Dropped claim: `crm_user_id`.

## Lockhead admin API (replaces §8.3)

Served by Lockhead modules under the realm admin API (A04), authenticated with Keycloak admin tokens.
Admin users need an `iam.*` role and a `lockhead-phr` session.
Because the `iam.*` roles are realm roles, Lockhead admins sign in to the managed realm itself; the admin console shows the Lockhead area only then, and only when the server runs a module whose SPI or provider id starts with `lockhead` (LH-003).
JSON, errors as RFC 9457 Problem Details, paging `?first=&max=` (≤ 100), following admin API conventions.
Paths below are logical; each card fixes the concrete path in its own module, under `/admin/realms/{realm}/lockhead-<module>/`.
The shared helper in `lockhead/common` (LH-001) checks the realm role only; the `lockhead-phr` session requirement is not enforced yet (see `open-issues.md`).

| Capability | Role | Screen | Module |
|---|---|---|---|
| List users with aggregated state, filters `q`, `org`, `source`, `status`, `mfa`; CSV export | admin, auditor, helpdesk (read) | MH-20 | `lockhead/lifecycle` |
| Create manual user (contractor, `adm-` account) | admin | MH-21 | `lockhead/lifecycle` |
| User detail summary: groups, methods, sessions, recent events | admin, auditor | MH-22 | `lockhead/lifecycle` |
| Lock, unlock with reason, revoke sessions, require reset | admin (helpdesk: unlock temporary lock) | MH-23 | `lockhead/lifecycle` |
| Revoke sessions (all or by `sid`) | admin, the user | MH-19, 23 | `lockhead/lifecycle` |
| Reset MFA with reason and ticket (approval for privileged) | admin | MH-22 | `lockhead/lifecycle` |
| Deactivation schedules: list, confirm, execute now, retry step | admin | MH-24, 25 | `lockhead/offboarding` |
| Org tree, functional groups, membership with expiry, rules | admin | MH-26 | `lockhead/groups` |
| Client metadata, validation, suspend, back-channel health | admin (auditor read, no secrets) | MH-27–29, 34 | `lockhead/clients` |
| Service accounts, secret rotate with overlap, revoke | admin, owner | MH-30 | `lockhead/clients` |
| Approvals: list pending, approve, reject | approver | MH-29, 31 | `lockhead/governance` |
| Security policy: read, draft, submit, history | admin | MH-31 | `lockhead/governance` |
| Events: search, export | admin, auditor | MH-33 | `lockhead/events` |
| Alerts: list, resolve (safe, actioned), rule settings | admin | MH-33 | `lockhead/login-alerts` |
| SCIM 2.0 `/Users`, `/Groups` (Could) | HR service | — | `scim/` (built-in) |

Dropped: `/migration/*`, `/webhooks/crm-hr`, `GET /users/{id}/summary` for SYS-02 (no consumer).

## Outbound events (§8.4, A05)

CloudEvents 1.0 over HTTPS POST webhooks with `X-Lockhead-Signature: sha256=<HMAC>` and `X-Lockhead-Event-Id`; receivers deduplicate by `id`.
Delivery from an outbox with retries at 1 min, 5 min, 30 min, 2 h, 6 h; after 5 failures mark failed and email admins.

| Type | When |
|---|---|
| `lockhead.iam.user.created` | User created |
| `lockhead.iam.user.updated` | Attributes or org unit changed (FR-SSO-06.03) |
| `lockhead.iam.user.locked` | Admin lock (MH-23) |
| `lockhead.iam.user.deactivation_scheduled` | Deactivation scheduled |
| `lockhead.iam.user.deactivated` | Deactivated |
| `lockhead.iam.user.reactivated` | Rehired or reactivated |
| `lockhead.iam.group.changed` | Group or membership changed (FR-SSO-07.06) |
| `lockhead.iam.client.created` | Client created (FR-SSO-08.08) |
| `lockhead.iam.alert.raised` | Login alert raised |

Dropped: `user.migrated`.
There is no consumer today (OI-17).

## Keycloak events recorded (FR-SSO-12.01)

`LOGIN`, `LOGIN_ERROR`, `LOGOUT`, `CODE_TO_TOKEN`, `CODE_TO_TOKEN_ERROR`, `REFRESH_TOKEN_ERROR`, `UPDATE_PASSWORD`, `UPDATE_CREDENTIAL`, `REMOVE_CREDENTIAL`, `RESET_PASSWORD`, `IDENTITY_PROVIDER_LINK_ACCOUNT` and others, plus all admin events, within 5 seconds.
A `REFRESH_TOKEN_ERROR` caused by refresh-token reuse carries the details `lockhead_severity=high` and `lockhead_refresh_token_reuse=true`, so `lockhead-events` can flag it (FR-SSO-05.03, LH-011).
Never stored: passwords, OTP codes, tokens, authorization codes, recovery codes (FR-SSO-12.02, SEC-SSO-08).
