# lockhead/events

Owned by LH-007, LH-023 (see [backlog](../wiki/backlog.md)).

Event listener `lockhead-events`, table `LOCKHEAD_AUTH_EVENT` (changelog `META-INF/lockhead-events-changelog.xml`), GeoIP enrichment, and the admin search and export API at `/admin/realms/{realm}/lockhead-events/events`.
Behaviour, options and roles: [F12 implementation notes](../wiki/features/F12-login-events-alerts.md#implementation-notes-lh-007).
Other modules read events with `EventSearch`.

Tests build a tiny MaxMind DB file at run time (`MmdbFixture`), so no GeoIP download is needed.
