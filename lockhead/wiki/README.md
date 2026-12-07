# Lockhead SSO requirements wiki (index)

Read this index first, then only the pages your task card links.
Rules for editing the wiki are in [CLAUDE.md](CLAUDE.md); history is in [log.md](log.md).
Raw sources (Vietnamese, immutable) are in `lockhead/sources/`.

## Start here

* [decisions.md](decisions.md) — authoritative decisions LH-D01 to D07, working assumptions, status of QĐ-SSO-01 to 12.
* [open-issues.md](open-issues.md) — SRS contradictions and scope-cut gaps (OI-01 to OI-22; OI-09, OI-10 and OI-22 closed) with proposed defaults.
* [naming.md](naming.md) — MRC to Lockhead rename map and example deployment values.
* [backlog.md](backlog.md) — 44 implementation cards in 6 parallel waves, with module ownership.
* [progress.md](progress.md) — checklist of every card; the implementing session ticks its row in its own PR.
* [modules.md](modules.md) — which card owns which directory, in order.
* [ops.md](ops.md) — infrastructure, deployment decisions, verification and people tasks (not cards).

## Cross-cutting

* [realm-design.md](realm-design.md) — realm parameters, roles, groups, ACR levels, `browser-lockhead` flow, sessions, BFF pattern (SRS §3.3–3.5).
* [tokens-api-events.md](tokens-api-events.md) — OIDC endpoints, token claims, Lockhead admin API, outbound CloudEvents (SRS §8).
* [data-model.md](data-model.md) — user profile attributes, Lockhead tables, retention (SRS §7).
* [notifications.md](notifications.md) — email template catalog and rules (SRS §5.4, email only).
* [nfr.md](nfr.md) — NFR-SSO-01 to 11 (SRS §9).
* [security.md](security.md) — SEC-SSO requirements, threats, compliance, core changes with security impact (SRS §10).
* [testing.md](testing.md) — test strategy, in-scope TC-SSO scenarios mapped to cards, acceptance criteria (SRS §12).
* [glossary.md](glossary.md) — terms and abbreviations.

## Features

* [F01 Single sign-on](features/F01-single-sign-on.md) — PKCE-only authorization, generic errors, SSO reuse, new-device warning (SRS §4.1).
* [F02 Multi-factor authentication](features/F02-multi-factor-authentication.md) — passkey-only group, TOTP, recovery codes, `acr`/`amr` (SRS §4.2).
* [F03 External IdP](features/F03-external-idp.md) — optional Google or Microsoft login linking existing users only (SRS §4.3).
* [F04 Password reset](features/F04-password-reset.md) — neutral, rate-limited, latest-link-only reset with MFA (SRS §4.4).
* [F05 Sessions and global logout](features/F05-sessions-global-logout.md) — session limits, back-channel logout with retries, revocation (SRS §4.5).
* [F06 User lifecycle](features/F06-user-lifecycle.md) — admin-side creation, expiry, scheduled deactivation, rehire; no HR source (SRS §4.6).
* [F07 Groups and org](features/F07-groups-org.md) — admin-managed org tree, functional groups with rules and expiry (SRS §4.7).
* [F08 Client registration](features/F08-client-registration.md) — app catalog, 3-step wizard, strict URIs, production approval (SRS §4.8).
* [F09 Service accounts](features/F09-service-accounts.md) — owners, IP limits, expiring secrets, overlap rotation (SRS §4.9).
* [F10 Password, MFA, lockout policy](features/F10-password-mfa-lockout-policy.md) — password rules, lockout, versioned policy with approval (SRS §4.10).
* [F11 Account portal](features/F11-account-portal.md) — self-service info, methods, sessions in `account-ui` (SRS §4.11).
* [F12 Login events and alerts](features/F12-login-events-alerts.md) — event storage, six alert rules, retention (SRS §4.12).
* [F13 Tokens and JWKS](features/F13-tokens-jwks.md) — claims, signing algorithms, key rotation, introspection (SRS §4.13).

SSO-F14 (CRM migration) is dropped (LH-D03).

## Screens

* [Common rules and flows](screens/common-rules.md) — UI rules for every screen and flows SSO-LU-01 to 13 (SRS §6.1–6.2).
* [Login and two-factor](screens/login-mfa.md) — SSO-MH-01 to 07 (SRS §6.4.1).
* [First activation](screens/activation.md) — SSO-MH-08 to 12 (SRS §6.4.2).
* [Recovery and session end](screens/recovery-session-end.md) — SSO-MH-13 to 17 (SRS §6.4.3).
* [Account portal](screens/account-portal.md) — SSO-MH-18, 19 (SRS §6.4.4).
* [User administration](screens/user-admin.md) — SSO-MH-20 to 26 (SRS §6.4.5).
* [Apps and service accounts](screens/apps-service-accounts.md) — SSO-MH-27 to 30 (SRS §6.4.6).
* [Policy, IdP, events](screens/policy-idp-events.md) — SSO-MH-31 to 33 (SRS §6.4.7).
* [App catalog](screens/app-catalog.md) — SSO-MH-34; MH-35 and 36 dropped (SRS §6.4.8).

## Task cards

* [LH-001](tasks/LH-001.md) — Lockhead module scaffold and server wiring.
* [LH-002](tasks/LH-002.md) — Realm baseline as code.
* [LH-003](tasks/LH-003.md) — Admin UI Lockhead section skeleton.
* [LH-004](tasks/LH-004.md) — Lockhead login and email theme skeleton.
* [LH-005](tasks/LH-005.md) — Group- and ACR-conditional MFA flow `browser-lockhead`.
* [LH-006](tasks/LH-006.md) — Password policy extensions.
* [LH-007](tasks/LH-007.md) — `lockhead-events` storage and query API.
* [LH-008](tasks/LH-008.md) — Account lifecycle model, manual accounts and expiry.
* [LH-009](tasks/LH-009.md) — Two-person approval framework.
* [LH-010](tasks/LH-010.md) — Client governance and validation.
* [LH-011](tasks/LH-011.md) — Session revocation and back-channel logout hardening.
* [LH-012](tasks/LH-012.md) — Test harness and sample OIDC apps.
* [LH-013](tasks/LH-013.md) — Token claims, client scopes and signing keys.
* [LH-014](tasks/LH-014.md) — Groups: org tree, functional groups and membership rules.
* [LH-015](tasks/LH-015.md) — `lockhead-select-mfa`, activation sequence and recovery codes.
* [LH-016](tasks/LH-016.md) — Login and session-end pages.
* [LH-017](tasks/LH-017.md) — Login alert rules.
* [LH-018](tasks/LH-018.md) — Admin account actions API.
* [LH-019](tasks/LH-019.md) — Scheduled deactivation (offboarding).
* [LH-020](tasks/LH-020.md) — Security policy versioning.
* [LH-021](tasks/LH-021.md) — Service accounts and secret rotation.
* [LH-022](tasks/LH-022.md) — Self-service password reset hardening.
* [LH-023](tasks/LH-023.md) — Event retention and archive.
* [LH-024](tasks/LH-024.md) — Admin UI: user list and manual creation.
* [LH-025](tasks/LH-025.md) — Admin UI: groups and org tree.
* [LH-026](tasks/LH-026.md) — Login lockout and brute-force rules.
* [LH-027](tasks/LH-027.md) — MFA and activation pages.
* [LH-028](tasks/LH-028.md) — New-device detection and "Not me".
* [LH-029](tasks/LH-029.md) — Admin UI: user detail, lock and force logout, MFA reset.
* [LH-030](tasks/LH-030.md) — Admin UI: scheduled deactivation.
* [LH-031](tasks/LH-031.md) — Admin UI: connected apps catalog and registration wizard.
* [LH-032](tasks/LH-032.md) — Admin UI: service accounts and rotation.
* [LH-033](tasks/LH-033.md) — Admin UI: security policy and approvals inbox.
* [LH-034](tasks/LH-034.md) — Admin UI: login events and alerts.
* [LH-035](tasks/LH-035.md) — Account UI: personal info and sign-in methods.
* [LH-036](tasks/LH-036.md) — External IdP federation.
* [LH-037](tasks/LH-037.md) — Reset and new-device pages.
* [LH-038](tasks/LH-038.md) — Account UI: devices and sessions.
* [LH-039](tasks/LH-039.md) — Outbound lifecycle event webhooks.
* [LH-040](tasks/LH-040.md) — Signing-key rotation automation.
* [LH-041](tasks/LH-041.md) — SCIM provisioning evaluation (Could).
* [LH-042](tasks/LH-042.md) — End-to-end acceptance suite.
* [LH-043](tasks/LH-043.md) — Load test.
* [LH-044](tasks/LH-044.md) — `lockhead-phr` check for the Lockhead admin API.
