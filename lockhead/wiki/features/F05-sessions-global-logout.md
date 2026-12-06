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

## Implementation notes (LH-011)

Each behavior is off unless the realm opts in, so upstream behavior is unchanged; LH-002 turns them on in the Lockhead realm.

| Realm setting | Value in the Lockhead realm | Effect |
|---|---|---|
| Attribute `lockhead.backchannelLogoutRetry` | `true` | A back-channel logout that fails (not HTTP 200 or 204, or no answer) is retried with a freshly signed logout token. |
| Attribute `lockhead.backchannelLogoutRetryDelays` | unset (default `10,30,90`) | Seconds to wait before each retry, counted from the previous attempt. |
| Attribute `lockhead.refreshTokenReuseRevokesSession` | `true`, with "Revoke refresh token" on | Refresh-token reuse ends the whole user session with back-channel logout to every app, and the `REFRESH_TOKEN_ERROR` event carries `lockhead_severity=high` and `lockhead_refresh_token_reuse=true`. |
| Event listener `lockhead-session-revocation` | enabled | Revokes sessions on the account changes below. |

Revocation by the event listener (FR-SSO-05.04):

* Admin disable, permanent brute-force lockout, admin password reset and admin credential removal (MFA reset): all online and offline sessions, plus the user's not-before.
* Password change, OTP removal or credential removal by the user: all sessions except the one the user acts in.
* A temporary brute-force lockout does not revoke sessions, as an attacker could trigger it.

Acknowledged apps (FR-SSO-05.07): the logout result lists each app with its client id and HTTP status, and the logout session holds the auth note `lockhead.logout.acknowledgedClients` (client ids that answered 200 or 204) for the session-end page (LH-016).
Retries run in memory on the node that sent the first request; an app acknowledged only on retry is logged, not added to a page already shown.
* Admin force logout API: `lockhead/lifecycle` (LH-018); dialog in `js/apps/admin-ui` (LH-029).
* User sessions screen: `js/apps/account-ui` (LH-038).
* Session-end pages: `lockhead/themes` (LH-016).

## Related

`screens/recovery-session-end.md`, `screens/account-portal.md`, `screens/user-admin.md`.
