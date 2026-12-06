# Screens §6.4.4 Personal account portal

Source: SRS §6.4.4.
Built in `js/apps/account-ui` (LH-D04); backend `lockhead/device-trust`, `lockhead/events`.

### SSO-MH-18 Account info and sign-in methods
Entry: `/realms/<realm>/account` after SSO login; sensitive actions (password change, add or remove passkey, new recovery codes) need authentication within the last 5 minutes.
Fields:
* Personal info (name, `employee_id`, email, org unit, title, manager, phone): read-only with lock icon (A02); request changes from HR or IT.
* Language and time zone: editable, applied to login pages and emails.
* Password: last changed date, "Change password".
* Passkeys: name, added, last used; add, rename, delete; label "Required for your group" when applicable.
* FIDO2 security key: add (recommended backup).
* TOTP and email OTP: status; "Not applicable" for the passkey group, add or remove for others.
* Recovery codes: remaining count, created date, "Generate new set".
* Linked external IdP account: email, linked date, "Unlink".
* Recent security activity (30 days): time, event, device and location, result.
Actions: change password (current password plus passkey re-authentication; MH-15 rules; option to log out other sessions); add passkey (MH-10 flow); delete passkey (confirm; blocked for the last passkey or key of a passkey-group user); new recovery codes (old set invalid, shown once as MH-12); unlink IdP.
Rules: identity data read-only everywhere for users; last qualifying method cannot be removed (server side, OI-19); every method change emails the user and logs a credential event.

### SSO-MH-19 Devices and active sessions
Entry: "Devices & sessions" menu or link from a new-login email.
Fields: session cards (device, browser or app, estimated location, masked IP, start, last activity, apps using it; current session labelled without revoke button); remembered devices with first and last seen and "Forget"; 7-day login history (time, app, method, location, result); revoke dialog (summary, explains back-channel logout and 5-minute tokens, "also forget this device" checked by default); "Log out other devices", "Log out everywhere".
Actions: revoke one → end that SSO session, revoke its refresh token, back-channel logout to its apps, optionally forget device; log out others → all but current; log out everywhere → all including current, then MH-17 state B.
Rules: users see and revoke only their own sessions (admins use MH-22/23); revocation is immediate in Lockhead, access tokens die within 5 min; a mobile app session revoke forces login at next open (OI-11).
