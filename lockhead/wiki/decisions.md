# Decisions

Authoritative.
Where this page and the SRS disagree, this page wins.
Contradictions inside the SRS that are not settled here are in `open-issues.md`.

## Product decisions (closed)

### LH-D01 Naming

Product components move from `mrc-*` to `lockhead-*`; see `naming.md`.
Customer deployment data may remain as examples, but no code, configuration key or test may depend on a customer name.

### LH-D02 Customization model

Build directly in this Keycloak fork.
SRS constraint §2.6.1 ("do not modify Keycloak core, only SPI and theme") is dropped.
Prefer SPIs and new modules under `lockhead/`; modify core only when needed.
Mark every core change (a code comment and the task card) so upstream Keycloak merges stay feasible.

### LH-D03 Scope

CRM does not exist.
Dropped: SSO-F14 (CRM account migration), INT-SSO-01, INT-SSO-02, INT-SSO-03, the `legacy-crm` SPI, the `mrc-oidc` Flask library, Mattermost notifications, Bước 0 and all CRM tasks.
Kept: SSO-F01 to F05 and F07 to F13 in full.
SSO-F06 keeps only admin-side lifecycle: manual creation, expiry, scheduled deactivation, rehire; there is no HR source.
Notifications are email only (INT-SSO-04 minus Mattermost).
Screens SSO-MH-35, 36 and flow SSO-LU-14 are dropped; TC-SSO-20 to 23 are dropped.

### LH-D04 Architecture

No separate Python `iam-sync`, no separate React `iam-console`, no Keycloakify.
Admin screens extend `js/apps/admin-ui`; account screens extend `js/apps/account-ui`.
The login and email theme is a `lockhead` theme in this repository (`lockhead/themes`).
Event storage, login alerts, two-person approval, scheduled deactivation and expiry are Java SPIs or modules inside the server.
The SRS `iam-sync` REST API (§8.3) becomes admin REST endpoints served by Lockhead modules.

### LH-D05 No dates

The SRS sprint and cutover dates (Oct 2026 to Jan 2027) are obsolete.
The backlog is ordered in waves, not dates.

### LH-D06 Coarse realm roles and approver (closes OI-10, decided 2026-12-06)

The coarse realm roles are `staff`, `contractor`, `iam.admin`, `iam.approver`, `iam.auditor`, `iam.helpdesk`.
Two-person approval uses the single role `iam.approver`, and the approver must be a different person from the requester.
`iam.helpdesk` can view users and unlock a temporary lock, nothing else.
The SRS variants `iam.security_approver`, "second `iam.admin`" and "CISO approves production" are dropped.

### LH-D07 Client secrets (closes OI-09, decided 2026-12-06)

No core change now: Keycloak keeps storing client secrets retrievably.
A secret is shown once in the registration wizard or rotation dialog and is never displayed again in any Lockhead screen or API response.
New clients are recommended to use `private_key_jwt`.
Hashed secret storage is deferred as a possible later change.

### LH-D08 Refused authorization requests (closes OI-22, decided 2026-12-06)

FR-SSO-01.01 is met by Keycloak's built-in behaviour, with no core change.
A `/auth` request whose `redirect_uri` does not exactly match a registered one gets an error page and no redirect.
A request with an exactly registered `redirect_uri` but a missing or `plain` PKCE challenge, or a response type other than `code`, gets an OAuth error redirect to that URI (RFC 6749 §4.1.2.1) and never a code.

## Working assumptions (made while building this wiki; confirm or replace)

* **A01 Built-ins first:** use Keycloak features already in this fork before writing code: recovery codes, WebAuthn passwordless, conditional authenticators, Level of Authentication (ACR to LoA), client policies (PKCE, secure redirect URIs, secret rotation), user profile, brute-force protection, workflows, organizations, SCIM module.
* **A02 Org tree:** with no HR source, the `/org/...` group tree and `org_unit_code`, `job_title`, `employee_id` are maintained by administrators (or later by SCIM, FR-SSO-06.13).
  Users still see these attributes read-only.
* **A03 Module layout:** Java modules live in `lockhead/<module>`; LH-001 scaffolds them all so later cards never edit a shared parent file.
* **A04 Admin REST:** Lockhead modules expose admin endpoints under the realm admin API and are protected by the `iam.*` realm roles.
* **A05 Outbound events:** the CloudEvents webhook outbox (SRS §8.4) is kept but has no consumer today, so its card is late in the backlog.
* **A06 Realm config as code:** realm configuration is versioned in `lockhead/realm-config`, split into one subdirectory per area so cards edit disjoint files (SRS §2.6.6).
  It is applied with keycloak-config-cli, which updates an existing realm idempotently; the merge rules are in `lockhead/realm-config/README.md` (LH-002).

## SRS open decisions (§14)

| Id | Question (short) | Status |
|---|---|---|
| QĐ-SSO-01 | Keycloak before or after CRM hardening | Closed, obsolete: no CRM (LH-D03). |
| QĐ-SSO-02 | HR source of truth | Closed: no HR source; admin-managed lifecycle (LH-D03, A02); SCIM is Could. |
| QĐ-SSO-03 | Login host and username format | Open per deployment. Product makes host, RP ID and username pattern configurable; changing the RP ID later invalidates all passkeys. |
| QĐ-SSO-04 | Login languages | Open for confirmation. Product ships `vi` (default), `en`, `km`. |
| QĐ-SSO-05 | Contractor account policy | Closed as product defaults: max 180 days (consultants 90), sponsor required, TOTP minimum, configurable. |
| QĐ-SSO-06 | Passkey-required groups, hardware keys | Closed for product: membership of `/func/passkey-required` drives it; the member list and key budget are deployment data (`ops.md`). |
| QĐ-SSO-07 | Google, Microsoft or neither | Closed for product: SSO-F03 is built (S) and disabled by default; each deployment enables it. |
| QĐ-SSO-08 | Shared or dedicated server | Ops (`ops.md`). |
| QĐ-SSO-09 | Mattermost edition | Closed, dropped (LH-D03). |
| QĐ-SSO-10 | Custom admin app or Keycloak admin console | Closed by LH-D04: extend `js/apps/admin-ui`. |
| QĐ-SSO-11 | Named admins and second approver | Ops (`ops.md`); the product enforces at least two admins and a distinct approver. |
| QĐ-SSO-12 | Cutover timing vs year-end close | Closed, obsolete (LH-D05). |
