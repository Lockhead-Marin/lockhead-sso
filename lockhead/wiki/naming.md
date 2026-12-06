# Naming map: MRC to Lockhead

Decision LH-D01: product components use `lockhead-*` names.
Customer deployment data (domain, realm name, people, example accounts) may stay as examples, but nothing in the product depends on a customer name.

## Product components

| SRS name | Lockhead name | Notes |
|---|---|---|
| Realm `mrc` | Example realm `lockhead` | Realm name is deployment data; nothing may hard-code it. |
| Realms `mrc-dev`, `mrc-staging` | `lockhead-dev`, `lockhead-staging` | Examples only. |
| Theme `mrc` (login, account, email) | Theme `lockhead` | Login and email themes in `lockhead/themes`; account screens extend `js/apps/account-ui`. |
| Flow `browser-mrc` | `browser-lockhead` | |
| ACR `mrc-pwd`, `mrc-mfa`, `mrc-phr` | `lockhead-pwd`, `lockhead-mfa`, `lockhead-phr` | |
| Client scopes `mrc.profile`, `mrc.org`, `mrc.groups` | `lockhead.profile`, `lockhead.org`, `lockhead.groups` | |
| Required action `mrc-select-mfa` | `lockhead-select-mfa` | |
| Required action `mrc-recovery-codes` | `lockhead-recovery-codes` | May wrap the built-in recovery codes action. |
| SPI `mrc-events` | `lockhead-events` | Module `lockhead/events`. |
| SPI `mrc-mfa` | `lockhead/authenticators` | Covers select-MFA, recovery codes, conditions. |
| SPI `legacy-crm` | Dropped | LH-D03. |
| Library `mrc-oidc` | Dropped | LH-D03; `testing.md` uses a sample app instead. |
| Service `iam-sync` | Server modules under `lockhead/` | LH-D04. |
| App `iam-console` | Extensions of `js/apps/admin-ui` | LH-D04. |
| Keycloakify | Not used | LH-D04; native Keycloak themes. |
| Repository `mrc-iam` | This repository | |
| Schema `iam` (`iam.auth_event` and others) | Server tables prefixed `LOCKHEAD_` | See `data-model.md`. |
| Event type prefix `vn.mrc.iam.` | `lockhead.iam.` | CloudEvents `type`. |
| Header `X-MRC-Signature`, `X-MRC-Event-Id` | `X-Lockhead-Signature`, `X-Lockhead-Event-Id` | |
| Client secret prefix `mrc_cs_` | `lh_cs_` | Only if custom secret generation is kept (see OI-09). |
| Group names `grp-passkey-required`, `grp-ctv-ngoai`, `grp-it-admin` (screens) | `/func/passkey-required`, `/func/contractors`, `/func/it-admin` | SRS §3.3 path form wins. |

## Kept unchanged

Realm roles `staff`, `contractor`, `iam.admin`, `iam.approver`, `iam.auditor` (plus `iam.helpdesk`, see OI-10).
Group roots `/org/...` and `/func/...`.
Privileged account prefix `adm-`.
User attributes in `data-model.md`.

## Example deployment values (not product names)

| Value | Example |
|---|---|
| Login host and WebAuthn RP ID | `sso.miraclegroup.vn` (SRS); product reads it from configuration. |
| Allowed company email domains | `miraclegroup.vn`; a realm setting list. |
| Contractor username pattern | `ctv.<name><initials>`; configurable. |
| Example people | Lê Thu Hà (admin), Trần Bảo Ngọc (accountant), Vũ Hoàng Nam (staff). |
