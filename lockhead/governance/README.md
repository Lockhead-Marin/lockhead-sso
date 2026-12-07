# lockhead/governance

Owned by LH-009, LH-020 (see [backlog](../wiki/backlog.md)).

Two-person approval framework: gated changes are stored as `LOCKHEAD_APPROVAL_REQUEST` rows (own Liquibase changelog) and applied only after a different person approves them.
Lifecycle `pending -> approved -> applied`, or `rejected`, or `expired` after 72 hours; the approver must differ from the requester; the diff is re-validated at apply time.
Kinds `client_create`, `client_update`, `policy_change`, `mfa_reset_privileged`, `idp_create` ship default handlers, and other modules register their own kind via the `ApprovalKindHandler` SPI.
The environment gate marks a realm or client as production through the `lockhead.environment` (or `environment`) attribute, which is when approval is required.
`NativeAdminApprovalGuard` refuses direct native-admin changes of production-gated clients, identity providers, and realm policy outside an approval apply and marks the transaction rollback-only.
Requirements and implementation notes: [F08](../wiki/features/F08-client-registration.md), [F10](../wiki/features/F10-password-mfa-lockout-policy.md); table fields: [data-model](../wiki/data-model.md).

Admin API at `/admin/realms/{realm}/lockhead-governance`: `POST approvals`, `GET approvals`, `GET approvals/count`, `GET approvals/{id}`, `POST approvals/{id}/approve`, `POST approvals/{id}/reject`.
Submit is `iam.admin`/`iam.approver`; read adds `iam.auditor`; decisions are `iam.approver` only.
Decisions and submissions with a reason are recorded as `LOCKHEAD_APPROVAL` admin events, and the `lockhead-approval-request` email goes to the requester and, on submit, to every `iam.approver`.
