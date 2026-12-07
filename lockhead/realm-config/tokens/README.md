# Token claims, client scopes and signing keys

Realm configuration for OIDC client scopes, protocol mappers and signing keys (LH-013, FR-SSO-13.01 to FR-SSO-13.04, FR-SSO-13.06, OI-08, OI-12).
Files in this directory follow the `keycloak-config-cli` merge rules in `../README.md`.

## Files and owned keys

| File | Owned top-level keys | Purpose |
|---|---|---|
| `10-client-scopes.yaml` | `clientScopes`, `defaultDefaultClientScopes`, `defaultOptionalClientScopes` | Lockhead and standard OIDC client scopes, protocol mappers and default scope assignments |
| `20-signing-keys.yaml` | `defaultSignatureAlgorithm`, `components` (`org.keycloak.keys.KeyProvider`), `attributes` (merged rotation metadata) | Active `ES256` default signing key, active `RS256` per-client key and rotation metadata for LH-040 |

## Client scopes

* `lockhead.profile` maps `name`, `given_name`, `family_name`, `preferred_username`, `email`, `email_verified`, `locale`, `employee_id`, `org_unit_code`, `job_title` and `account_type`.
* `lockhead.org` maps `org_unit_code` and `org_path` (full group paths).
* `lockhead.groups` maps `groups` (full group paths under `/org` and `/func`) and `roles` (coarse realm roles).
* Built-in `profile` is sanitised so `birthdate` is removed, and the `phone` scope is omitted from default and optional client scopes so `phone`, `birthdate`, `salary` and fine-grained permissions never appear in tokens (FR-SSO-13.06).
* Built-in `acr` includes both `oidc-acr-mapper` (`acr`) and `oidc-amr-mapper` (`amr`) so authentication context and method references are emitted in tokens.
* New clients receive `role_list`, `profile`, `email`, `roles`, `web-origins`, `acr`, `basic`, `lockhead.profile`, `lockhead.org` and `lockhead.groups` as default scopes, with `offline_access` and `microprofile-jwt` as optional scopes.

## Signing keys and endpoints

* The realm `defaultSignatureAlgorithm` is `ES256` (OI-08, FR-SSO-13.01).
* `lockhead-es256` (`ecdsa-generated`, curve `P-256`, priority `200`, `enabled: true`, `active: true`) signs tokens by default and is published at `/realms/<realm>/protocol/openid-connect/certs` (FR-SSO-13.02).
* `rsa-generated` (`rsa-generated`, 2048-bit `RS256`, priority `100`, `enabled: true`, `active: true`) remains active in JWKS so RSA-only clients configured for `RS256` receive `RS256`-signed tokens (OI-08).
* Key rotation metadata (`90` days interval, `24` hours passive pre-publication and `24` hours old-key retention) is recorded on the key providers and in realm attributes for `lockhead/keys` (LH-040, FR-SSO-13.03).
* Token introspection (`/protocol/openid-connect/token/introspect`) and revocation (`/protocol/openid-connect/revoke`) are enabled by default in Keycloak for confidential clients (FR-SSO-13.04).
