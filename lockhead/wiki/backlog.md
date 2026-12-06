# Backlog

New backlog for the decided architecture (LH-D01 to LH-D05); the original T-xxx do not map one to one.
Cards in the same wave touch disjoint directories, so each can run in its own session in parallel.
A later wave may start a card as soon as its listed dependencies are merged.
Brief an implementation session with one path: `lockhead/wiki/tasks/LH-NNN.md`.
Infra, operations and people work is in `ops.md`, not here.

Module ownership (which card owns which directory, in order) is in [modules.md](modules.md).

## Waves

Size is in person-days (pd).

### Wave 0 — foundation (9 pd)

| Card | Title | Start in | Size | Depends on |
|---|---|---|---|---|
| [LH-001](tasks/LH-001.md) | Lockhead module scaffold and server wiring | `lockhead/` | 3 | — |
| [LH-002](tasks/LH-002.md) | Realm baseline as code | `lockhead/realm-config` | 4 | — |
| [LH-003](tasks/LH-003.md) | Admin UI Lockhead section skeleton | `js/apps/admin-ui` | 2 | — |

### Wave 1 — core building blocks (43 pd)

| Card | Title | Start in | Size | Depends on |
|---|---|---|---|---|
| [LH-004](tasks/LH-004.md) | Login and email theme skeleton | `lockhead/themes` | 4 | 001 |
| [LH-005](tasks/LH-005.md) | Group- and ACR-conditional MFA flow | `lockhead/authenticators` | 5 | 001, 002 |
| [LH-006](tasks/LH-006.md) | Password policy extensions | `lockhead/password-policy` | 2 | 001 |
| [LH-007](tasks/LH-007.md) | `lockhead-events` storage and query API | `lockhead/events` | 5 | 001 |
| [LH-008](tasks/LH-008.md) | Account lifecycle model, manual accounts, expiry | `lockhead/lifecycle` | 5 | 001, 002 |
| [LH-009](tasks/LH-009.md) | Two-person approval framework | `lockhead/governance` | 5 | 001 |
| [LH-010](tasks/LH-010.md) | Client governance and validation | `lockhead/clients` | 4 | 001 |
| [LH-011](tasks/LH-011.md) | Session revocation and back-channel logout (core) | `services` | 4 | — |
| [LH-012](tasks/LH-012.md) | Test harness and sample OIDC apps | `lockhead/tests` | 4 | 001, 002 |
| [LH-013](tasks/LH-013.md) | Token claims, client scopes, signing keys | `lockhead/realm-config` | 2 | 002 |
| [LH-014](tasks/LH-014.md) | Groups: org tree, functional groups, rules | `lockhead/groups` | 3 | 001 |

### Wave 2 — features on the blocks (41 pd)

| Card | Title | Start in | Size | Depends on |
|---|---|---|---|---|
| [LH-015](tasks/LH-015.md) | `lockhead-select-mfa`, activation, recovery codes | `lockhead/authenticators` | 5 | 005 |
| [LH-016](tasks/LH-016.md) | Login and session-end pages | `lockhead/themes` | 3 | 004, 011 |
| [LH-017](tasks/LH-017.md) | Login alert rules | `lockhead/login-alerts` | 5 | 007 |
| [LH-018](tasks/LH-018.md) | Admin account actions API | `lockhead/lifecycle` | 4 | 008, 009 |
| [LH-019](tasks/LH-019.md) | Scheduled deactivation (offboarding) | `lockhead/offboarding` | 4 | 008 |
| [LH-020](tasks/LH-020.md) | Security policy versioning | `lockhead/governance` | 3 | 009 |
| [LH-021](tasks/LH-021.md) | Service accounts and secret rotation | `lockhead/clients` | 4 | 010 |
| [LH-022](tasks/LH-022.md) | Self-service password reset hardening | `lockhead/reset-credentials` | 4 | 001 |
| [LH-023](tasks/LH-023.md) | Event retention and archive | `lockhead/events` | 2 | 007 |
| [LH-024](tasks/LH-024.md) | Admin UI: user list and manual creation | `js/apps/admin-ui` | 4 | 003, 008 |
| [LH-025](tasks/LH-025.md) | Admin UI: groups and org tree | `js/apps/admin-ui` | 2 | 003, 014 |
| [LH-044](tasks/LH-044.md) | `lockhead-phr` check for the Lockhead admin API | `lockhead/common` | 1 | 001, 005 |

### Wave 3 — screens and hardening (46 pd)

| Card | Title | Start in | Size | Depends on |
|---|---|---|---|---|
| [LH-026](tasks/LH-026.md) | Login lockout and brute-force rules (core) | `lockhead/authenticators` | 5 | 015, 011, 020 |
| [LH-027](tasks/LH-027.md) | MFA and activation pages | `lockhead/themes` | 5 | 016, 015, 006 |
| [LH-028](tasks/LH-028.md) | New-device detection and "Not me" | `lockhead/device-trust` | 5 | 007, 018 |
| [LH-029](tasks/LH-029.md) | Admin UI: user detail, lock, MFA reset | `js/apps/admin-ui` | 4 | 018, 024 |
| [LH-030](tasks/LH-030.md) | Admin UI: scheduled deactivation | `js/apps/admin-ui` | 3 | 019, 003 |
| [LH-031](tasks/LH-031.md) | Admin UI: connected apps and wizard | `js/apps/admin-ui` | 5 | 010, 009, 003 |
| [LH-032](tasks/LH-032.md) | Admin UI: service accounts and rotation | `js/apps/admin-ui` | 3 | 021, 003 |
| [LH-033](tasks/LH-033.md) | Admin UI: security policy and approvals | `js/apps/admin-ui` | 3 | 020, 009, 003 |
| [LH-034](tasks/LH-034.md) | Admin UI: login events and alerts | `js/apps/admin-ui` | 4 | 007, 017, 003 |
| [LH-035](tasks/LH-035.md) | Account UI: personal info and sign-in methods | `js/apps/account-ui` | 5 | 015 |
| [LH-036](tasks/LH-036.md) | External IdP federation | `lockhead/idp` | 4 | 005, 003, 009 |

Admin UI cards in this wave each stay inside their own `src/lockhead/<area>` directory.

### Wave 4 — completion (14 pd)

| Card | Title | Start in | Size | Depends on |
|---|---|---|---|---|
| [LH-037](tasks/LH-037.md) | Reset and new-device pages | `lockhead/themes` | 3 | 027, 022, 028 |
| [LH-038](tasks/LH-038.md) | Account UI: devices and sessions | `js/apps/account-ui` | 3 | 028, 035, 011 |
| [LH-039](tasks/LH-039.md) | Outbound lifecycle event webhooks | `lockhead/outbox` | 4 | 018, 019, 014, 017, 010 |
| [LH-040](tasks/LH-040.md) | Signing-key rotation automation | `lockhead/keys` | 2 | 013 |
| [LH-041](tasks/LH-041.md) | SCIM provisioning evaluation (C) | `lockhead/realm-config` | 2 | 008 |

### Wave 5 — acceptance (7 pd)

| Card | Title | Start in | Size | Depends on |
|---|---|---|---|---|
| [LH-042](tasks/LH-042.md) | End-to-end acceptance suite | `lockhead/tests` | 5 | waves 0–4 |
| [LH-043](tasks/LH-043.md) | Load test | `lockhead/tests` | 2 | 012, 005 |

Total: 44 cards, 160 pd.

## Original tasks not carried over

Dropped with CRM, Mattermost, `iam-sync` and Keycloakify (LH-D03, LH-D04): T-001 to T-006, T-103, T-132, T-135, T-143, T-147, T-149, T-150, T-161 to T-163 (email part folded into LH-004), T-171 to T-183, T-200, T-213, T-224 to T-226.
Moved to `ops.md`: T-101, T-104 to T-109, T-129 (review), T-215 to T-218, T-221 to T-223, T-227 to T-229.
