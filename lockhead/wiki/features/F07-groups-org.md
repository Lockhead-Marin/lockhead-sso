# SSO-F07 Groups and organisation structure

Source: SRS §4.7, adapted by A02 and OI-13 (no HR source).

## Requirements

| Id | Requirement (adapted) | MoSCoW | MH |
|---|---|---|---|
| FR-SSO-07.01 | The org tree (up to 5 levels: unit code, name, parent, head) is represented as `/org/...` groups, maintained by admins (was: synced from CRM). | M | MH-26 |
| FR-SSO-07.02 | `/org` groups are edited only through the org-tree screen by `iam.admin`; `/func/...` groups are freely managed functional groups. | M | MH-26 |
| FR-SSO-07.03 | Functional-group membership can have an expiry; expired memberships are removed automatically. | S | MH-26 |
| FR-SSO-07.04 | A dissolved unit that still has members is marked "inactive", not deleted, until empty. | M | MH-26 |
| FR-SSO-07.05 | A user can belong to several teams: one primary, others secondary; `org_unit_code` = primary unit. | M | MH-22 |
| FR-SSO-07.06 | Every group change emits `group.changed`. | M | — |

Extra rules from MH-26:
* Functional groups may have membership rules by org unit or job title (for example every accounting member is in `/func/passkey-required`); rules re-run when a user's unit or title changes.
* A functional group referenced by a policy or client cannot be deleted.
* Group attributes exposed to tokens: `org_unit_code`, `groups` (OI-12).

## Flows

SSO-LU-10 (now admin-managed).

## Acceptance

* TC-SSO-13 (rewritten: admin moves a user; groups change; `user.updated` and `group.changed` emitted).

## Build area

* `lockhead/groups` (LH-014); screen in `js/apps/admin-ui/src/lockhead/groups` (LH-025); events via `lockhead/outbox` (LH-039).
* Consider Keycloak organizations only if they fit the tree; the SRS assumes groups.

## Related

`realm-design.md`, `features/F06-user-lifecycle.md`, `screens/user-admin.md`.
