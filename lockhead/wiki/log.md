# Wiki log

Append-only.
Newest entry last.

## [2026-12-06] ingest | Initial wiki and backlog from `MRC_SRS_SSO_v1.0.md` and `MRC_SSO_Danh-sach-task.md`, applying decisions LH-D01 to LH-D05

## [2026-12-06] lint | Split module ownership out of `backlog.md` into `modules.md` to keep pages under 1,000 words; one sentence per line fixes

## [2026-12-06] update | Owner decisions: OI-10 closed as LH-D06 (coarse roles, single `iam.approver`, `iam.helpdesk`), OI-09 closed as LH-D07 (no secret hashing now, show once, recommend `private_key_jwt`); dropped `lh_cs_` naming row

## [2026-12-06] update | LH-001 as built: `lockhead/server-bundle` added to module ownership, admin API path convention `lockhead-<module>`, email template id to file and subject key convention, LH-001 build command note, new OI-21 (`lockhead-phr` not enforced by the common admin helper)

## [2026-12-06] update | Added card LH-044 (`lockhead-phr` check in `lockhead/common`, wave 2) for OI-21; `modules.md` lets LH-044 edit `lockhead/common`

## [2026-12-06] update | LH-002: A06 import mechanism (keycloak-config-cli), OI-22 PKCE error redirect vs error page, LH-002 acceptance wording, development host and realm, refresh token limits follow the SSO session

## [2026-12-06] update | OI-22 closed as LH-D08 (keep Keycloak's OAuth error redirect to the exact registered URI, no core change); README index line for LH-044

## [2026-12-06] update | LH-003: recorded how the admin console detects Lockhead access (admin signed in to the managed realm, `lockhead`-prefixed provider id), the `lockhead.` message key prefix, and that `km` is not yet an admin theme locale

## [2026-12-06] update | LH-011: realm opt-in settings for back-channel logout retry, refresh-reuse revocation and the `lockhead-session-revocation` listener in `features/F05-sessions-global-logout.md`; OI-18 notes in-memory retries; refresh-reuse event details in `tokens-api-events.md`

## [2026-12-07] update | Added progress.md (per-card checklist ticked by the implementing session in its own PR) and the project Stop hook `.claude/hooks/progress-reminder.sh` that reminds code branches to tick it

## [2026-12-07] update | LH-004: `lockhead` login theme (`keycloak.v3` parent, two-column layout, env brand tokens, `vi`/`en`/`km` bundles, parameter-preserving language switcher) and email theme with all 13 templates in `lockhead/themes`; ticked LH-004 in progress.md

## [2026-12-07] update | LH-005 as built: browser and post-broker flows in `realm-design.md` (minimum `lockhead-mfa`, group raises to `lockhead-phr`, step-up), new OI-23 (`hwk` vs `swk`), email OTP placement for LH-015, AMR client scope hand-over to LH-013, post-broker flow alias for LH-036, `lockhead/tests` holds module integration tests

## [2026-12-07] update | LH-006: password-policy module built (not-name and breached-password providers, session-gated live check endpoint), list sources and licences documented in its README, LH-006 row ticked

## [2026-12-07] update | LH-007 as built: F12 implementation notes (columns, secret filter, async write, GeoIP option, device cookie `LOCKHEAD_DEVICE`, admin API paths, auditors may export per the role matrix, only admins see failure reasons), `data-model.md` event columns, `ops.md` GeoIP option, JPA entity provider ids must differ in their first 10 characters

## [2026-12-07] update | LH-008: `consultant` account type in `data-model.md` and the realm user profile, lifecycle state and realm attributes, F06 implementation notes (workflows evaluated and not used, activation email fallback until LH-004), new OI-24 (admin-events search rejects Lockhead resource types)

## [2026-12-07] update | LH-009 implemented in lockhead/governance: approval lifecycle, kinds SPI, environment gate, admin API, native admin guard; README documents the module

## [2026-12-07] update | LH-010 as built: `lockhead/clients` governance rules (strict URI validation, PKCE S256 defaults, one-time secrets, suspend with session revocation, 15-minute back-channel probes) documented in the module README; TC-SSO-16 covered by plain-JUnit Proxy-fake tests

## [2026-12-07] update | LH-012 as built: `lockhead/tests` harness (realm from realm-config, synthetic directory, sample BFF apps with PKCE S256 and back-channel logout, JWKS cache, event and mail helpers), TC naming `TC_SSO_NN_*` in its README, TC-SSO-04 automated

## [2026-12-07] update | LH-013: defined Lockhead client scopes (`lockhead.profile`, `lockhead.org`, `lockhead.groups`), sanitised default OIDC scopes without `phone` or `birthdate`, and configured `ES256`/`RS256` signing keys with rotation metadata in `lockhead/realm-config/tokens/`

## [2026-12-07] update | LH-014: unit tests for TC-SSO-13 (org move rule membership), membership expiry job, referenced functional group delete refusal, org unit dissolve/delete rules and lifecycle hooks; module README describes the group service, rules and testing approach
