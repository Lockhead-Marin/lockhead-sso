# Non-functional requirements

Source: SRS §9.
Customer-server specifics (shared host, memory caps on one machine) are deployment guidance; the product must stay within them.

| Id | Topic | Requirement | How measured |
|---|---|---|---|
| NFR-SSO-01 | Availability | 99.5% monthly with one node; 99.9% target with a second node; maintenance announced outside 07:00–22:00 | External `/health/ready` probe every 30 s |
| NFR-SSO-02 | Recovery | RPO ≤ 24 h, RTO ≤ 2 h by runbook; quarterly restore drill | Drill report (TC-SSO-26) |
| NFR-SSO-03 | Performance | Login page < 1 s p95; token issue p95 < 300 ms; 20 logins/s peak with CPU < 70% | k6 on staging (TC-SSO-25) |
| NFR-SSO-04 | Resources | Keycloak ≤ 1.5 GB RAM, database ≤ 512 MB on the reference host | Container limits |
| NFR-SSO-05 | Scale-out | Second node by configuration only (distributed cache, JDBC_PING), no client change | Staging test |
| NFR-SSO-06 | Usability | New user finishes activation in < 5 min; support tickets in week one < 10% of users | Survey, ticket count |
| NFR-SSO-07 | Languages | `vi` default, `en`, `km` for login, MFA, recovery, activation, email | Review with native speakers (TC-SSO-27) |
| NFR-SSO-08 | Compatibility | Chrome, Edge, Safari, Firefox (last two majors); Android 10+, iOS 16+; correct from 360 px | Device matrix |
| NFR-SSO-09 | Operability | Realm config in git, deploy via approved pipeline; central container logs; alerts on not-ready, certificate expiry, outbox backlog | Pipeline review |
| NFR-SSO-10 | Maintainability | Lockhead modules: unit tests on lifecycle and approval logic (≥ 80% of that logic); integration tests against a real server | CI report |
| NFR-SSO-11 | Upgrade | Minor Keycloak upgrade ≤ 15 min downtime, tested on staging | Upgrade runbook |

NFR-SSO-04 drops the `iam-sync` 256 MB budget (no such service).
NFR-SSO-10 originally targeted `iam-sync`; it now applies to Lockhead Java modules (use the repository test framework instead of Testcontainers where it fits).
