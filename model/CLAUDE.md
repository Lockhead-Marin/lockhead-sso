# model

Storage layers: `jpa` (relational database and Liquibase changelogs), `infinispan` (caches and sessions), `storage*`.

Scoped build and test, run from the repository root:

```bash
./mvnw -pl model/jpa -am -DskipTests -Dskip.npm install
./mvnw -pl model/jpa test -Dskip.npm -Dtest=ClassName
```

* Liquibase changelogs are in `model/jpa/src/main/resources/META-INF/`; the `kc-database-changelog` skill loads when you touch them.
* A schema change must work both for automatic migration and for `migration-strategy=manual`; see `docs/updating-database-schema.md`.
* Never change the ID, author, file or changes of a released changeset: its checksum would break existing databases.
