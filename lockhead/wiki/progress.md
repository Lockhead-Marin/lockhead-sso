# Progress

Checklist of every card in [backlog.md](backlog.md); one row per card.
A card is `[x]` only when its PR is merged into `main`.

How to update:

* The session that implements a card ticks that card's row (`[x]`, status `Done`, PR link) in a commit of the card's own PR, so the row reaches `main` exactly when the PR is merged.
* Change only your card's row: rows sit on separate lines, so parallel PRs do not conflict.
* A Stop hook (`.claude/hooks/progress-reminder.sh`) reminds a session whose branch changed code but not this page.
* Work in progress and open PRs are not tracked here: see the open pull requests on GitHub.

## Wave 0

| Done | Card | Title | Status | PR |
|---|---|---|---|---|
| [x] | [LH-001](tasks/LH-001.md) | Lockhead module scaffold and server wiring | Done | [#5](https://github.com/Lockhead-Marin/lockhead-sso/pull/5) |
| [x] | [LH-002](tasks/LH-002.md) | Realm baseline as code | Done | [#4](https://github.com/Lockhead-Marin/lockhead-sso/pull/4) |
| [x] | [LH-003](tasks/LH-003.md) | Admin UI Lockhead section skeleton | Done | [#3](https://github.com/Lockhead-Marin/lockhead-sso/pull/3) |

## Wave 1

| Done | Card | Title | Status | PR |
|---|---|---|---|---|
| [x] | [LH-004](tasks/LH-004.md) | Login and email theme skeleton | Done | |
| [x] | [LH-005](tasks/LH-005.md) | Group- and ACR-conditional MFA flow | Done | [#9](https://github.com/Lockhead-Marin/lockhead-sso/pull/9) |
| [x] | [LH-006](tasks/LH-006.md) | Password policy extensions | Done | |
| [x] | [LH-007](tasks/LH-007.md) | `lockhead-events` storage and query API | Done | [#8](https://github.com/Lockhead-Marin/lockhead-sso/pull/8) |
| [x] | [LH-008](tasks/LH-008.md) | Account lifecycle model, manual accounts, expiry | Done | [#10](https://github.com/Lockhead-Marin/lockhead-sso/pull/10) |
| [x] | [LH-009](tasks/LH-009.md) | Two-person approval framework | Done | |
| [x] | [LH-010](tasks/LH-010.md) | Client governance and validation | Done | |
| [x] | [LH-011](tasks/LH-011.md) | Session revocation and back-channel logout (core) | Done | [#6](https://github.com/Lockhead-Marin/lockhead-sso/pull/6) |
| [x] | [LH-012](tasks/LH-012.md) | Test harness and sample OIDC apps | Done | |
| [x] | [LH-013](tasks/LH-013.md) | Token claims, client scopes, signing keys | Done | |
| [x] | [LH-014](tasks/LH-014.md) | Groups: org tree, functional groups, rules | Done | |

## Wave 2

| Done | Card | Title | Status | PR |
|---|---|---|---|---|
| [ ] | [LH-015](tasks/LH-015.md) | `lockhead-select-mfa`, activation, recovery codes | Not started | |
| [ ] | [LH-016](tasks/LH-016.md) | Login and session-end pages | Not started | |
| [ ] | [LH-017](tasks/LH-017.md) | Login alert rules | Not started | |
| [ ] | [LH-018](tasks/LH-018.md) | Admin account actions API | Not started | |
| [ ] | [LH-019](tasks/LH-019.md) | Scheduled deactivation (offboarding) | Not started | |
| [ ] | [LH-020](tasks/LH-020.md) | Security policy versioning | Not started | |
| [ ] | [LH-021](tasks/LH-021.md) | Service accounts and secret rotation | Not started | |
| [ ] | [LH-022](tasks/LH-022.md) | Self-service password reset hardening | Not started | |
| [ ] | [LH-023](tasks/LH-023.md) | Event retention and archive | Not started | |
| [ ] | [LH-024](tasks/LH-024.md) | Admin UI: user list and manual creation | Not started | |
| [ ] | [LH-025](tasks/LH-025.md) | Admin UI: groups and org tree | Not started | |
| [ ] | [LH-044](tasks/LH-044.md) | `lockhead-phr` check for the Lockhead admin API | Not started | |

## Wave 3

| Done | Card | Title | Status | PR |
|---|---|---|---|---|
| [ ] | [LH-026](tasks/LH-026.md) | Login lockout and brute-force rules (core) | Not started | |
| [ ] | [LH-027](tasks/LH-027.md) | MFA and activation pages | Not started | |
| [ ] | [LH-028](tasks/LH-028.md) | New-device detection and "Not me" | Not started | |
| [ ] | [LH-029](tasks/LH-029.md) | Admin UI: user detail, lock, MFA reset | Not started | |
| [ ] | [LH-030](tasks/LH-030.md) | Admin UI: scheduled deactivation | Not started | |
| [ ] | [LH-031](tasks/LH-031.md) | Admin UI: connected apps and wizard | Not started | |
| [ ] | [LH-032](tasks/LH-032.md) | Admin UI: service accounts and rotation | Not started | |
| [ ] | [LH-033](tasks/LH-033.md) | Admin UI: security policy and approvals | Not started | |
| [ ] | [LH-034](tasks/LH-034.md) | Admin UI: login events and alerts | Not started | |
| [ ] | [LH-035](tasks/LH-035.md) | Account UI: personal info and sign-in methods | Not started | |
| [ ] | [LH-036](tasks/LH-036.md) | External IdP federation | Not started | |

## Wave 4

| Done | Card | Title | Status | PR |
|---|---|---|---|---|
| [ ] | [LH-037](tasks/LH-037.md) | Reset and new-device pages | Not started | |
| [ ] | [LH-038](tasks/LH-038.md) | Account UI: devices and sessions | Not started | |
| [ ] | [LH-039](tasks/LH-039.md) | Outbound lifecycle event webhooks | Not started | |
| [ ] | [LH-040](tasks/LH-040.md) | Signing-key rotation automation | Not started | |
| [ ] | [LH-041](tasks/LH-041.md) | SCIM provisioning evaluation (C) | Not started | |

## Wave 5

| Done | Card | Title | Status | PR |
|---|---|---|---|---|
| [ ] | [LH-042](tasks/LH-042.md) | End-to-end acceptance suite | Not started | |
| [ ] | [LH-043](tasks/LH-043.md) | Load test | Not started | |
