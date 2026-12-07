@AGENTS.md

# Claude in this repository

Lockhead SSO is a fork of Keycloak.
Keep this file short: only pointers and dangerous pitfalls.
Module-specific rules go in the `CLAUDE.md` of that module; team setup and its rationale are in [.claude/README.md](.claude/README.md).

* Start Claude in the module you work on (for example `cd services && claude`); parent `CLAUDE.md` files are still loaded.
* Never run the whole build or test suite: it takes hours. Build and test only the module you changed, as its `CLAUDE.md` describes.
* Use `./mvnw` from the repository root, not `mvn`. Add `-Dskip.npm` when no JavaScript changed.
* Only JDK 21 or 25 are supported; set `JAVA_HOME` if `java -version` shows another version.
* Lockhead requirements and task cards: read `lockhead/wiki/README.md` first.
* When a brief delegates code to codev, run `codev run -m viettel/glm-5.3 --variant high --auto --dir <worktree> --title <card>-<step> "<instructions>"`.
  `--auto` is required and approved by the project owner (hieuhk): without it codev waits for a permission prompt nobody can answer and hangs.
  Claude reviews codev's diff and owns commits, pushes and PRs.
* Before changing an unfamiliar subsystem, map it with the read-only `subsystem-mapper` agent, then edit.
* Look up classes and methods with LSP (definition, references) rather than grep when the name is common.
* Do not build or commit a codebase index or code map: grep and read the current code instead.
* Never edit a released Liquibase changeset; see the `kc-database-changelog` skill.
* `target/`, `node_modules/`, `dist/` and generated sources are blocked in `.claude/settings.json`: change the source, then rebuild.
