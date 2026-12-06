# Lockhead requirements wiki: schema and rules

This wiki condenses the customer SRS and task list in `lockhead/sources/` into small English pages for implementation sessions.
Read `README.md` (the index) first, then only the pages a task card links.

## Layers

* `lockhead/sources/` holds the raw sources (Vietnamese); they are immutable: never edit, rename or reformat them.
* `lockhead/wiki/` is maintained by agents and states requirements and decisions, never code structure.
* `decisions.md` overrides the SRS wherever they conflict. `open-issues.md` lists contradictions not yet resolved.

## Page types

| Type | Location | Content |
|---|---|---|
| Index | `README.md` | One line per page with a one-sentence summary; under ~150 lines. |
| Log | `log.md` | Append-only history of wiki changes. |
| Decision | `decisions.md`, `open-issues.md` | Authoritative decisions, working assumptions, open questions. |
| Feature | `features/Fnn-<slug>.md` | One function SSO-Fnn: requirements, screens, flows, tests, build area. |
| Screen group | `screens/<slug>.md` | One SRS §6.4.x group: per screen fields, actions, rules, states. |
| Cross-cutting | `<slug>.md` | Realm, tokens/API/events, data model, NFR, security, testing, notifications, naming, glossary. |
| Backlog | `backlog.md`, `ops.md`, `tasks/LH-NNN.md` | Implementation cards in waves; infra and people work in `ops.md`. |

## Templates

Feature page sections: summary, requirements table (`Id | Requirement | MoSCoW | MH`), flows, acceptance and TC ids, build area, related pages.
Screen entry: `### SSO-MH-NN Title`, then one-line entry, fields, actions, rules, next screen.
Task card sections: header line (wave, size, start directory, dependencies, traces), goal, scope in and out, read first, acceptance criteria, notes.

## Rules

* Keep every page under ~1,000 words and every task card under ~1,200 words; split a page before it grows past that.
* Write in English, with each sentence on its own line (repository Markdown rule).
* Keep SRS identifiers unchanged: `SSO-Fnn`, `FR-SSO-xx.yy`, `SSO-MH-NN`, `SSO-LU-NN`, `NFR-SSO-nn`, `SEC-SSO-nn`, `TC-SSO-nn`, `QĐ-SSO-nn`, `T-xxx`.
* Cite the source for every requirement, for example `SRS §4.2`.
* Use Lockhead names from `naming.md`; customer names (MRC, Miracle, miraclegroup.vn) may appear only as examples, never as something the product depends on.
* Reference code only at module or directory level, for example `js/apps/admin-ui`, `lockhead/events`, `services/`; no class names, file maps or code indexes (the repository forbids code indexes).
* Mark anything that needs a change to Keycloak core as **core change** so upstream merges stay feasible.
* Requirements dropped by the scope cut are not copied; list them once under "Dropped" on the relevant page.

## Updating a page

1. Read the page and `decisions.md`.
2. Edit the smallest section that changes; keep identifiers and citations.
3. If a decision changes, update `decisions.md` first, then every page that the decision affects (search the wiki for the identifiers).
4. Update the summary line in `README.md` if the page purpose changed.
5. Append a log entry.

## Log entry format

```
## [YYYY-MM-DD] ingest|update|lint | <what changed>
```

`ingest` adds content from a source, `update` changes existing content, `lint` checks size, links and identifiers without changing meaning.
