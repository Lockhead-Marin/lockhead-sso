# SSO-F05 Sessions and global logout

Source: SRS §4.5.

## Requirements

| Id | Requirement | MoSCoW | MH |
|---|---|---|---|
| FR-SSO-05.01 | Web SSO session: 30 min idle, 10 h max; refresh tokens extend active use (idle 30 min, max 10 h); configurable per realm. | M | MH-17 |
| FR-SSO-05.02 | Logout in any app ends the SSO session and sends a signed logout token to the back-channel URL of every app the session used; retry up to 3 times after 10, 30, 90 s (OI-18). | M | MH-17 |
| FR-SSO-05.03 | Refresh tokens rotate; reuse of an old refresh token revokes the whole session and raises a high-severity event. | M | — |
| FR-SSO-05.04 | Lock, disable, password change and MFA reset revoke all of the user's sessions immediately. | M | MH-23 |
| FR-SSO-05.05 | Users see their sessions (app, browser, OS, masked IP, estimated location, time) and revoke one, or all except the current. | M | MH-19 |
| FR-SSO-05.06 | Admins force-logout a user from all sessions with a reason. | M | MH-23 |
| FR-SSO-05.07 | "Logged out everywhere" page lists the apps that acknowledged logout (OI-18). | S | MH-17 |

## Flows

SSO-LU-06 (self-service sessions and global logout); SSO-LU-08 (admin lock and force logout).

## Acceptance (§4.5, adapted)

* After an admin locks an account, the user's requests to the sample app are refused within 5 minutes if back-channel fails, immediately if it succeeds.
* TC-SSO-08, 09.

## Build area

* Session limits: `lockhead/realm-config` (LH-002).
* Back-channel retry, acknowledged-app list, revocation on credential change, refresh reuse: **core change** in `services/` (LH-011).
* Admin force logout API: `lockhead/lifecycle` (LH-018); dialog in `js/apps/admin-ui` (LH-029).
* User sessions screen: `js/apps/account-ui` (LH-038).
* Session-end pages: `lockhead/themes` (LH-016).

## Related

`screens/recovery-session-end.md`, `screens/account-portal.md`, `screens/user-admin.md`.
