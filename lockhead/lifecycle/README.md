# lockhead/lifecycle

Owned by LH-008, LH-018 (see [backlog](../wiki/backlog.md)).

Admin-side account lifecycle without an HR source: account types and sponsor rules, manual account creation with the activation email, the expiry, sponsor-reminder, sponsor-missing and archive jobs, rehire, and the user list with aggregated status and CSV export.
Requirements and implementation notes: [F06](../wiki/features/F06-user-lifecycle.md); attributes: [data-model](../wiki/data-model.md).

Admin API at `/admin/realms/{realm}/lockhead-lifecycle`: `POST users`, `POST users/{id}/reactivate`, `GET users`, `GET users/stats`, `GET users/export`.
Job interval: `--spi-admin-realm-restapi-extension--lockhead-lifecycle--job-interval=<seconds>` (default 300, 0 turns the jobs off).
