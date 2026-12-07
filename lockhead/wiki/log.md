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
