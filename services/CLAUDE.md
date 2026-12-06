# services

Core server logic: protocols (OIDC, SAML), authentication flows, admin REST resources.

Scoped build and test, run from the repository root:

```bash
./mvnw -pl services -am -DskipTests -Dskip.npm install
./mvnw -pl services test -Dskip.npm -Dtest=ClassName
```

* Unit tests here are only for isolated classes; behavior is tested with the test framework in `tests/` (see `tests/CLAUDE.md`).
* Do not add a mocking framework; the project does not accept them.
* A change to a public SPI also needs changes in `server-spi` or `server-spi-private`: build those with `-am`.
