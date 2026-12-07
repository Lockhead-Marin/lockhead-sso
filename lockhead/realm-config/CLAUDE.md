# lockhead/realm-config

Realm configuration as code, applied with keycloak-config-cli; layout, merge rules and variables are in `README.md`.

* Edit only your card's area directory; each top-level realm key belongs to exactly one file.
* Never hard-code a host name, RP ID, realm name or customer name: use `$(env:...)` variables (LH-D01, QĐ-SSO-03).
* Verify with `cd dev && ./verify.sh` (needs Docker); it recreates the dev containers.
* Keep `frame-ancestors 'self'` and `xFrameOptions: SAMEORIGIN` in `browserSecurityHeaders`: `'none'` / `DENY` blocks Keycloak's same-origin `3p-cookies` and `login-status-iframe` in Admin UI and Account UI.
