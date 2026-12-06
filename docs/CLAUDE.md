# docs

Developer docs (`*.md` here), the server guides (`guides/`) and the release notes and upgrade guide (`documentation/`).

* AsciiDoc and Markdown: put each sentence on its own line.
* Release notes and upgrade-guide entries: use the `/kc-update-release-notes` skill.
* `guides/high-availability/examples/generated/` is generated; change its sources instead.
* Docs are outside the default build; build them with `./mvnw -pl docs/documentation -am -Pdocs -DskipTests -Dskip.npm install` only when you changed them.
