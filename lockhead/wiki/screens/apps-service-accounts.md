# Screens §6.4.6 Connected apps and service accounts

Source: SRS §6.4.6.
Built in `js/apps/admin-ui/src/lockhead/clients` and `.../service-accounts`; backend `lockhead/clients`, `lockhead/governance`.

### SSO-MH-27 Register app, step 1/3: information
Entry: Applications › Connected apps › "+ Register app (OIDC)"; role `iam.admin`.
Fields: display name (3–60, shown on login page); client id (lowercase, digits, hyphen, 3–40, unique, immutable, live check); app type (server-side web = confidential, SPA or mobile = public with PKCE, machine-to-machine → MH-30); environment (development, UAT, production; production needs `iam.approver` approval, LH-D06); home URL (HTTPS on an allowed domain); business owner and technical contact (active users; receive secret and review reminders); minimum ACR (`lockhead-mfa` or `lockhead-phr`; finance data apps must use `lockhead-phr`); description (≤ 500); automatic pre-checks.
Actions: continue (validate, save draft, MH-28); cancel (confirm, delete draft).
Rules: apps get identity only, not fine-grained permissions; SAML apps use the separate SAML form (MH-34); Implicit and Password grants unsupported.

### SSO-MH-28 Register app, step 2/3: redirect URIs, scopes, flows
Fields: redirect URIs (≥ 1, exact match, HTTPS only, `http://localhost` only in development, no wildcard, fragment or IP); post-logout redirect URI (same rules); web origins (origin only); back-channel logout URL (required for server-side web); flows (Authorization Code + PKCE S256 locked on; rotating refresh tokens on; Implicit and ROPC forbidden; client credentials only via MH-30); scopes (`openid` required, `profile`, `email`, `lockhead.org`; `offline_access` needs approval); token lifetimes (access 5 min, max 15; refresh 30 min idle, 10 h max); client authentication (`client_secret_basic` or `private_key_jwt`, recommended); ID token preview.
Actions: create (enabled only without errors) → create client, secret for `client_secret_basic`, MH-29; add or remove URI rows (validated on blur); back keeps input.
Rules: Code + PKCE is the only user flow; exact redirect matching; tokens carry no fine-grained roles; signing per OI-08.

### SSO-MH-29 Register app, step 3/3: secret shown once
Fields: result (name, time, creator, state); client id with copy; client secret with copy (≥ 256 bit random; shown only here, never redisplayed (LH-D07)); secret expiry (180 days, reminder 14 days before); red one-time warning; mandatory "I stored the secret in a vault" checkbox; OIDC endpoints (issuer, discovery, authorization, token, JWKS); next steps (configure app, test in UAT, request production).
Actions: copy (logged without value); download `.env` (issuer, client id, redirect URIs, no secret); finish → hide secret (last 4 chars kept for identification), go to app detail; leaving before confirming warns.
Rules: lost secret → generate a new one, old one revoked; never send secrets by email or chat; production clients active only after approval; UAT clients may not use production redirect URIs.

### SSO-MH-30 Service accounts and secret rotation
Entry: Applications › Service accounts, or from a secret-expiry email.
Fields: table (name and purpose, owner, auth method, secret or key expiry highlighted at ≤ 14 days, last used, state); detail panel (business and technical owners, token lifetime, allowed IP ranges, usage); secret history (number, created, expires, state); rotate dialog: mode (overlap default, or revoke old now), overlap (1, 24 or 72 h, shows exact end), new expiry (90 or 180 days), change ticket (optional), reason (≥ 10).
Actions: rotate → new secret shown once (as MH-29), old one valid until overlap ends then revoked, owners notified; revoke now → old secret invalid immediately, tokens expire within 5 min, raise an alert if a leak is suspected; "+ Create service account" (name `svc-…`, purpose, human owner, auth method, IP ranges).
Rules: every service account has an active human owner; owner leaving → transfer queue to the owner's manager (MH-24); no UI login, no refresh token, access token ≤ 5 min, only from declared IP ranges; expired secrets auto-disabled.
