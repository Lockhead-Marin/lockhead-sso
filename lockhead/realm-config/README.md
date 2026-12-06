# Lockhead realm configuration

The example realm `lockhead` as code (A06, LH-002).
Every later card that changes realm settings adds files here instead of clicking in the admin console.

## Layout

| Directory | Owner | Content |
|---|---|---|
| `base/` | LH-002 | Realm settings, user profile, roles and groups, client policies |
| `flows/` | LH-005, LH-028 | Authentication flows and required actions |
| `tokens/` | LH-013 | Client scopes, mappers, keys |
| `reset/` | LH-022 | Password reset settings |
| `idp/` | LH-036 | Identity providers |
| `scim/` | LH-041 | SCIM settings |
| `dev/` | LH-002 | Development server, dev-only realm overlay (`dev/realm/`), `verify.sh` |

## Import mechanism

Files are applied with [keycloak-config-cli](https://github.com/adorsys/keycloak-config-cli) through the admin REST API.
It is chosen over the built-in `--import-realm`, which only creates a missing realm and cannot update an existing one or combine several files.

Merge rules:

* Every importable file is named `NN-<name>.yaml`, sits directly in an area directory, and starts with `realm: $(env:LOCKHEAD_REALM:-lockhead)`.
* Files are applied one after another in path order (`/config/*/??-*.yaml`); each file is a partial realm and changes only the keys it contains.
* Each top-level key (for example `roles`, `groups`, `clientPolicies`, `authenticationFlows`) is owned by exactly one file; the file header comment names the keys it owns. Two files setting the same key overwrite each other.
* Exception: `attributes` (realm attributes) is merged, so several files may add different attribute names.
* The importer stores what it created in the realm (remote state) and deletes only resources it created itself that disappeared from the files. Resources made by administrators, such as `/org` sub-groups and registered clients, are kept.
* Re-running with unchanged files changes nothing; `dev/verify.sh` checks this with the cache turned off.

Known quirks of the pinned importer (`6.6.0-26.8.1` against this `999.0.0-SNAPSHOT` server, which logs a compatibility warning):

* `userProfile` is imported only when the realm attribute `userProfileEnabled` is `"true"` (set in `base/10-user-profile.yaml`).
* `clientSessionIdleTimeout` and `clientSessionMaxLifespan` are reset to 0 by every later partial file, so they are left at 0, which means "same as the SSO session".

## Deployment variables

Values in `$(env:NAME)` form are deployment data (LH-D01, QĐ-SSO-03); a missing variable without a default stops the import.

| Variable | Default | Meaning |
|---|---|---|
| `LOCKHEAD_REALM` | `lockhead` | Realm name |
| `LOCKHEAD_WEBAUTHN_RP_ID` | none | WebAuthn RP ID (the login host's registrable domain). Never change it after go-live: every passkey would become invalid. |
| `LOCKHEAD_WEBAUTHN_RP_NAME` | `Lockhead` | Name shown by the authenticator |
| `LOCKHEAD_ALLOW_HTTP_REDIRECT_URIS` | `false` | Allow `http:` redirect URIs; `true` only for development |
| `LOCKHEAD_SMTP_HOST`, `LOCKHEAD_SMTP_FROM` | none | Outgoing mail server and sender |
| `LOCKHEAD_SMTP_PORT`, `_STARTTLS`, `_SSL`, `_AUTH`, `_USER`, `_PASSWORD`, `_FROM_NAME` | `587`, `true`, `false`, `true`, empty, empty, `Lockhead` | Further SMTP settings |

The host name is server configuration (`KC_HOSTNAME`), not realm configuration.
A deployment runs the same importer image with `IMPORT_VARSUBSTITUTION_ENABLED=true` and `IMPORT_FILES_LOCATIONS=/config/*/??-*.yaml`, without `dev/realm/`.

## Development

From `dev/`:

```bash
docker compose up -d
```

* Server: http://localhost:8080 (admin console user `admin` / `admin`); `localhost` is a secure context, so passkeys work over HTTP.
* Mail catcher: http://localhost:8025.
* Re-apply the realm after editing a file: `docker compose run --rm realm-import`.
* Check the LH-002 acceptance criteria on a clean server: `./verify.sh` (recreates the containers).
* The server image is upstream `quay.io/keycloak/keycloak:nightly` until a Lockhead image exists; set `LOCKHEAD_SERVER_IMAGE` to use another.
* `dev/realm/` adds the confidential sample client `lockhead-sample-app` (redirect `https://app.example.test/callback`).

## Not covered by realm settings

* Usernames are case-insensitive because Keycloak stores them in lower case; there is no setting.
* Unique `employee_id`, `expires_at` required for contractors and `sponsor_employee_id` required for manual contractors cannot be expressed in the user profile; lifecycle modules enforce them.
* The breached-password list (`passwordBlacklist`) is added by LH-006 together with its file; Keycloak refuses the policy while the file is missing.
* A missing or `plain` PKCE challenge, or an implicit response type, with an exactly registered redirect URI is answered with an OAuth error redirect to that URI, not an error page (LH-D08).
* `frame-ancestors 'none'` also blocks the OIDC session-status iframe of this realm; Lockhead apps use the back-end pattern and do not need it.
