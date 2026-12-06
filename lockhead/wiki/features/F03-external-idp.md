# SSO-F03 External identity provider linking

Source: SRS §4.3.
Login with the company Google Workspace or Microsoft 365 (or another OIDC provider such as Zoho).
Built as S and disabled by default; each deployment decides whether to enable it (QĐ-SSO-07 closed for product).

## Requirements

| Id | Requirement | MoSCoW | MH |
|---|---|---|---|
| FR-SSO-03.01 | Configure the IdP by OIDC with keys from discovery; accept only `email_verified = true` and allowed domains (`hd` for Google, `tid` for Microsoft). | S | MH-32 |
| FR-SSO-03.02 | Link only to an existing user with matching email; never create users. | M when enabled | MH-32 |
| FR-SSO-03.03 | After IdP login, Lockhead MFA policy still applies; passkey group still needs a passkey. | M when enabled | — |
| FR-SSO-03.04 | Never overwrite name or org unit from the IdP; profile data comes only from admin-managed attributes (A02). | M when enabled | MH-32 |
| FR-SSO-03.05 | "Test connection" button checks discovery, keys, and a sample login. | S | MH-32 |

## Flows

SSO-LU-13 (policy and IdP setup); see `screens/policy-idp-events.md`.

## Acceptance (§4.3, plus added tests)

* Email outside allowed domains is rejected with guidance.
* A valid Google account links to the right existing user.
* When the IdP is down, password login still works.
* Added (SRS said "add when enabled"): accounting user via IdP must still pass passkey; locked account cannot log in via IdP (MH-03).

## Build area

* Built-in identity providers and first-broker-login flow configured in `lockhead/realm-config/idp`; `tid` check, link-existing-only and no-overwrite logic in `lockhead/idp`; MH-32 extras in `js/apps/admin-ui/src/lockhead/idp` (LH-036).

## Related

`features/F02-multi-factor-authentication.md`, `screens/policy-idp-events.md`.
