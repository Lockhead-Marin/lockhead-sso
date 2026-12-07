# lockhead/groups

Owned by LH-014 (see [backlog](../wiki/backlog.md)).
Admin-maintained org tree (`/org/...`), functional groups (`/func/...`), membership expiry and automatic membership rules.

## What it provides

* `GroupService`: org tree CRUD with depth limit and unique `org_unit_code`, user primary/secondary assignment, functional group CRUD with rules and expiry, and reference checks before delete (FR-SSO-07.01 to 07.05).
* `MembershipRule`: rule attributes (`org_unit_codes`, `job_titles`, `matchMode`) stored on `/func/...` groups and re-evaluated when a user's unit or title changes.
* `GroupExpiryJob`: scheduled removal of expired functional memberships (FR-SSO-07.03).
* `GroupLifecycleHook`/`GroupLifecycleHooks`: `group.changed` and `user.updated` events with a bounded change history for MH-26; LH-039 (`lockhead/outbox`) consumes them.
* `GroupsResource` (`/admin/realms/{realm}/lockhead-groups`): the MH-26 admin API; write endpoints require `iam.admin`.
* `OrgGroupGuardEventListenerProviderFactory`: rolls back native Admin REST edits of `/org` groups by callers without `iam.admin`, so the org tree is maintained through the Lockhead API (FR-SSO-07.02).

## Tests

Unit tests use plain JUnit 5 with the `Fakes` in-memory model built on `java.lang.reflect.Proxy`; no mocking framework is allowed in this repository.
Covered: TC-SSO-13 (org move with rule-derived `/func/passkey-required` membership), expiry with a controllable clock, referenced-group delete refusal (409), dissolve/delete rules for org units, and hook dispatch.

Build and test: `./mvnw -pl lockhead/groups -am -DskipTests -Dskip.npm install`, then `./mvnw -pl lockhead/groups test -Dskip.npm`.
