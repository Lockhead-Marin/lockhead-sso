# Screens §6.4.7 Policy, external IdP and login events

Source: SRS §6.4.7.
Built in `js/apps/admin-ui/src/lockhead/policy`, `.../idp`, `.../events`; backend `lockhead/governance`, `lockhead/idp`, `lockhead/events`, `lockhead/login-alerts`.

### SSO-MH-31 Password, MFA and lockout policy
Entry: Security › Security policy.
Fields: password group (min length 12; composition per OI-02; breached list; no identifiers; history 5; no periodic expiry; temporary password 72 h; reset link 15 min single use; 3 requests/h); MFA table per group (group → required method → additional allowed methods; passkey group locked to passkey or FIDO2); MFA enrolment for new accounts (first login, fixed); skip MFA on remembered device (not allowed); MFA after IdP login (always); lockout group (5 failures, 15 min, counter reset on success or after 12 h, 3 temporary locks in 24 h → lock until IT unlocks, applies to OTP and unknown identifiers); session group (30 min idle, 10 h max, mobile per OI-11); policy version card (current version and effective date, draft state).
Actions: save draft; submit for approval (to an approver other than the proposer; effective immediately or on a date); version history with diff, proposer, approver.
Rules: proposer cannot approve; every change audited; MFA cannot be disabled for any group; passkey group cannot drop below passkey; stronger password rules apply at next change unless the approver chooses "force change".

### SSO-MH-32 External IdP (Google Workspace)
Entry: Security › External IdPs › Google Workspace card.
Fields: IdP cards (Google Workspace, Microsoft 365 / Entra ID, add provider; linked accounts, state); alias (immutable) and "show on login page" toggle; client id and secret (secret in vault storage, rotation date); allowed domains (`hd`, required); first login (link existing users only, fixed); attribute sync (never overwrite managed attributes); MFA after IdP login (always Lockhead policy); mapping table (email = match key; `email_verified` must be true; `hd` must match; `sub` stored as federated id; names not mapped; picture only if the user has none); test results.
Actions: test connection (discovery, JWKS, one sample login, personal Gmail must be rejected); save (requires `hd`, applies immediately, logged); Microsoft 365 (tenant id, `tid` check); add provider (OIDC or SAML form; needs second approver).
Rules: only verified emails in allowed domains; never create users; IdP data never overwrites managed attributes; passkey group still needs a passkey after IdP login.

### SSO-MH-33 Login events and alerts
Entry: Security › Login events, or from an alert email.
Fields: 4 stat cards (successful logins, failures incl. unknown identifiers, currently locked, open alerts); filters (user or IP, event type, app, risk, time range; default today); events table (time, user (unknown identifiers greyed), app, event with detail, IP and location, result, risk; newest first); alert detail panel (alert id, rule, timeline, IP and ASN, device, assessment, recommendation); alert state (open, actioned, safe).
Actions: lock & force logout (MH-23 prefilled); mark safe (note required; IP and device recorded to reduce duplicates); CSV export (logged); configure alert rules (enable, thresholds: impossible travel, MFA failures, new country, admin off-hours).
Rules: only admins see detailed failure reasons; searchable 13 months; never stores passwords or OTPs; high alerts emailed immediately and escalated after 30 min unhandled (email, OI-16).
Dropped: "Create incident (SYS-08)" and Zalo or in-app channels.
