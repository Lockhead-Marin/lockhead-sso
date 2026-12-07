# Open issues

Contradictions in the SRS and gaps left by the scope cut.
Each card that touches an issue names it; the implementing session picks the proposed default unless the issue is closed differently here.

| Id | Issue | Sources | Proposed default |
|---|---|---|---|
| OI-01 | Recovery code format: 10 characters in groups 5-5 vs 8 digits `0000-0000`. | FR-SSO-02.05; MH-06, MH-12 | Use the built-in Keycloak format if it meets 10 single-use hashed codes; otherwise 10 characters 5-5. |
| OI-02 | Password composition: no composition rules (NIST) vs upper, lower and digit required. | FR-SSO-10.01; MH-08, MH-15, MH-31 | Follow FR-SSO-10.01 (no composition); show composition only as strength hints. |
| OI-03 | Lockout escalation: "repeat within 24 h" vs "3 temporary locks within 24 h" locks until admin unlock. | FR-SSO-10.03; MH-03, MH-31 | 3 temporary locks within 24 h. |
| OI-04 | Lockout key: account plus IP vs the typed identifier string (including unknown identifiers). | FR-SSO-10.03; MH-02 | Count per typed identifier (so unknown names behave the same) and per identifier plus IP; needs **core change** to brute-force protection. |
| OI-05 | Password reset rate limit per IP: 20/h vs 10/h. | FR-SSO-04.06; MH-13 | 20/h per IP, 3/h per account. |
| OI-06 | New-device trigger and memory: first time seen vs unseen 90 days vs location differs from 30-day usual; remember device 30 days vs 90 days. | FR-SSO-01.08; §3.3; MH-07, MH-19 | New if device cookie or fingerprint unseen for 90 days, or country/city differs from the last 30 days; remember 90 days; remembering never skips MFA (MH-31). |
| OI-07 | "Not me" result: revoke sessions and require reset vs also lock the account and raise a high alert. | FR-SSO-12.06; MH-07 | Revoke sessions, require password reset, raise high alert; lock only from the signed email link. |
| OI-08 | Token signing: ES256 preferred vs RS256 stated on MH-28. | FR-SSO-13.01; §3.3; MH-28 | ES256 default, RS256 per client. |
| OI-11 | Session limits: web 30 min idle / 10 h max vs a mobile app with 30-day refresh tokens. | FR-SSO-05.01; MH-19, MH-31 | Web limits as realm defaults; mobile clients use per-client offline settings only if a mobile app is registered. |
| OI-12 | Org claims: `org_unit_code` and `groups` vs `department` and `legal_entity`. | §3.3, §8.2; MH-26 | `org_unit_code`, `groups`; add `legal_entity` only if a deployment needs it. |
| OI-13 | Org tree source: SRS syncs `/org` from HR and makes it read-only; there is no HR source now. | FR-SSO-07.01, 07.02; LH-D03 | Admin-maintained `/org` tree (A02); "read-only" applies to non-admins. |
| OI-14 | Forgot-password page uses Cloudflare Turnstile CAPTCHA, an external service. | MH-13 | Not built by default; rate limits only. A deployment may add a CAPTCHA later. |
| OI-15 | Offboarding preview lists permissions (SYS-02), pending tasks (SYS-06), files (SYS-07) and HR assets, none of which exist. | MH-24, MH-25 | Show only identity impact: account, sessions, tokens, credentials, IdP links, groups, owned service accounts. |
| OI-16 | Alert and escalation channels: Mattermost, Zalo, in-app. | FR-SSO-12.04; MH-33 | Email to the user and to a configurable security mailbox (LH-D03). |
| OI-17 | Outbound events go to Kafka (MH-25) vs outbox plus HMAC webhooks (§2.3, §8.4); no consumer remains. | MH-25; §8.4 | Outbox plus webhooks (A05), late wave. |
| OI-18 | Back-channel logout retries (3 times at 10, 30, 90 s) and the list of apps that acknowledged logout are not Keycloak behaviour. | FR-SSO-05.02, 05.07 | **Core change** in `services/` (LH-011); realm opt-in settings in `features/F05-sessions-global-logout.md`. Retries are in memory per node, not durable across restarts. |
| OI-19 | Removing the last qualifying credential must be blocked server side, but the account REST API is core. | FR-SSO-11.03; MH-18 | **Core change** guard, or a credential validator hook if one exists. |
| OI-20 | Recovery-code login for passkey users opens a "limited session" that can only enrol a passkey; Keycloak has no such session type. | MH-04, MH-06, MH-12 | Implement as a forced passkey-registration required action with no token issued to clients until done. |
| OI-21 | Lockhead admin API needs a `lockhead-phr` session, but the ACR is defined only in LH-005 and LH-013, and `lockhead/common` (owned by LH-001) checks realm roles only. | §8.3; `tokens-api-events.md` | Add an ACR check to the common admin helper once `lockhead-phr` exists: [LH-044](tasks/LH-044.md). |
| OI-23 | `amr` should distinguish `hwk` (hardware key) from `swk` (software or synced key), but Keycloak sets one fixed value per flow execution, and the passkey and security-key executions cannot tell a synced passkey from a hardware one. | FR-SSO-02.09; `tokens-api-events.md` | Issue `hwk` for every WebAuthn login (MH-04 expects `hwk` for passkeys); `swk` only if a later card derives it from the credential (attestation, backup flags). |
| OI-24 | Lockhead admin actions are recorded as admin events with resource types such as `LOCKHEAD_USER`, but the built-in admin-events search rejects any `resourceTypes` filter outside Keycloak's enum. | FR-SSO-12.01; `data-model.md` (admin log); `lockhead/common` | Search the admin log through `lockhead/events` (LH-007 stores admin events too) or by resource path; a **core change** to accept custom types only if that is not enough. |

Closed: OI-09 by LH-D07, OI-10 by LH-D06 and OI-22 by LH-D08 (`decisions.md`).
