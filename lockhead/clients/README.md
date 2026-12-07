# lockhead/clients

Owned by LH-010, LH-021 (see [backlog](../wiki/backlog.md)).

Client governance, validation, secure defaults, suspend/resume, and back-channel logout health probes for Lockhead connected applications.

Requirements: [F08 client registration](../wiki/features/F08-client-registration.md), [app catalog screen](../wiki/screens/app-catalog.md), [apps and service accounts screen](../wiki/screens/apps-service-accounts.md), decisions [LH-D06](../wiki/decisions.md) and [LH-D07](../wiki/decisions.md).

## What it provides

Strict client validation (FR-SSO-08.02, 08.03, 08.04, 08.06): exact HTTPS redirect URIs, no wildcard, fragment, or raw IP literal, `http://localhost` only in development, UAT clients may not use production URIs, home URL on the realm's allowed-domain list, and an HTTPS back-channel logout URL required for confidential web clients.

Secure defaults on create: Authorization Code flow with PKCE S256, no implicit flow, no ROPC, rotating refresh tokens, and an audience protocol mapper.

Registration with one-time secrets (LH-D07): a `client-secret` confidential client receives its secret exactly once in the creation response, and Lockhead read APIs return only a hint and the expiry; new confidential clients default to `private_key_jwt`.

Two-person production approval (LH-D06): creating or updating a production client without a distinct approver queues an approval ticket and parks the client in `pending_production`.

Suspend and resume with a mandatory reason: suspension sets `enabled=false`, records who, when, and why, and revokes the client's online and offline user sessions.

Back-channel logout health probe (FR-SSO-08.07): runs every 15 minutes per realm and on demand, storing the last HTTP status code and the failed probes of the rolling 24-hour window on each client.

A catalog and stats API for the connected-apps screen (MH-34) with search and filters, apps per environment, logins today, back-channel errors in 24 hours, and secrets expiring within 30 days.

SAML registration from SP metadata with signature-required and X.509 certificate checks.

## Admin REST

Mounted at `/admin/realms/{realm}/lockhead-clients` (id `lockhead-clients`), registered in `lockhead/server-bundle`.

Catalog, detail, validate, create, update, suspend, resume, approve, and probe endpoints; events carry the acting admin and the mandatory reason for admin actions.

## Tests

Plain JUnit 5 with `java.lang.reflect.Proxy` fakes covering TC-SSO-16 (validation field errors, creation with secure defaults, the secret returned exactly once), probe results visible through the list API with failing status codes, and suspension revoking sessions.
