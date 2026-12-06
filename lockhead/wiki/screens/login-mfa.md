# Screens §6.4.1 Login and two-factor

Source: SRS §6.4.1.
Theme: `lockhead/themes`; logic: `lockhead/authenticators`, `lockhead/device-trust`.

### SSO-MH-01 Login
Entry: app redirects with Authorization Code + PKCE and no valid session; or "log in again" from MH-17.
Fields: requesting app name (client display name); username or company email (trim, case-insensitive, ≤ 100); password with show/hide; "remember username" (cookie 30 days, does not extend session or skip MFA, off by default); "Forgot password?" (prefills identifier); enabled IdP buttons (MH-32); fixed MFA policy notice.
Actions: Log in → check credentials with uniform timing and lock state; success goes to MH-04 (passkey group) or MH-05 (TOTP), pending activation to MH-08; failure to MH-02; threshold to MH-03; IdP login → check domain, verified email, existing active user, then Lockhead MFA; language switch keeps the request.
Rules: never reveal existence; passwords only on the login host (no password grant); a second factor always follows, no password-only group; every attempt logs `LOGIN` or `LOGIN_ERROR` with IP, device, app.

### SSO-MH-02 Wrong password
Entry: invalid credentials, counter < 5.
Fields: fixed error "Username or password is incorrect" with remaining tries (FR-SSO-01.04: shown only when ≤ 2; TC-SSO-03 says from attempt 3, which is the same); identifier kept; password cleared; Caps Lock warning; emphasised "Forgot password?"; security note.
Rules: counter keyed on the typed identifier, also for unknown ones (OI-04); reset on success, on password reset, or after 12 h; detailed reason only in `LOGIN_ERROR` for admins; IdP login not counted but a locked account is still blocked.

### SSO-MH-03 Temporarily locked
Entry: 5th consecutive failure or login attempt during lock.
Fields: identifier as typed; countdown to lock + 15 min and unlock time; disabled login button; "Reset password by email" (primary); reference code `LK-hhmm-xxxx` mapping to the lock event in MH-33; IT contact block (deployment text).
Rules: 3 temporary locks in 24 h lock until IT unlocks (OI-03); same page for unknown identifiers, email only if the account exists; all login methods blocked during lock but self-service reset allowed and clears the lock; lock creates a medium-risk event and shows "Locked until hh:mm" on MH-20.

### SSO-MH-04 Passkey verification
Entry: after password (or IdP) for `/func/passkey-required` users, or client requests `lockhead-phr`.
Fields: app name; account card with "switch account"; reason text (user's group); "Use passkey" (WebAuthn, RP ID login host, UV required, 60 s); "Use security key"; "Try another way" (limited list); warning that TOTP and email OTP are not accepted.
Actions: success → verify signature, challenge, RP ID, counter; new device → MH-07, else back to app; cancel or timeout → retry; 5 failures → 15 min lock. Hybrid (phone QR) supported.
Rules: TOTP and email OTP refused server side, not just hidden; token has `acr = lockhead-phr`, `amr` contains `hwk`; recovery-code login only opens a limited session to enrol a new passkey and alerts IT (OI-20).

### SSO-MH-05 TOTP code
Entry: after password for users whose default is TOTP and no passkey requirement.
Fields: account card; registered device name; 6 digit boxes (digits only, paste, auto-submit); 30 s countdown; confirm; "Try another way"; anti-phishing note.
Rules: single-use codes, ±1 step; 5 wrong codes → 15 min lock (shared threshold); TOTP refused for passkey group and `lockhead-phr` clients, those users are asked to enrol a passkey.

### SSO-MH-06 Choose another method
Entry: "Try another way" from MH-04 or MH-05.
Options: TOTP (device, date, "in use"); email OTP (masked email, 6 digits, valid 5 min, max 3 sends/h, only if enabled and allowed); recovery code (remaining count); passkey (disabled with "not set up" if none); continue; IT contact text.
Rules: only registered and allowed methods; no enrolment before full 2FA; passkey group sees only passkey on another device, security key, recovery code; every alternative use is logged and emails the owner; ≤ 3 recovery codes left → prompt to regenerate (format OI-01).

### SSO-MH-07 New device or location warning
Entry: after successful 2FA when device or location is new (OI-06).
Fields: device (from user agent); estimated location (GeoIP city level, compared with usual); IP with last two octets masked (full for admins in MH-33); time and factors used; "Yes, remember this device"; "Not me"; email preview with signed single-use 24 h "Protect my account" link.
Actions: Yes → remember device (listed in MH-19), continue; Not me → end the new session, revoke tokens, require password reset, high alert (OI-07); email link → log out all sessions, lock, alert IT.
Rules: remembering only reduces warnings, never skips MFA; the email is always sent; no GPS, IP only; device data kept 13 months.
