# lockhead/tests

Owned by LH-012, LH-042, LH-043 (see [backlog](../wiki/backlog.md)).

Integration tests of Lockhead server modules live here, one package per module, because the server bundles those modules and they cannot depend on the test framework themselves.
Realms are built from the files in `lockhead/realm-config` (system property `lockhead.realmConfig`).
They run on an embedded server and need Chrome for virtual WebAuthn authenticators; ports 8080, 8443 and 9001 must be free:

```bash
./mvnw -pl lockhead/tests test -Dskip.npm -Dtest=BrowserLockheadFlowTest
```
