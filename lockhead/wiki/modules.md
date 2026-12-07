# Module ownership

Which backlog card owns which directory, in execution order.
Cards in the same wave never share a directory; see [backlog.md](backlog.md) for waves.

| Directory | Cards (in order) |
|---|---|
| `lockhead/` root, `lockhead/server-bundle`, distribution wiring | LH-001 |
| `lockhead/common` | LH-001, then LH-044 (the only later card allowed to edit it) |
| `lockhead/realm-config/base`, `dev` | LH-002 |
| `lockhead/realm-config/flows` | LH-005, then LH-028 |
| `lockhead/realm-config/tokens` | LH-013 |
| `lockhead/realm-config/reset` | LH-022 |
| `lockhead/realm-config/idp` | LH-036 |
| `lockhead/realm-config/scim` | LH-041 |
| `lockhead/themes` | LH-004, LH-016, LH-027, LH-037 |
| `lockhead/authenticators` | LH-005, LH-015, LH-026 |
| `lockhead/password-policy` | LH-006 |
| `lockhead/device-trust` | LH-028 |
| `lockhead/events` | LH-007, LH-023 |
| `lockhead/login-alerts` | LH-017 |
| `lockhead/lifecycle` | LH-008, LH-018 |
| `lockhead/offboarding` | LH-019 |
| `lockhead/groups` | LH-014 |
| `lockhead/governance` | LH-009, LH-020 |
| `lockhead/clients` | LH-010, LH-021 |
| `lockhead/reset-credentials` | LH-022 |
| `lockhead/idp` | LH-036 |
| `lockhead/outbox` | LH-039 |
| `lockhead/keys` | LH-040 |
| `lockhead/tests` | LH-012, LH-042 (`e2e/`), LH-043 (`load/`); integration tests of server modules, one package per module (LH-005 first) |
| `services/` (**core change**) | LH-011, LH-026 |
| `js/apps/admin-ui` shared routes and nav (**core change**) | LH-003 |
| `js/apps/admin-ui/src/lockhead/<area>` | LH-024 `users`, LH-025 `groups`, LH-029 `user-detail`, LH-030 `offboarding`, LH-031 `clients`, LH-032 `service-accounts`, LH-033 `policy`, LH-034 `events`, LH-036 `idp` |
| `js/apps/account-ui` | LH-035, LH-038 |

Every Lockhead server module registers at least one SPI or provider whose id starts with `lockhead`; the admin console uses this to decide whether to show the Lockhead area (LH-003).
