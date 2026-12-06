---
name: module-check
description: Build, test and lint only the module that changed in Lockhead SSO, instead of the whole repository. Use after editing code, before saying a change works, or when asked to "run the tests" or "check formatting" for a change.
---

# Scoped module check

Never run the whole build or test suite: it takes hours and floods the context.

1. Find the changed modules: `git status --porcelain` and `git diff --name-only HEAD`, then for each file the nearest directory with a `pom.xml` (Java) or a `package.json` under `js/` (JavaScript).
2. Read that module's `CLAUDE.md` if it has one: its commands win over the defaults below.
3. Java, from the repository root, once per module:
   - Build it and what it depends on: `./mvnw -pl <module> -am -DskipTests -Dskip.npm install`
   - Run only the tests for the classes you changed: `./mvnw -pl <module> test -Dskip.npm -Dtest=<TestClass>`; behavioral tests live in `tests/` (see `tests/CLAUDE.md`).
   - Format only that module: `./mvnw -Pspotless -pl <module> spotless:apply`
4. JavaScript, from `js/`: `pnpm --filter <package-name> run lint` and `pnpm --filter <package-name> run test`.
5. Report each command with pass or fail; on failure quote only the failing test or the first error, not the whole log.

If no test covers the change, say so instead of running unrelated tests.
