# Screens §6.4.3 Password recovery and session end

Source: SRS §6.4.3.
Theme: `lockhead/themes`; logic: `lockhead/reset-credentials`, `services/` session changes.

### SSO-MH-13 Forgot password
Entry: "Forgot password?" on MH-01 or MH-02, or "Reset by email" on MH-03.
Fields: company email or username (prefilled, ≤ 100); send button; back to login; policy note (15 min, single use, 3 per hour, MFA unchanged).
Actions: send → if the identifier matches an active or temporarily locked account, create a signed single-use 15-minute token, invalidate older tokens, send the email; otherwise (unknown, admin-locked, disabled) send nothing; always go to MH-14.
Rules: same message, timing and next page in all cases; 3/h per identifier, 20/h per IP (OI-05); over the limit show MH-14 without sending; admin-locked or disabled accounts must contact IT.
The SRS CAPTCHA (Cloudflare Turnstile) is not built (OI-14).

### SSO-MH-14 Reset link sent
Fields: neutral text ("If … matches an active account…") repeating the typed identifier; "Resend" enabled after 60 s (counts toward the limit); back to login; email preview (sender `no-reply@<domain>`, subject, greeting by name, button, expiry time, requesting device and IP, "not you" guidance).
Actions: resend → new token, old one invalid; email button → MH-15 if valid, else MH-16 state B.
Rules: only the newest link works; no sensitive data in the email; nothing is sent for unknown accounts but the page is identical.

### SSO-MH-15 Set new password
Entry: valid, unused, newest token (after the MFA step if the user has MFA, FR-SSO-04.03).
Fields: account card (email shown only now); remaining-validity countdown; new password with live rules including "not one of the last 5"; strength bar; confirm; consequence box (link invalidated, all sessions logged out, temporary lock cleared, MFA still required); save.
Actions: save → recheck token and policy, store hash, mark token used, revoke all sessions and refresh tokens, reset failure counter and lock, send confirmation, go to MH-16 state A; token expired meanwhile → MH-16 state B without change.
Rules: reset never removes MFA; no option to keep sessions; reopening the link leads to state B.

### SSO-MH-16 Reset done / link invalid
State A fields: time of change; impact list (sessions logged out with devices, lock cleared, link invalidated, confirmation sent); "Log in again" (MFA still needed).
State B fields: possible causes (expired, used, superseded; never the specific one); "Request new link" (counts toward limit); back to login (old password still valid).
Rules: state B never reveals existence; confirmation email always sent with "report to IT if not you"; self-service password change event visible in MH-33.

### SSO-MH-17 Session expired / logged out everywhere
State A entry: app redirects after the SSO session expired (30 min idle or 10 h max).
State A fields: reason; account card with switch; session info (app, last activity, policy); "Log in again" returning to the previous page (must be a registered redirect URI).
State B entry: "Log out everywhere" in MH-19 or an app.
State B fields: list of apps with back-channel result (web) or refresh-token revocation (mobile); shared-computer warning (close all browser windows); log in again.
Rules: apps notice expiry within 5 min (access token lifetime); global logout ends the SSO session, revokes refresh tokens, sends back-channel logout to all apps with a logout URL; apps that do not answer are logged as warnings (OI-18); unsaved app data is the app's responsibility.
