# Screens §6.4.8 App catalog

Source: SRS §6.4.8 (SSO-MH-34 only).
SSO-MH-35 (CRM migration dashboard) and SSO-MH-36 (migrated-account confirmation) are dropped (LH-D03).
Built in `js/apps/admin-ui/src/lockhead/clients`; backend `lockhead/clients`.

### SSO-MH-34 Connected apps list
Entry: Applications › Connected apps; role `iam.admin`, or `iam.auditor` read-only.
Fields: 4 stat cards refreshed every 60 s (apps per environment, SSO logins today per app, back-channel logout errors in 24 h, client secrets expiring in 30 days); search (name or client id) and filters (environment, type: server web, SPA or mobile, third-party, SAML; state); table, 20 per page (name and client id, type and protocol, environment, minimum ACR, back-channel yes or no, open sessions, state: active, testing, suspended, pending product choice); right detail panel (owners, redirect URIs, back-channel URL with last probe status code, ACR, sessions, secret number and expiry).
Actions: register OIDC app (MH-27); register SAML app (metadata URL or XML; signature and certificate checked before saving); edit (production edits become approval requests); rotate secret (MH-30 dialog); suspend (reason; no new tokens, revoke the client's sessions, admin event).
Rules: only `iam.admin` creates, edits or suspends; auditors never see secrets; production changes need approval by an `iam.approver` other than the requester (LH-D06); back-channel URL probed every 15 min.
Dropped: "parallel login mode" warning and login-mode field (CRM only).
