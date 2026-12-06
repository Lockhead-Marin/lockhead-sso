# SSO-F13 Token issuance and JWKS

Source: SRS §4.13.

## Requirements

| Id | Requirement | MoSCoW | MH |
|---|---|---|---|
| FR-SSO-13.01 | Access token: JWT, ES256 (RS256 for RSA-only clients, OI-08), 5 min, with `iss`, `sub`, `aud`, `exp`, `iat`, `jti`, `azp`, `acr`, `amr`, `sid`, `employee_id`, `org_unit_code`, `groups`. | M | MH-28 |
| FR-SSO-13.02 | Publish JWKS at `/realms/<realm>/protocol/openid-connect/certs`. The client-library caching part (`mrc-oidc`) is dropped (LH-D03); the sample app shows 10-minute caching with reload on unknown `kid`. | M | MH-29 |
| FR-SSO-13.03 | Rotate signing keys every 90 days, publish 24 h before use, keep the old key 24 h after; emergency rotation procedure on suspected leak. | M | — |
| FR-SSO-13.04 | Introspection and revocation for confidential clients. | M | — |
| FR-SSO-13.05 | Token exchange for service-to-service calls on behalf of a user. | C | — |
| FR-SSO-13.06 | No phone, birth date, salary or fine-grained permissions in tokens. | M | — |

## Acceptance

TC-SSO-01 (`acr` claim), TC-SSO-24 (step-up).

## Build area

* Client scopes, mappers, key providers: `lockhead/realm-config/tokens` (LH-013).
* Scheduled rotation automation: `lockhead/keys` (LH-040); emergency rotation is a runbook (`ops.md`).
* Token exchange is built into Keycloak; enable per client when needed (C, no card).

## Related

`tokens-api-events.md`, `realm-design.md`.
