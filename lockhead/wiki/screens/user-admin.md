# Screens §6.4.5 User administration and lifecycle

Source: SRS §6.4.5, adapted to admin-managed lifecycle (LH-D03, A02).
Built in `js/apps/admin-ui/src/lockhead/...`; backend `lockhead/lifecycle`, `lockhead/offboarding`, `lockhead/groups`.

### SSO-MH-20 User list
Entry: Identity › Users; role `iam.admin` (full) or `iam.helpdesk` (view, unlock temporary lock) (LH-D06).
Fields: 6 stat cards (total, active, pending activation, locked, pending deactivation, disabled; click filters); search (name, email, `employee_id`, ≥ 2 chars); filters org unit (tree from MH-26), source (manual, SCIM), status, MFA (passkey, TOTP, none); table (user, `employee_id`, unit and title, source, MFA, status with warning flag, last login; 50 per page; multi-select); status chips (active, pending activation, locked until hh:mm, locked, pending deactivation, disabled).
Actions: row → MH-22 (pending deactivation also links MH-24); "+ Create user" → MH-21; CSV export (no credentials, logged); row menu: force logout, lock (MH-23), send reset link, unlock temporary lock.
Rules: no duplicate `employee_id` or email; service accounts are not listed (MH-30); active accounts must have MFA; pending accounts cannot use apps until MH-08–12 are done.
Dropped: "Sync from HR" button (no HR source).

### SSO-MH-21 Create user manually
Entry: "+ Create user"; role `iam.admin`.
Fields: account type (contractor, partner or supplier, consultant or auditor, employee, privileged `adm-`; drives default groups and max duration); full name (2–80); username (generated pattern, configurable; lowercase, digits, dots; live uniqueness); contact email (for activation; for contractors not on the company domain); sponsoring unit (tree); sponsor (active employee in that unit or above); start and expiry dates (≤ 180 days, consultants ≤ 90; required for non-employees); functional groups (not `/org`); MFA requirement (read-only from policy; contractors TOTP minimum); justification (20–500 chars, contract or request number).
Actions: create and send activation → validate, create "pending activation" with `source = manual`, send 72 h activation link, log, open MH-22; cancel (confirm if dirty); duplicate check on leaving username, email, phone fields.
Rules: new accounts have no app permissions; contractors disabled at 23:59 on expiry, sponsor reminded 14 days before; sponsor leaving → account locked after 7 days without a new sponsor; `adm-` accounts linked to the owner's `employee_id` (FR-SSO-06.11).

### SSO-MH-22 User detail
Entry: row in MH-20, alert in MH-33, quick search.
Fields: header (avatar, name, status, source, policy label such as "Passkey required", internal UUID = `sub`); identity attributes (`employee_id`, org unit, title, manager, start date; editable by admins only, A02); Lockhead attributes (username immutable, verified email, language, admin note ≤ 500); groups with source label (org, rule, manual); security (MFA methods, password change date, session count, last login with new-device flag); tabs: info, groups, sign-in methods, sessions, linked IdPs, log.
Actions: send reset link (admin never sees or sets passwords); reset MFA (reason, ticket; second approver for passkey-group users, FR-SSO-02.10); force logout or lock → MH-23; save language and note; rehire or reactivate.
Rules: admins cannot lock or reset MFA on their own account; everything is audited with reason.
Dropped: roles from SYS-02 (no SYS-02).

### SSO-MH-23 Lock account / force logout dialog
Entry: MH-22 buttons, or "Lock & force logout" from an alert in MH-33 (alert id prefilled).
Fields: affected user summary (sessions, apps); lock (blocks all logins incl. IdP until unlocked); force logout all sessions (revoke refresh tokens, back-channel logout); on unlock require new password and MFA re-enrolment (only with lock; invalidates TOTP and recovery codes); reason (20–1,000, required); related alert; notify (user, manager, IT mailbox); impact warning.
Actions: confirm → "locked (admin)", end sessions, revoke tokens, back-channel logout, mark reset required, emit `user.locked`, notify, set alert "actioned"; unlock later (reason; forced reset applies at next login).
Rules: confirm enabled only with reason ≥ 20 and at least one action; cannot lock self or the last active admin; admin-locked accounts cannot self-reset; access tokens expire within 5 min.

### SSO-MH-24 Deactivation preview and confirmation
Entry: Identity › Lifecycle list, "pending deactivation" user, or "Schedule deactivation" on MH-22.
Fields: 5-step progress (scheduled, plan built, admin confirmed, executed, archived); account and session impact (sessions per app and device, refresh tokens, passkeys, recovery codes, IdP links); groups to remove; owned service accounts to transfer (FR-SSO-09.05); execution time (scheduled default 18:00 last working day, or now); note (required for "now", ≥ 20).
Actions: confirm plan (records who and when); execute now (note required) → MH-25; change service-account new owner.
Rules: executes at the scheduled time even without confirmation; impact recomputed right before execution; account disabled, never deleted.
Dropped (OI-15): SYS-02 permissions, SYS-06 pending work, SYS-07 files, HR asset checklist.

### SSO-MH-25 Deactivation result
Fields: progress with times and confirmer; task table (time to the second, task, result: success, no response, pending); summary (account state, remaining access must be 0, successful automatic tasks, audit id); warning for incomplete tasks with retry info; archive note (reactivate on rehire).
Actions: retry failed tasks; export record (PDF or CSV; stored as admin event, not in SYS-07).
Rules: remaining access is 0 right after sessions and tokens are revoked; `user.deactivated` webhook retried 3 times 10 min apart (OI-17); identity never deleted, `employee_id` and email never reused.

### SSO-MH-26 Groups and org tree
Entry: Identity › Groups & organisation.
Fields: search; org tree (legal entity → department → team, member counts); functional groups list (`/func/...`); unit detail (code, parent, head, member count, path); token attributes preview; applied policies (auto-membership rules, inherited MFA policy); members table (member, title, status, MFA).
Actions: add, rename, move, deactivate org units (admins, OI-13); "+ Functional group" (name, description, membership rule by unit or title, or manual; applied policy); membership with expiry; change history; member → MH-22.
Rules: rules re-run when a user's unit or title changes; cannot delete a functional group referenced by a policy or client; dissolved units with members become inactive.
