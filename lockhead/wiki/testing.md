# Testing and acceptance

Source: SRS §12, in-scope scenarios only.

## Strategy (§12.1, adapted)

* Unit tests for Lockhead modules (JUnit).
* Integration tests against a real server using the repository test framework (`test-framework/`, `lockhead/tests`).
* End-to-end tests (Playwright) for flows SSO-LU-01 to LU-13 on a realm built from `lockhead/realm-config`.
* A sample OIDC BFF client and a second sample client replace CRM as the "first and second app" (LH-012).
* Load tests with k6 (NFR-SSO-03).
* Security: automated scan (OWASP ZAP) on staging and an independent penetration test (`ops.md`).
* UAT by IT, accounting and HR representatives on staging (`ops.md`).

## Acceptance scenarios (§12.2)

"Sample app" means the test BFF client; "second app" means the second sample client.

| Id | Scenario | Flow | Expected | Card |
|---|---|---|---|---|
| TC-SSO-01 | Accountant opens sample app without session; password plus passkey | LU-01 | Access; token `acr = lockhead-phr`; `LOGIN` event | LH-005 |
| TC-SSO-02 | Staff uses TOTP, then "try another way" | LU-02 | Only methods at required level; access | LH-005 |
| TC-SSO-03 | Wrong password 5 times | LU-03 | Generic message; remaining tries from attempt 3; 15 min lock; email | LH-026 |
| TC-SSO-04 | Logged into sample app, open second app | — | No new login | LH-012 |
| TC-SSO-05 | Accountant tries TOTP or email OTP | LU-01 | Not offered; no access without passkey | LH-005 |
| TC-SSO-06 | Forgot password for existing and unknown account | LU-04 | Same message and timing; link 15 min, single use; old sessions revoked | LH-022 |
| TC-SSO-07 | Admin creates a user who activates the account | LU-05 | 5 steps completed; access to sample app | LH-015 (rewritten: no HR source) |
| TC-SSO-08 | User revokes a phone session in the account portal | LU-06 | Phone session logged out of sample app | LH-038 |
| TC-SSO-09 | Logout in sample app | LU-06 | Second app gets back-channel logout; "logged out everywhere" page | LH-011 |
| TC-SSO-10 | Admin creates contractor without sponsor | LU-07 | Blocked; with sponsor and ≤ 180 days it works | LH-008 |
| TC-SSO-11 | Impossible-travel alert; admin locks and forces logout | LU-08 | Alert within 2 min; action succeeds; user emailed | LH-017 |
| TC-SSO-12 | User clicks "Not me" on new-device page | LU-08 | All sessions revoked; password reset required next login | LH-028 |
| TC-SSO-13 | Admin moves a user to another org unit | — | Groups change; `user.updated` emitted (rewritten: admin change, no HR) | LH-014, LH-039 |
| TC-SSO-14 | Deactivation scheduled for 18:00 | LU-09 | Visible on MH-24; executed at 18:00; step results on MH-25 | LH-019 |
| TC-SSO-15 | "Terminate now" while user is logged into two apps | LU-09 | Access to both apps lost within 15 min | LH-019 |
| TC-SSO-16 | Register UAT client with wildcard redirect URI | LU-11 | Rejected; fixed version created; secret shown once | LH-010 |
| TC-SSO-17 | Edit production client | LU-11 | Approval request; creator cannot approve | LH-009 |
| TC-SSO-18 | Rotate secret with 24 h overlap | LU-12 | Both secrets work 24 h; old one rejected after | LH-021 |
| TC-SSO-19 | Change lockout policy | LU-13 | Needs approval; effective after approval; logged | LH-020 |
| TC-SSO-24 | Sensitive function in sample app with TOTP-only session | — | Step-up to passkey required (was INT-SSO-01) | LH-005 |
| TC-SSO-25 | Load 20 logins/s for 10 min | NFR-03 | Token p95 < 300 ms, no errors | LH-043 |
| TC-SSO-26 | Restore from backup on a new host | NFR-02 | Done in < 2 h; users can log in | ops |
| TC-SSO-27 | Khmer login page on a 360 px phone | NFR-07, 08 | Renders correctly, no overflow | LH-016 |

Dropped: TC-SSO-20 to 23 (CRM migration).
Added for SSO-F03 (SRS says "add when enabled"): see `features/F03-external-idp.md`.

## Module acceptance (§12.3)

1. All M requirements pass with test evidence.
2. All in-scope TC pass on staging; TC-SSO-01, 04, 09, 15, 24 pass again on production.
3. No open critical or high defects; medium ones have a plan.
4. Penetration test has no high findings.
5. Runbooks for operations, restore, key rotation, alert handling are handed over and executed once by the operators.
6. Targets: 100% of active accounts have MFA, 100% of sensitive users have a passkey, 0 orphan accounts.
