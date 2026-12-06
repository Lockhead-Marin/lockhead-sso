# Screens §6.4.2 First activation

Source: SRS §6.4.2.
Theme: `lockhead/themes`; logic: `lockhead/authenticators` (required actions).
Applies to admin-created accounts (no HR source, LH-D03).
No client gets a token until all steps are done; the user may log out and resume later.

### SSO-MH-08 Forced password change (step 1/5)
Entry: login with the temporary password (activation email, valid 72 h) and required action `UPDATE_PASSWORD`.
Fields: account card; new password with show/hide; 4-level strength bar (hint only); live rule checklist (✓/✗; breached-list check server side after 500 ms pause); confirm password ("✓ match"); "Save and continue" enabled only when rules pass; temporary password expiry; vertical 5-step progress (password, choose MFA, passkey, authenticator app, recovery codes).
Actions: save → server rechecks full policy, stores hash, invalidates temporary password, go to MH-09; expired temporary password → refuse and tell the user to contact IT for a new activation email.
Rules: cannot skip; temporary password single use, 72 h; composition rules per OI-02.

### SSO-MH-09 Choose MFA methods (step 2/5)
Entry: after MH-08, or an account with password but no MFA.
Fields: passkey card (recommended; preselected and locked for the passkey group); authenticator app (TOTP) card (hidden for passkey group); email OTP card (supplementary only, cannot be chosen alone); recovery codes (always created at step 5); group policy notice (from user's group and MH-31 table); "Continue (n methods)" enabled when at least one primary method is chosen; log out.
Actions: continue → set required actions, go to MH-10 if passkey chosen, else MH-11; log out keeps the new password, account stays "pending activation".
Rules: 100% MFA, no "later"; server refuses to finish activation of a passkey-group user without passkey or FIDO2 key.

### SSO-MH-10 Register passkey (step 3/5)
Entry: from MH-09, or "Add passkey" in MH-18 (re-authentication needed there).
Fields: sub-progress (start, verify, name); success box (authenticator type, verification method, time); passkey name (1–40, suggested from device, unique per user); authenticator kind (platform or roaming); user verification "yes"; RP ID; link to add a USB/NFC security key.
Actions: start → WebAuthn create with RP ID, excluding existing credentials; save → store public key, name, AAGUID, go to MH-11 (if TOTP chosen) or MH-12; cancel or 60 s timeout → error, retry.
Rules: user verification required; private key never leaves the device; max 10 per user; passkey group advised to register at least 2.

### SSO-MH-11 Register TOTP (step 4/5)
Entry: from MH-10 when TOTP was chosen, or from MH-18 for users allowed TOTP.
Fields: QR (`otpauth://totp/<issuer>:<user>`, issuer = realm display name, SHA-1, 6 digits, 30 s, new per enrolment); Base32 manual key (160 bit, groups of 4, copy button); parameters; 6-digit confirmation (±1 step); device name (1–40); confirm button.
Actions: verify code → store encrypted key, go to MH-12; wrong code → "Code incorrect, check phone time"; after 10 min the pending key is discarded.
Rules: key shown only during enrolment; max 2 TOTP devices per user; not available to the passkey group.

### SSO-MH-12 Save recovery codes (step 5/5)
Entry: after the last chosen method.
Fields: summary of registered methods; 10 recovery codes (format OI-01; hashed at rest); download TXT (with username and date), copy, print; one-time warning (new set invalidates old); mandatory "I saved my codes" checkbox; "Finish".
Actions: finish → account becomes "active", SSO session created, code issued to the app, activation-complete email, event logged; download, copy, print are logged without values.
Rules: shown once; each code single use; ≤ 3 left → prompt to regenerate in MH-18; for the passkey group a recovery code opens only a limited session to enrol a passkey (OI-20).
