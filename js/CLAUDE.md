# js

Admin UI, Account UI, the admin client and shared UI libraries, in a pnpm workspace.
Coding rules are in `js/CODING_GUIDELINES.md`.

Run from `js/`, scoped to the package you changed:

```bash
pnpm install
pnpm --filter @keycloak/keycloak-admin-ui run lint
pnpm --filter @keycloak/keycloak-admin-ui run test
```

Other packages: `@keycloak/keycloak-account-ui`, `@keycloak/keycloak-admin-client`, `@keycloak/keycloak-ui-shared`, `@keycloak/keycloak-ui-shared-pf6`.

* Use the pnpm version from `packageManager` in `js/package.json`; do not edit `pnpm-lock.yaml` by hand.
* `dist/`, `lib/` and `generated/` are build output: change the source or `openapi.json`, then rebuild.
* English UI messages are in each app's `maven-resources/theme/**/messages/messages_en.properties`; only add English keys, translations come from Weblate.
