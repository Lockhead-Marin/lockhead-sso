# tests

Integration tests on the new test framework (`test-framework/`); every new test goes here, not in `testsuite/`.
How to write and run them: `test-framework/docs/` (start with `GETTING_STARTED.md` and `RUNNING_TESTS.md`).

Run one test class, from the repository root:

```bash
KC_TEST_SERVER=embedded ./mvnw -pl tests/base test -Dskip.npm -Dtest=ClassName
```

* The default server mode, `distribution`, needs a fresh zip in `quarkus/dist/target`; `embedded` does not.
* Ports 8080, 8443 and 9001 must be free.
* Use `org.hamcrest.MatcherAssert.assertThat`; do not add mocks.
