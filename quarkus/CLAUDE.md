# quarkus

The server distribution: runtime, deployment, config, CLI and the `dist` zip.
Details are in `quarkus/README.md`.

Scoped build, run from the repository root:

```bash
./mvnw -pl quarkus/deployment,quarkus/dist -am -DskipTests -Dskip.npm install
```

Run one distribution test:

```bash
./mvnw -pl quarkus/tests/integration test -Dskip.npm -Dtest=ClassName
```

* Tests in `quarkus/tests` run against the zip in `quarkus/dist/target`: rebuild it after changing server code.
* Help-output tests compare approved files; regenerate them only on purpose with `KEYCLOAK_REPLACE_EXPECTED=true`.
* A new server option also needs documentation; see `docs/updating-server-config.md`.
