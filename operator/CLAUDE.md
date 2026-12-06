# operator

Kubernetes operator; not part of the default build, so it needs the `operator` profile.
Details are in `operator/README.md`.

```bash
./mvnw -Poperator -pl :keycloak-operator -am package -DskipTests -Dskip.npm
```

* Tests need a Kubernetes cluster; do not run them unless one is configured (`-Dtest.operator.*`, see the README).
* CRDs are generated from the Java classes: change the classes, not the generated YAML.
