# lockhead

Lockhead SSO server modules, one per directory; requirements and task cards: read [wiki/README.md](wiki/README.md) first.
`realm-config/`, `wiki/` and `sources/` are not Maven modules.

Build and test one module, from the repository root (`-am` also builds the Keycloak modules it needs; the first run takes a while):

```bash
./mvnw -pl lockhead/<module> -am -DskipTests -Dskip.npm install
./mvnw -pl lockhead/<module> test -Dskip.npm -Dtest=ClassName
./mvnw -Pspotless -pl lockhead/<module> spotless:apply
```

* `./mvnw -pl lockhead -am` builds only the parent pom; list the modules you need with `-pl`.
* Declare Keycloak artifacts with scope `provided`: the server already has them, and the bundle would otherwise drag them into the distribution again.
* A module joins the server through `server-bundle/pom.xml` (LH-001 has listed every module already); do not edit `quarkus/` for that.
* Admin REST: subclass `LockheadAdminResourceProviderFactory` in `common`, id `lockhead-<module>` (`lockhead` itself is the smoke endpoint `GET /admin/realms/{realm}/lockhead/ping`), register it in `META-INF/services`, add an empty `META-INF/beans.xml`, and check roles in every endpoint.
* Admin actions with a reason: `AdminAction`; emails by template id: `LockheadEmails`; role names: `LockheadRoles`.
* Own tables: a `JpaEntityProviderFactory` with id `lh-<module>` (not `lockhead-<module>`: Keycloak names the changelog table after the first 10 characters of the id), entities in a `beans.xml` jar, changelog under `META-INF/`; see `events`.
* Java packages are `org.keycloak.lockhead.<module>`, so the server does not warn about internal SPIs.
* After changing a provider, rebuild `quarkus/dist` (or re-run `kc.sh build`) before testing: providers and themes are discovered at build time.
