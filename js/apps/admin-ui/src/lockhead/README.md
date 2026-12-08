# Lockhead admin area

Lockhead admin pages (task card LH-003, decision LH-D04).
Requirements are in `lockhead/wiki/`; the screen rules are in `lockhead/wiki/screens/common-rules.md`.

## Layout

| Path | Content |
|---|---|
| `registry.ts` | Discovers every `<section>/section.tsx`, sorts sections, builds navigation groups and link paths. |
| `routes.tsx` | Turns sections into admin console routes below `/:realm/lockhead/`, each wrapped in `LockheadGuard`. |
| `LockheadNav.tsx` | Navigation groups Identity, Applications, Security. |
| `shared/` | Code every section may use (see below). |
| `<section>/` | One directory per section, owned by one task card. |

The only core change is one import in `src/routes.tsx`, one in `src/PageNav.tsx` and one in `src/index.css`, all marked `Lockhead:`.
Do not edit those files, `registry.ts`, `routes.tsx` or `LockheadNav.tsx` to add a page.

## Adding or building a page

Work only inside your section directory, for example `src/lockhead/users/`.

1. `section.tsx` default-exports a `LockheadSection` (`shared/types.ts`): `id` (the directory name), `group`, `order`, `titleKey`, `roles` and `routes`, plus `navPath` if the page has a navigation entry.
   The registry finds it by file name, so a new section needs no registration anywhere else.
2. Route paths are relative to `/:realm/lockhead/`, for example `users` or `users/:userId`.
   Add more routes (detail pages, tabs) to the same `routes` array.
   Load page components with `lazy()`.
3. Link with `toLockhead(realm, "users")` from `registry.ts`.
4. Put the section's own components, hooks and API calls in the section directory.
   Move code to `shared/` only when a second section needs it; that change belongs to the card that needs it.

The existing sections are `users`, `user-detail`, `offboarding`, `groups`, `clients`, `service-accounts`, `policy`, `idp` and `events`.
Each one currently renders `PlaceholderPage`; the card that builds it replaces the page file.

## Access

The area is shown only when both hold:

* the server runs a Lockhead module: server info lists an SPI or provider whose id starts with `lockhead`;
* the admin signed in to the selected realm and their token holds at least one of `iam.admin`, `iam.auditor`, `iam.helpdesk`, `iam.approver` (realm roles, LH-D06).

An admin signed in to `master` never sees the area of another realm, because the `iam.*` roles belong to the managed realm.
Each section lists the roles that see it; `LockheadGuard` enforces them on the route and the navigation hides the rest.
Use `useLockheadAccess().hasRole(...)` to hide actions inside a page.
The server must still check every request: the UI only hides what the admin cannot use.

## Shared code

| Export | Use |
|---|---|
| `lockheadFetch(adminClient, module, path, { method, query, body })` (`shared/api.ts`) | Call `/admin/realms/<realm>/lockhead-<module>/<path>` (the module's admin resource, LH-001) with the admin token; caps `max` at 100; throws `NetworkError` with the Problem Details body. |
| `useLockheadAccess()`, `LockheadGuard` | Role checks. |
| `ReasonDialog` | Confirmation with a mandatory reason for destructive or other-user actions (common rule 2). |
| `OneTimeSecret` | Show a secret once with a copy button (common rule 3, LH-D07); keep the value only in the showing component's state. |
| `StatCardRow` | Summary numbers above a list, formatted for the user's locale; `tone` (`default`, `success`, `danger`, `warning`) colors the KPI and `captionKey` adds a caption. |
| `PlaceholderPage` | Stand-in page until a section is built. |

Reuse the console's existing components (`KeycloakDataTable`, `ViewHeader`, toolbars, `useConfirmDialog`) for everything else.

## Theme

The Liquid Glass look lives in `shared/lockhead-liquid-glass.css`; `src/index.css` imports it.
It themes each PatternFly component by setting that component's own `--pf-v5-c-*` variables on its root class, with colours from the `--lh-*` tokens at the top of the file.
The card look sits only on top-level page sections (`.pf-v5-c-page__main > .pf-v5-c-page__main-section`), so tables and forms inside modals and wizards never get a second card.
Do not add hook classes to Keycloak components or select their inner elements (`pf-v5-c-*__*`); if PatternFly has no variable for something, add a commented exception to the list at the top of the stylesheet.
Every console screen and every Lockhead section inherits it; never replace components with raw markup.
`StatCardRow` adds the `lh-stat-card` classes for the KPI tones.

## Messages

All text goes in message bundles (common rule 6), with keys prefixed `lockhead.`; section keys use `lockhead.<section>.`.
Add the English text to `maven-resources/theme/keycloak.v2/admin/messages/messages_en.properties` first, in the block marked `Lockhead:`.
Add the same keys to `messages_vi.properties` and `messages_km.properties` in `maven-resources-community/`; Lockhead keys are maintained by hand, not by Weblate.
`messages_km.properties` holds English text until a Khmer translation is supplied.
