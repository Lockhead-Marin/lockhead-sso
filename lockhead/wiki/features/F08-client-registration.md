# SSO-F08 Connected application registration

Source: SRS §4.8.

## Requirements

| Id | Requirement | MoSCoW | MH |
|---|---|---|---|
| FR-SSO-08.01 | App list shows type, environment, minimum ACR, back-channel status, session count, state. | M | MH-34 |
| FR-SSO-08.02 | 3-step wizard: general (name, immutable client id, type, environment, business and technical owner, minimum ACR); login settings (redirect URIs, post-logout URI, web origin, back-channel logout URL, scopes, token lifetimes, client auth method); secret shown once. | M | MH-27–29 |
| FR-SSO-08.03 | Reject wildcard redirect URIs and HTTP in production; allow `http://localhost` only in development. | M | MH-28 |
| FR-SSO-08.04 | Secure defaults: Authorization Code + PKCE mandatory, Implicit and Password grants forbidden, rotating refresh tokens, `aud` check. | M | MH-28 |
| FR-SSO-08.05 | Creating or editing a production client takes effect only after approval by an `iam.approver` other than the requester (LH-D06). | M | MH-29, 34 |
| FR-SSO-08.06 | Register SAML 2.0 clients from metadata URL or file. | S | MH-34 |
| FR-SSO-08.07 | Back-channel logout URL health check every 15 min; show the last result. | S | MH-34 |
| FR-SSO-08.08 | Emit `client.created` on creation. | M | — |

Extra rules from screens: home URL must be HTTPS on an allowed domain list; UAT clients may not use production redirect URIs; suspending a client stops new tokens and revokes its sessions; auditors see no secrets.

## Flows

SSO-LU-11.

## Acceptance

TC-SSO-16, 17.

## Build area

* Client attributes, validation (client policies where possible), suspend, health check: `lockhead/clients` (LH-010).
* Approval: `lockhead/governance` (LH-009).
* Screens: `js/apps/admin-ui/src/lockhead/clients` (LH-031).
* Secrets: shown once, never redisplayed; `private_key_jwt` recommended (LH-D07).

## Related

`screens/apps-service-accounts.md`, `screens/app-catalog.md`, `features/F13-tokens-jwks.md`.
