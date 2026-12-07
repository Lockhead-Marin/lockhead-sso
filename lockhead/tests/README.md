# lockhead/tests

Owned by LH-012, LH-042, LH-043 (see [backlog](../wiki/backlog.md)).

Shared integration-test harness and sample OIDC apps for every Lockhead card.
Integration tests of Lockhead server modules live here, one package per module, because the server bundles those modules and they cannot depend on the test framework themselves.
Realms are built from the files in `lockhead/realm-config` (system property `lockhead.realmConfig`).

## Running the tests

From the repository root, with the module's dependencies already built and installed:

```bash
./mvnw -pl lockhead/tests test -Dskip.npm
./mvnw -pl lockhead/tests test -Dskip.npm -Dtest=TC_SSO_04_SsoAndBackchannelLogoutTest
./mvnw -pl lockhead/tests test -Dskip.npm -Dtest=BrowserLockheadFlowTest
./mvnw -Pspotless -pl lockhead/tests spotless:apply
```

## What the harness provides

`LockheadRealmConfig` builds the test realm from `../realm-config/base` with `$(env:...)` substitution and registers the two sample clients.
`SyntheticDirectoryGenerator` produces the synthetic `/org` and `/func` tree plus a staff, contractor, and `adm-` cohort.
`LockheadTestUsers` builds users with password, TOTP, and virtual WebAuthn authenticators and generates current TOTP codes.
`SampleBffApp` is the first (`app-portal`) and second (`app-docs`) sample application: authorization code with PKCE S256, `state` and `nonce`, server-side tokens behind an `HttpOnly` cookie, step-up with `acr_values=lockhead-phr&max_age=1800`, a back-channel logout endpoint, and JWKS caching.
`JwksCacheVerifier` verifies ID, access, and logout tokens against a JWKS cache that expires after 10 minutes and reloads once on an unknown `kid` (FR-SSO-13.02).
`LockheadEventAssertions` and `LockheadMailAssertions` read `LOCKHEAD_AUTH_EVENT` projections from user and admin events and caught emails from the mail server.

## How a card adds its tests

Put the test class in `src/test/java/org/keycloak/lockhead/tests/` next to the harness classes.
Name acceptance-scenario classes after their scenario id as `TC_SSO_NN_SlugTest`, for example `TC_SSO_04_SsoAndBackchannelLogoutTest` for TC-SSO-04, and assert the scenario from [testing.md](../wiki/testing.md) rather than the implementation.
Annotate server tests with `@KeycloakIntegrationTest`, request the realm with `@InjectRealm(config = LockheadRealmConfig.class)`, and create users through `LockheadTestUsers` so credentials and profile attributes stay reproducible.
Keep unit-level tests of the harness helpers in plain JUnit classes such as `SampleBffHarnessTest`; no mocking framework is allowed (repository rule in `tests/CLAUDE.md`).
Reuse `SampleBffApp.createPortalApp` and `createDocsApp` instead of registering new sample clients, and re-point the clients' redirect and back-channel logout URIs at the ephemeral `baseUrl()` of the started apps as `TC_SSO_04` does.
