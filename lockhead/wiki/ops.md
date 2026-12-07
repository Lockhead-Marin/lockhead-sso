# Operations, infrastructure and people tasks

Not implementation cards.
They are owned by the deployment team and the product owner; deployment data (hosts, people, budgets) is decided here, never in code (LH-D01).

## Decisions to take per deployment

| Item | Source |
|---|---|
| Login host, WebAuthn RP ID, username pattern, allowed email domains (RP ID cannot change later without re-enrolling passkeys) | QĐ-SSO-03 |
| Confirm shipped languages (`vi`, `en`, `km`) | QĐ-SSO-04 |
| Members of `/func/passkey-required`; spare FIDO2 keys for admins and finance (5–10) | QĐ-SSO-06, GĐ-SSO-05 |
| Enable Google Workspace or Microsoft 365 login or not | QĐ-SSO-07 |
| Dedicated or shared server (2 vCPU, 4 GB suggested) | QĐ-SSO-08, GĐ-SSO-04 |
| Two named identity admins, one approver, sealed break-glass account | QĐ-SSO-11, SEC-SSO-03 |
| Security mailbox for alerts (OI-16) | FR-SSO-12.04 |

## Infrastructure

| Task | Traces | Original |
|---|---|---|
| Staging and production hosts, network, firewall, non-root deploy user | NFR-SSO-04 | T-104 |
| DNS, TLS certificates, reverse proxy; admin paths restricted to office IP or VPN; rate limits on `/auth`, `/token`, `/login-actions` | SEC-SSO-02, 03, 05 | T-105 |
| SMTP sender `no-reply@<domain>` with SPF, DKIM, DMARC; test delivery to common mailboxes | PT-SSO-01, INT-SSO-04 | T-106 |
| CI/CD for building the Lockhead server image and deploying staging automatically, production with approval | NFR-SSO-09 | T-107 |
| Encrypted database and configuration backups off host (daily 02:00), failure alerts | NFR-SSO-02, SEC-SSO-10 | T-108 |
| Monitoring: external `/health/ready` probe, certificate expiry, resources, outbox backlog, event archive job | NFR-SSO-01, 09 | T-109 |
| GeoIP database download, licence and monthly update; MaxMind DB City format, path set with `--spi-events-listener--lockhead-events--geoip-database` | LH-007 | — |
| Off-site target for the 5-year event archive | FR-SSO-12.07 | — |
| Keycloak security patch cadence: merge upstream fixes within 7 or 30 days | SEC-SSO-09 | — |

## Verification and acceptance

| Task | Traces | Original |
|---|---|---|
| Khmer translation review with native speakers | NFR-SSO-07, TC-SSO-27 | T-129 |
| OWASP ZAP scan on staging and ASVS level 2 review | SEC-SSO-01 | T-215 |
| Independent penetration test and fixes | SEC-SSO-01 | T-216 |
| Restore drill (RTO < 2 h) | NFR-SSO-02, TC-SSO-26 | T-217 |
| Load test run on staging (script from LH-043) | NFR-SSO-03, TC-SSO-25 | T-214 |
| UAT with IT, accounting and HR representatives | SRS §12.3 | T-218 |
| Re-run TC-SSO-01, 04, 09, 15, 24 on production | SRS §12.3 | — |
| Module acceptance sign-off and post-implementation review | SRS §12.3 | T-229 |

## People and documents

| Task | Traces | Original |
|---|---|---|
| Information security policy (accounts, passwords, MFA, lost devices) and personal-data processing notice | SRS §10.3 | T-221 |
| One-page user guide and 3-minute video (login, passkey, authenticator app) | SRS §11.2 | T-222 |
| Runbooks: operations, restore, key rotation (including emergency rotation, FR-SSO-13.03), alert handling, upgrade, rollback | NFR-SSO-02, 09, 11 | T-223 |
| Admin training and handover; admins execute each runbook once | SRS §12.3 | T-227 |
| Project management and progress reporting | — | T-228 |
| Rollout plan: pilot group, communication, support channel for the first two weeks | SRS §11 | — |
