# Glossary

Source: SRS Appendix B, plus Lockhead terms.

| Term | Meaning |
|---|---|
| SSO | Single sign-on: authenticate once, use many apps. |
| IAM | Identity and access management. |
| OIDC | OpenID Connect, authentication on top of OAuth 2.0; returns an ID token. |
| SAML 2.0 | XML-based SSO protocol common in bought software. |
| PKCE | Proof Key for Code Exchange; `code_verifier` and `code_challenge` (S256). |
| BFF | Backend for Frontend: the app server keeps tokens, the browser does not. |
| MFA | Multi-factor authentication. |
| TOTP | Time-based one-time password, 6 digits, from an authenticator app. |
| Passkey, FIDO2, WebAuthn | Device-bound, domain-bound key pair unlocked by biometrics or PIN; phishing-resistant. |
| RP ID | WebAuthn relying-party id, the login host; passkeys only sign for it. |
| ACR, AMR | Authentication level of the session, and the methods used; both in tokens. |
| LoA | Keycloak Level of Authentication that ACR values map to. |
| Step-up | Re-authenticate with a stronger method for a sensitive function. |
| Back-channel logout | Logout notice sent server to server from Lockhead to each app. |
| Realm | Isolated Keycloak tenant: users, clients, policies. |
| Client | Application registered to use SSO. |
| Service account | Identity for system-to-system calls; no human user. |
| SPI | Keycloak Service Provider Interface for Java extensions. |
| Required action | Step a user must finish at login (for example `lockhead-select-mfa`). |
| Recovery codes | 10 single-use backup codes shown once. |
| Sponsor | Employee responsible for a contractor account. |
| `adm-` account | Separate privileged account of an admin, linked by `employee_id`. |
| Two-person approval | A second person (`iam.approver`) approves production changes; requester cannot approve. |
| Outbox | Table of events waiting for delivery, so none is lost on failure. |
| CloudEvents | CNCF event envelope format. |
| Core change | A change to Keycloak code outside `lockhead/`; must be marked (LH-D02). |
| Wave | Group of backlog cards that touch disjoint directories and can run in parallel. |
| MoSCoW | M must, S should, C could, W won't (SRS §1.4). |
| Customer terms | MRC (example customer), CRM Miracle and Chat Miracle (dropped integrations), HRM (HR system, none now), HCNS (HR and admin department). |
