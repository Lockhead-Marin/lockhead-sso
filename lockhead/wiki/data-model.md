# Data model

Source: SRS §7, adapted by LH-D04.
The SRS `iam` schema owned by `iam-sync` becomes tables owned by Lockhead modules inside the Keycloak database, created by each module's own Liquibase changelog (never edit a released changeset).
No other application connects to the database (§7.1).

## Entities in Keycloak (§7.2)

| Entity | Main data | Notes |
|---|---|---|
| User | `id` (= `sub`), `username`, `email`, `email_verified`, names, `enabled`, created time, extended attributes | Business state derives from `enabled`, `expires_at`, required actions, temporary lock. |
| Credential | type (`password`, `otp`, `webauthn-passwordless`, `webauthn`, `recovery-codes`), label, created, last used | Hashes or public keys only. |
| Group | path `/org/...` or `/func/...`; attributes `org_unit_code`, `source`, `status` | |
| Client | `client_id`, name, type, redirect URIs, back-channel URL; attributes `owner_business`, `owner_tech`, `environment`, `min_acr` | Secret stored retrievably by Keycloak, shown once, never redisplayed (LH-D07). |
| Session | `sid`, user, IP, start, last activity, clients, `acr` | |

## User profile attributes (§7.2a)

| Attribute | Type | Required | Editable by | Notes |
|---|---|---|---|---|
| `employee_id` | string ≤ 20 | Yes, except service | admin | Unique link key. |
| `org_unit_code` | string | Yes | admin | Primary org unit (FR-SSO-07.05). |
| `job_title` | string | No | admin | |
| `phone` | string | No | admin | Never in tokens; visible to the user and admins. |
| `account_type` | enum | Yes | admin | `employee`, `contractor` (also partners and suppliers), `consultant` (also auditors), `privileged`, `service`. |
| `expires_at` | date | Yes for `contractor`, `consultant` | admin | Account disabled at 23:59 of that date in the realm time zone. |
| `sponsor_employee_id` | string | Yes for `contractor`, `consultant` | admin | Sponsor. |
| `source` | enum | Yes | system | `manual`; `scim` reserved for FR-SSO-06.13. |
| `locale` | enum | No | user | `vi`, `en`, `km`. |

Dropped by LH-D03: `crm_user_id`, `migration_state`, `source = crm_hr`.

`employee_id` is unique among non-privileged accounts; an `adm-` account carries its owner's `employee_id` (FR-SSO-06.11), at most one per owner.

## Lifecycle state attributes (LH-008)

System state kept as unmanaged user attributes (realm policy `ADMIN_VIEW`: admins see them, users neither see nor edit them), ISO-8601 instants:
`lockhead.disabled_at` and `lockhead.disabled_reason` (`expired`, `admin` or Keycloak's own reason), `lockhead.archived_at`, `lockhead.locked_at` and `lockhead.locked_reason` (admin lock, shared with LH-018), `lockhead.sponsor_missing_since`, `lockhead.sponsor_reminded_for`, `lockhead.deactivation_at` (set by LH-019), `lockhead.justification`.
Realm attributes: `lockhead.timeZone` (IANA id, server zone if unset; Keycloak realms have none) and `lockhead.usernamePattern` (default `{first}.{last}`).

## Lockhead tables (from SRS §7.3)

| Table | Purpose | Owner module |
|---|---|---|
| `LOCKHEAD_AUTH_EVENT` | User and admin events: realm, time, category (`USER`, `ADMIN`), type, user, client, session, IP, geo country and city, user agent, device fingerprint, result, error, filtered details, risk (`none`…`high`). Pruned by month (LH-023). Columns as built: `F12` implementation notes. | `lockhead/events` |
| `LOCKHEAD_LOGIN_ALERT` | `rule_code`, user, severity, status (`open`, `safe`, `actioned`), evidence, created, handled by and at, action. | `lockhead/login-alerts` |
| `LOCKHEAD_TRUSTED_DEVICE` | Remembered devices per user: fingerprint, first and last seen, location. | `lockhead/device-trust` |
| `LOCKHEAD_DEPROVISION` | Scheduled deactivation: user, effective time, reason (`contract_end`, `admin`, `offboarding`), requested by, status (`scheduled`, `executing`, `done`, `cancelled`, `failed`), per-step result, confirmed by and at. | `lockhead/offboarding` |
| `LOCKHEAD_APPROVAL_REQUEST` | Two-person approval: kind (`client_create`, `client_update`, `policy_change`, `mfa_reset_privileged`, `idp_create`), target, diff, requested by and at, status (`pending`, `approved`, `rejected`, `expired`, `applied`), decided by, at, note; expires after 72 h. Approver ≠ requester. | `lockhead/governance` |
| `LOCKHEAD_POLICY_VERSION` | Versioned security policy: number, content, effective date, proposer, approver, state. | `lockhead/governance` |
| `LOCKHEAD_OUTBOX`, `LOCKHEAD_SUBSCRIBER` | Outgoing CloudEvents with retry state; webhook subscribers with event types and HMAC secret reference. | `lockhead/outbox` |

Dropped: `iam.sync_event` (no HR source) and `iam.migration_account` (no CRM).
Group membership expiry and functional-group rules may be stored as group or membership attributes (`lockhead/groups` decides).

## Classification and retention (§7.4)

| Data | Class | Retention |
|---|---|---|
| User profile | Basic personal data | Employment + 90 days disabled + 5 years archived (minimal identity fields only) |
| Credentials | Authentication secrets | Until removed or account archived |
| Login events | Sensitive identity log | 13 months searchable, 5 years archived |
| Admin and approval log | Audit log | 5 years; 10 years for actions on accounting users |
