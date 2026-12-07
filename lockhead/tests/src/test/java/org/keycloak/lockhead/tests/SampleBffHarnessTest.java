package org.keycloak.lockhead.tests;

import java.io.IOException;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.NoSuchAlgorithmException;
import java.security.PrivateKey;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.TimeUnit;
import java.util.function.Supplier;

import org.keycloak.common.VerificationException;
import org.keycloak.crypto.Algorithm;
import org.keycloak.jose.jwk.JSONWebKeySet;
import org.keycloak.jose.jwk.JWK;
import org.keycloak.jose.jwk.JWKBuilder;
import org.keycloak.jose.jws.JWSBuilder;
import org.keycloak.representations.AccessToken;
import org.keycloak.representations.AccessTokenResponse;
import org.keycloak.representations.IDToken;
import org.keycloak.representations.LogoutToken;
import org.keycloak.representations.idm.ClientRepresentation;
import org.keycloak.representations.idm.GroupRepresentation;
import org.keycloak.representations.idm.RealmRepresentation;
import org.keycloak.representations.idm.UserRepresentation;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.empty;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.greaterThan;
import static org.hamcrest.Matchers.hasItems;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.is;
import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.notNullValue;
import static org.hamcrest.Matchers.nullValue;
import static org.hamcrest.Matchers.startsWith;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * In-memory tests of the LH-012 test harness: PKCE S256, state/nonce validation, step-up URL,
 * JWKS caching with reload on unknown {@code kid} (FR-SSO-13.02), back-channel logout token
 * verification, and the synthetic directory generator.
 *
 * <p>All collaborators are hand-written fakes on real RSA keys and JWS signatures; no mocking framework is used
 * (repository rule) and no server is started.
 */
public class SampleBffHarnessTest {    public static final String ISSUER = "http://localhost:8080/realms/lockhead";

    private static final Instant T0 = Instant.parse("2026-12-07T10:00:00Z");

    private MutableClock clock;
    private TestKeys keys;
    private ScriptedTokenExchanger tokenExchanger;
    private JwksCacheVerifier verifier;
    private SampleBffApp app;

    @BeforeEach
    public void setUpHarness() {
        clock = new MutableClock(T0);
        keys = new TestKeys();
        tokenExchanger = new ScriptedTokenExchanger();
        verifier = new JwksCacheVerifier(keys::jwks, JwksCacheVerifier.DEFAULT_CACHE_TTL, clock);
        app = new SampleBffApp(
                LockheadRealmConfig.APP_PORTAL_CLIENT_ID,
                LockheadRealmConfig.APP_PORTAL_SECRET,
                ISSUER,
                LockheadRealmConfig.APP_PORTAL_DEFAULT_BASE_URL,
                tokenExchanger,
                verifier,
                clock);
    }

    //
    // PKCE S256 (SRS 3.4)
    //

    @Test
    public void pkceS256MatchesRfc7636AppendixB() {
        String codeVerifier = "dBjftJeZ4CVP-mB92K27uhbUJU1p1r_wW1gFWFOEjXk";
        assertThat(SampleBffApp.computePkceS256Challenge(codeVerifier),
                is("E9Melhoa2OwvFrEMTJguCHaoeK1t8URWbuGJSstw-cM"));
    }

    @Test
    public void authorizationRequestCarriesPkceS256StateAndNonce() {
        SampleBffApp.PendingAuthRequest pending = app.beginAuthorization(null, null);

        assertThat(pending.state().length(), greaterThan(16));
        assertThat(pending.nonce().length(), greaterThan(16));
        assertThat(pending.codeChallenge(), is(SampleBffApp.computePkceS256Challenge(pending.codeVerifier())));

        String url = pending.authorizationUrl();
        assertThat(url, startsWith(ISSUER + "/protocol/openid-connect/auth?"));
        Map<String, String> query = SampleBffApp.parseQuery(url.substring(url.indexOf('?')));
        assertThat(query.get("response_type"), is("code"));
        assertThat(query.get("client_id"), is(LockheadRealmConfig.APP_PORTAL_CLIENT_ID));
        assertThat(query.get("redirect_uri"), is("http://localhost:8581/app-portal/callback"));
        assertThat(query.get("scope"), is("openid"));
        assertThat(query.get("state"), is(pending.state()));
        assertThat(query.get("nonce"), is(pending.nonce()));
        assertThat(query.get("code_challenge"), is(pending.codeChallenge()));
        assertThat(query.get("code_challenge_method"), is("S256"));
        assertThat("step-up must be opt-in only", url.contains("acr_values="), is(false));
    }

    //
    // Step-up URL (SRS 3.4, TC-SSO-24 baseline)
    //

    @Test
    public void stepUpUrlRequestsLockheadPhrWithMaxAge1800() {
        SampleBffApp.PendingAuthRequest pending = app.beginStepUpAuthorization();

        assertThat(pending.requiredAcr(), is(SampleBffApp.STEP_UP_ACR));
        assertThat(SampleBffApp.STEP_UP_ACR, is("lockhead-phr"));
        assertThat(pending.maxAgeSeconds(), is(1800));

        Map<String, String> query = SampleBffApp.parseQuery(pending.authorizationUrl().substring(
                pending.authorizationUrl().indexOf('?')));
        assertThat(query.get("acr_values"), is("lockhead-phr"));
        assertThat(query.get("max_age"), is("1800"));
    }

    @Test
    public void stepUpEndpointRedirectsWhenSessionAcrTooLowAndSatisfiesAfterReauth() {
        SampleBffApp.BffResponse anon = app.handle(SampleBffApp.BffRequest.get("/app-portal/step-up", null, null));
        assertThat(anon.status(), is(302));
        assertThat(anon.header("Location"), startsWith(ISSUER + "/protocol/openid-connect/auth"));
        assertThat(anon.header("Location"), containsString("acr_values=lockhead-phr"));
        assertThat(anon.header("Location"), containsString("max_age=1800"));

        String sessionCookie = completeCallbackWithAcr(app, "lockhead-phr", "sid-sso-1");

        SampleBffApp.BffResponse satisfied = app.handle(SampleBffApp.BffRequest.get(
                "/app-portal/step-up", null, sessionCookie));
        assertThat("step-up is satisfied once the session acr matches", satisfied.status(), is(not(302)));
        assertThat(satisfied.body(), containsString("\"step_up_satisfied\":true"));
        assertThat(satisfied.body(), containsString("\"acr\":\"lockhead-phr\""));
    }

    //
    // state / nonce validation (SRS 3.4)
    //

    @Test
    public void callbackRejectsUnknownAndReplayedStateButAcceptsValidOneOnce() {
        SampleBffApp.PendingAuthRequest pending = app.beginAuthorization(null, null);
        tokenExchanger.successResponse = tokenPair("sid-sso-2", pending.nonce(), null);

        SampleBffApp.BffResponse unknownState = app.handle(SampleBffApp.BffRequest.get(
                "/app-portal/callback", "code=xyz&state=forged-state", null));
        assertThat(unknownState.status(), is(400));
        assertThat(unknownState.body(), containsString("invalid_or_replayed_state"));

        SampleBffApp.BffResponse missing = app.handle(SampleBffApp.BffRequest.get("/app-portal/callback", "code=xyz", null));
        assertThat(missing.status(), is(400));
        assertThat(missing.body(), containsString("missing_code_or_state"));

        String callbackQuery = "code=auth-code-1&state=" + pending.state();
        SampleBffApp.BffResponse ok = app.handle(SampleBffApp.BffRequest.get("/app-portal/callback", callbackQuery, null));
        assertThat(ok.status(), is(200));
        assertThat(ok.body(), containsString("\"authenticated\":true"));
        assertThat(ok.body(), containsString("\"employee_id\":\"EMP-0001\""));
        assertThat(ok.header("Set-Cookie"), containsString("HttpOnly"));
        assertThat(ok.header("Set-Cookie"), containsString("Secure"));
        assertThat(ok.header("Set-Cookie"), containsString("SameSite=Lax"));

        assertThat("the authorization code must be exchanged exactly once with the PKCE verifier",
                tokenExchanger.lastRequest.code(), is("auth-code-1"));
        assertThat(tokenExchanger.lastRequest.codeVerifier(), is(pending.codeVerifier()));
        assertThat(tokenExchanger.lastRequest.redirectUri(), is("http://localhost:8581/app-portal/callback"));

        SampleBffApp.BffResponse replay = app.handle(SampleBffApp.BffRequest.get("/app-portal/callback", callbackQuery, null));
        assertThat(replay.status(), is(400));
        assertThat(replay.body(), containsString("invalid_or_replayed_state"));
    }

    @Test
    public void callbackRejectsIdTokenWithWrongNonce() {
        SampleBffApp.PendingAuthRequest pending = app.beginAuthorization(null, null);
        tokenExchanger.successResponse = tokenPair("sid-sso-3", "attacker-nonce", null);

        SampleBffApp.BffResponse response = app.handle(SampleBffApp.BffRequest.get(
                "/app-portal/callback", "code=auth-code-2&state=" + pending.state(), null));
        assertThat(response.status(), is(401));
        assertThat(response.body(), containsString("invalid_token"));
        assertThat("no session may be created on nonce mismatch", app.activeSessionCount(), is(0));
    }

    //
    // JWKS cache: 10-minute TTL and single reload on unknown kid (FR-SSO-13.02)
    //

    @Test
    public void jwksIsCachedForTenMinutes() throws VerificationException {
        verifier.verifyIdToken(signedIdToken(TestKeys.ACTIVE_KID, "sid-sso-4", "n-1", null),
                ISSUER, LockheadRealmConfig.APP_PORTAL_CLIENT_ID, "n-1", null);
        assertThat(verifier.fetchCount(), is(1));

        clock.advance(Duration.ofMinutes(9));
        verifier.verifyIdToken(signedIdToken(TestKeys.ACTIVE_KID, "sid-sso-4", "n-1", null),
                ISSUER, LockheadRealmConfig.APP_PORTAL_CLIENT_ID, "n-1", null);
        assertThat("cache is still fresh after 9 minutes", verifier.fetchCount(), is(1));

        clock.advance(Duration.ofMinutes(1));
        verifier.verifyIdToken(signedIdToken(TestKeys.ACTIVE_KID, "sid-sso-4", "n-1", null),
                ISSUER, LockheadRealmConfig.APP_PORTAL_CLIENT_ID, "n-1", null);
        assertThat("cache must reload after the 10-minute TTL", verifier.fetchCount(), is(2));
    }

    @Test
    public void unknownKidTriggersASingleReloadAndPicksUpRotatedKey() throws VerificationException {
        verifier.verifyIdToken(signedIdToken(TestKeys.ACTIVE_KID, "sid-sso-5", "n-2", null),
                ISSUER, LockheadRealmConfig.APP_PORTAL_CLIENT_ID, "n-2", null);
        assertThat(verifier.fetchCount(), is(1));

        keys.rotateToNewKey();
        String rotated = signedIdToken(TestKeys.NEW_KID, "sid-sso-5", "n-3", null);
        verifier.verifyIdToken(rotated, ISSUER, LockheadRealmConfig.APP_PORTAL_CLIENT_ID, "n-3", null);

        assertThat("exactly one reload is performed for an unknown kid", verifier.fetchCount(), is(2));
        assertThat(verifier.resolveKey(TestKeys.NEW_KID, Algorithm.RS256).getKid(), is(TestKeys.NEW_KID));

        clock.advance(Duration.ofMinutes(11));
        verifier.verifyIdToken(signedIdToken(TestKeys.NEW_KID, "sid-sso-5", "n-3", null),
                ISSUER, LockheadRealmConfig.APP_PORTAL_CLIENT_ID, "n-3", null);
        assertThat("regular TTL reloads continue after rotation", verifier.fetchCount(), is(3));
    }

    @Test
    public void stillUnknownKidFailsAfterASingleReload() {
        try {
            verifier.verifyIdToken(signedIdToken(TestKeys.ACTIVE_KID, "sid-sso-6", "n-known", null),
                    ISSUER, LockheadRealmConfig.APP_PORTAL_CLIENT_ID, "n-known", null);
        } catch (VerificationException impossibleForAKnownKey) {
            throw new AssertionError(impossibleForAKnownKey);
        }
        assertThat(verifier.fetchCount(), is(1));

        String idToken = signedIdToken("kid-attacker", "sid-sso-6", "n-4", null);
        VerificationException e = assertThrows(VerificationException.class,
                () -> verifier.verifyIdToken(idToken, ISSUER, LockheadRealmConfig.APP_PORTAL_CLIENT_ID, "n-4", null));
        assertThat(e.getMessage(), containsString("kid-attacker"));
        assertThat("initial load plus exactly one unknown-kid reload", verifier.fetchCount(), is(2));
    }

    @Test
    public void tamperedSignatureIsRejected() {
        String idToken = signedIdToken(TestKeys.ACTIVE_KID, "sid-sso-7", "n-5", null);
        String forged = idToken.substring(0, idToken.length() - 4) + "AAAA";
        assertThrows(VerificationException.class,
                () -> verifier.verifyIdToken(forged, ISSUER, LockheadRealmConfig.APP_PORTAL_CLIENT_ID, "n-5", null));
    }

    //
    // Back-channel logout token verification (SRS 3.4, TC-SSO-04 baseline)
    //

    @Test
    public void backchannelLogoutInvalidatesMatchingSession() throws Exception {
        String sessionCookie = completeCallbackWithAcr(app, "external", "sid-shared");
        assertThat(app.activeSessionCount(), is(1));

        SampleBffApp.BffResponse response = performBackchannelLogout(
                app, signedLogoutToken(TestKeys.ACTIVE_KID, "jti-1", "sid-shared", null, true));
        assertThat(response.status(), is(200));
        assertThat(response.body(), containsString("logged_out"));
        assertThat("the session identified by sid must be removed", app.activeSessionCount(), is(0));
        assertThat(app.getSession(sessionCookie.replace(app.sessionCookieName() + "=", "")), equalTo(java.util.Optional.empty()));
        assertThat(app.recordedLogoutTokens(), hasSize(1));
        assertThat(app.recordedLogoutTokens().get(0).getSid(), is("sid-shared"));
        assertThat("queue must yield the recorded token", app.pollLogoutToken(10, TimeUnit.MILLISECONDS), notNullValue());
        assertThat("queue is drained", app.pollLogoutToken(0, TimeUnit.MILLISECONDS), nullValue());
    }

    @Test
    public void backchannelLogoutRejectsReplayInvalidSignatureNonceAndMissingEvents() {
        completeCallbackWithAcr(app, "external", "sid-shared-2");
        String logoutToken = signedLogoutToken(TestKeys.ACTIVE_KID, "jti-2", "sid-shared-2", null, true);

        SampleBffApp.BffResponse ok = performBackchannelLogout(app, logoutToken);
        assertThat(ok.status(), is(200));

        SampleBffApp.BffResponse replay = performBackchannelLogout(app, logoutToken);
        assertThat(replay.status(), is(400));
        assertThat(replay.body(), containsString("replayed_logout_token"));

        String wrongKey = signedLogoutToken("kid-unrotated-attacker", "jti-3", "sid-shared-2", null, true);
        SampleBffApp.BffResponse badSignature = performBackchannelLogout(app, wrongKey);
        assertThat(badSignature.status(), is(400));
        assertThat(badSignature.body(), containsString("invalid_logout_token"));

        String withNonce = signedLogoutToken(TestKeys.ACTIVE_KID, "jti-4", "sid-shared-2", "n-8", true);
        SampleBffApp.BffResponse nonceRejected = performBackchannelLogout(app, withNonce);
        assertThat(nonceRejected.status(), is(400));
        assertThat("logout tokens must not carry a nonce claim", nonceRejected.body(), containsString("invalid_logout_token"));

        String noEvents = signedLogoutToken(TestKeys.ACTIVE_KID, "jti-5", "sid-shared-2", null, false);
        SampleBffApp.BffResponse eventsRejected = performBackchannelLogout(app, noEvents);
        assertThat(eventsRejected.status(), is(400));
        assertThat("the backchannel-logout events claim is mandatory", eventsRejected.body(), containsString("invalid_logout_token"));
    }

    @Test
    public void backchannelLogoutRequiresPostAndToken() {
        SampleBffApp.BffResponse getMethod = app.handle(SampleBffApp.BffRequest.get("/app-portal/backchannel-logout", null, null));
        assertThat(getMethod.status(), is(405));

        SampleBffApp.BffResponse missing = performBackchannelLogout(app, null);
        assertThat(missing.status(), is(400));
        assertThat(missing.body(), containsString("missing_logout_token"));
    }

    //
    // SyntheticDirectoryGenerator and realm configuration (SRS 12.1, LH-012)
    //

    @Test
    public void groupTreeCoversOrgAndFuncHierarchy() {
        List<GroupRepresentation> tree = SyntheticDirectoryGenerator.generateGroupTree();
        assertThat(tree, hasSize(2));
        assertThat(tree.get(0).getName(), is("org"));
        assertThat(tree.get(1).getName(), is("func"));

        Set<String> paths = flattenGroupPaths(tree);
        assertThat("5-level /org units exist", paths, hasItems(
                SyntheticDirectoryGenerator.ORG_ENGINEERING_PLATFORM,
                SyntheticDirectoryGenerator.ORG_FINANCE_TREASURY,
                SyntheticDirectoryGenerator.ORG_IT_SECURITY_IAM,
                SyntheticDirectoryGenerator.ORG_HR_OPERATIONS));
        assertThat("/org holds 13 units across at most 5 levels",
                paths.stream().filter(p -> p.startsWith("/org/")).count(), is(13L));
        assertThat("functional groups exist", paths, hasItems(
                SyntheticDirectoryGenerator.GROUP_PASSKEY_REQUIRED,
                SyntheticDirectoryGenerator.GROUP_CONTRACTORS,
                SyntheticDirectoryGenerator.GROUP_FINANCE_APPROVERS,
                SyntheticDirectoryGenerator.GROUP_ONCALL));
        assertThat("every group carries an org_unit_code or description",
                flattenGroups(tree).stream().allMatch(g -> g.getAttributes() != null
                        && (g.getAttributes().containsKey("org_unit_code") || g.getAttributes().containsKey("description"))),
                is(true));
    }

    @Test
    public void cohortIsDeterministicUniqueAndComplete() {
        LocalDate reference = LocalDate.of(2026, 12, 7);
        List<SyntheticDirectoryGenerator.SyntheticUserSpec> cohort =
                SyntheticDirectoryGenerator.generateCohort(3, 2, 1, reference);
        assertThat(cohort, hasSize(3 + 2 + 1 + 4));

        assertThat("regenerating with the same inputs yields the same cohort",
                SyntheticDirectoryGenerator.generateCohort(3, 2, 1, reference), is(cohort));

        Set<String> usernames = new LinkedHashSet<>();
        Set<String> employeeIds = new LinkedHashSet<>();
        for (SyntheticDirectoryGenerator.SyntheticUserSpec user : cohort) {
            usernames.add(user.username());
            employeeIds.add(user.employeeId());
            assertThat(user.email(), is(user.username() + "@" + SyntheticDirectoryGenerator.EMAIL_DOMAIN));
        }
        assertThat("usernames are unique", usernames, hasSize(cohort.size()));
        assertThat("employee ids are unique", employeeIds, hasSize(cohort.size()));

        SyntheticDirectoryGenerator.SyntheticUserSpec contractor = cohort.stream()
                .filter(u -> u.username().startsWith("contractor.")).findFirst().orElseThrow();
        assertThat("contractors carry a sponsor and a bounded expiry", contractor.sponsorEmployeeId(), notNullValue());
        assertThat(contractor.expiresAt(), is(reference.plusDays(90).toString()));
        assertThat(contractor.realmRoles(), hasItems("contractor"));

        assertThat("only adm- accounts hold iam roles",
                cohort.stream().filter(u -> u.realmRoles().stream().anyMatch(r -> r.startsWith("iam.")))
                        .allMatch(u -> u.username().startsWith("adm-")),
                is(true));
        assertThat("no synthetic email leaves the synthetic domain",
                cohort.stream().allMatch(u -> u.email().endsWith("@" + SyntheticDirectoryGenerator.EMAIL_DOMAIN)),
                is(true));
    }

    @Test
    public void userRepresentationCarriesProfileAttributesAndCredentials() {
        SyntheticDirectoryGenerator.SyntheticUserSpec spec = SyntheticDirectoryGenerator.staffUser(1);
        UserRepresentation user = spec.toUserRepresentation();

        assertThat(user.isEnabled(), is(true));
        assertThat(user.isEmailVerified(), is(true));
        assertThat(user.getUsername(), is("staff.001"));
        assertThat(user.getAttributes().get("employee_id"), is(List.of(spec.employeeId())));
        assertThat(user.getAttributes().get("org_unit_code"), is(List.of("ORG-OPS-ENG-PLT")));
        assertThat(user.getAttributes().get("account_type"), is(List.of("employee")));
        assertThat(user.getAttributes().get("source"), is(List.of("manual")));
        assertThat(user.getAttributes().get("locale"), notNullValue());
        assertThat(user.getGroups(), hasItems(SyntheticDirectoryGenerator.ORG_ENGINEERING_PLATFORM));
        assertThat(user.getRealmRoles(), hasItems("staff"));
        assertThat("password credential present", user.getCredentials().stream()
                .anyMatch(c -> SyntheticDirectoryGenerator.DEFAULT_PASSWORD.equals(c.getValue())), is(true));

        assertThat("deterministic TOTP secret matches LockheadTestUsers",
                spec.totpSecret(), is(LockheadTestUsers.totpSecretFor(spec.username())));
        assertThat("TOTP generation produces a 6-digit code",
                LockheadTestUsers.generateTotp(spec.username()).matches("^\\d{6}$"), is(true));
    }

    @Test
    public void realmConfigBuildsBaselineRepresentationWithSampleClients() {
        RealmRepresentation realm = LockheadRealmConfig.loadBaselineRealm();
        List<String> clientIds = realm.getClients().stream().map(ClientRepresentation::getClientId).toList();
        assertThat(clientIds, hasItems(LockheadRealmConfig.APP_PORTAL_CLIENT_ID, LockheadRealmConfig.APP_DOCS_CLIENT_ID));

        ClientRepresentation portal = realm.getClients().stream()
                .filter(c -> LockheadRealmConfig.APP_PORTAL_CLIENT_ID.equals(c.getClientId()))
                .findFirst().orElseThrow();
        assertThat("PKCE S256 is enforced on the sample client", portal.getAttributes()
                .get(org.keycloak.protocol.oidc.OIDCConfigAttributes.PKCE_CODE_CHALLENGE_METHOD), is("S256"));
        assertThat(portal.getRedirectUris(), is(List.of(LockheadRealmConfig.APP_PORTAL_DEFAULT_BASE_URL + "/callback")));
        assertThat(portal.getAttributes().get(org.keycloak.protocol.oidc.OIDCConfigAttributes.BACKCHANNEL_LOGOUT_URL),
                is(LockheadRealmConfig.APP_PORTAL_DEFAULT_BASE_URL + "/backchannel-logout"));

        assertThat("synthetic users are seeded", realm.getUsers(), not(empty()));
        assertThat("group tree is imported", realm.getGroups(), hasSize(2));
        assertThat("client policies are imported", realm.getParsedClientPolicies().getPolicies(), not(empty()));
    }

    //
    // helpers and fakes (hand-written, no mocking framework)
    //

    private SampleBffApp.BffResponse performBackchannelLogout(SampleBffApp target, String rawLogoutToken) {
        String form = rawLogoutToken == null ? ""
                : "logout_token=" + java.net.URLEncoder.encode(rawLogoutToken, java.nio.charset.StandardCharsets.UTF_8);
        return target.handle(SampleBffApp.BffRequest.postForm("/app-portal/backchannel-logout", form, null));
    }

    /**
     * Drives a full in-memory callback and returns the {@code Cookie} header value of the created session.
     */
    private String completeCallbackWithAcr(SampleBffApp target, String acr, String sid) {
        SampleBffApp.PendingAuthRequest pending = target.beginAuthorization(null, null);
        tokenExchanger.successResponse = tokenPair(sid, pending.nonce(), acr);
        String query = "code=code-" + System.nanoTime() + "&state=" + pending.state();
        SampleBffApp.BffResponse response = target.handle(SampleBffApp.BffRequest.get(
                "/app-portal/callback", query, null));
        assertThat(response.status(), is(200));
        return target.extractSessionCookieFromResponse(response)
                .map(value -> target.sessionCookieName() + "=" + value)
                .orElseThrow(() -> new AssertionError("callback did not set a session cookie"));
    }

    private String signedIdToken(String kid, String sid, String nonce, String acr) {
        long now = clock.instant().getEpochSecond();
        IDToken token = new IDToken();
        token.id("id-" + nonce);
        token.issuer(ISSUER);
        token.audience(LockheadRealmConfig.APP_PORTAL_CLIENT_ID);
        token.subject("sub-user-1");
        token.exp(now + 300);
        token.iat(now);
        token.setNonce(nonce);
        token.setSessionId(sid);
        token.setAcr(acr);
        token.setPreferredUsername("staff.001");
        token.setOtherClaims("employee_id", "EMP-0001");
        return sign(token, kid);
    }

    private String signedAccessToken(String kid) {
        long now = clock.instant().getEpochSecond();
        AccessToken token = new AccessToken();
        token.issuer(ISSUER);
        token.audience(LockheadRealmConfig.APP_PORTAL_CLIENT_ID);
        token.subject("sub-user-1");
        token.exp(now + 300);
        token.iat(now);
        return sign(token, kid);
    }

    private String signedLogoutToken(String kid, String jti, String sid, String nonce, boolean includeEvents) {
        long now = clock.instant().getEpochSecond();
        LogoutToken token = new LogoutToken();
        token.id(jti);
        token.issuer(ISSUER);
        token.audience(LockheadRealmConfig.APP_PORTAL_CLIENT_ID);
        token.subject("sub-user-1");
        token.exp(now + 120);
        token.iat(now);
        token.setSid(sid);
        if (includeEvents) {
            token.putEvents(JwksCacheVerifier.BACKCHANNEL_LOGOUT_EVENT, Map.of());
        }
        if (nonce != null) {
            token.setOtherClaims("nonce", nonce);
        }
        return sign(token, kid);
    }

    private String sign(Object token, String kid) {
        return new JWSBuilder().kid(kid).type("JWT").jsonContent(token).rsa256(keys.privateKeyFor(kid));
    }

    private AccessTokenResponse tokenPair(String sid, String nonce, String acr) {
        AccessTokenResponse response = new AccessTokenResponse();
        response.setIdToken(signedIdToken(TestKeys.ACTIVE_KID, sid, nonce, acr));
        response.setToken(signedAccessToken(TestKeys.ACTIVE_KID));
        response.setRefreshToken("opaque-refresh-" + System.nanoTime());
        response.setTokenType("Bearer");
        response.setExpiresIn(300);
        return response;
    }

    private static Set<String> flattenGroupPaths(List<GroupRepresentation> groups) {
        Set<String> paths = new LinkedHashSet<>();
        for (GroupRepresentation group : groups) {
            paths.add(group.getPath());
            if (group.getSubGroups() != null) {
                paths.addAll(flattenGroupPaths(group.getSubGroups()));
            }
        }
        return paths;
    }

    private static List<GroupRepresentation> flattenGroups(List<GroupRepresentation> groups) {
        List<GroupRepresentation> all = new ArrayList<>();
        for (GroupRepresentation group : groups) {
            all.add(group);
            if (group.getSubGroups() != null) {
                all.addAll(flattenGroups(group.getSubGroups()));
            }
        }
        return all;
    }

    /** RSA key set whose published JWKS content can rotate between calls (simulates realm key rotation). */
    private static final class TestKeys implements Supplier<JSONWebKeySet> {

        static final String ACTIVE_KID = "kid-active";
        static final String NEW_KID = "kid-new";

        private final KeyPairGenerator generator;
        private final Map<String, KeyPair> publishedKeys = new LinkedHashMap<>();
        private final Map<String, KeyPair> signingKeys = new LinkedHashMap<>();

        TestKeys() {
            try {
                generator = KeyPairGenerator.getInstance("RSA");
                generator.initialize(2048);
            } catch (NoSuchAlgorithmException e) {
                throw new IllegalStateException(e);
            }
            KeyPair active = generate();
            publishedKeys.put(ACTIVE_KID, active);
            signingKeys.put(ACTIVE_KID, active);
        }

        void rotateToNewKey() {
            KeyPair rotated = generate();
            publishedKeys.put(NEW_KID, rotated);
            signingKeys.put(NEW_KID, rotated);
        }

        PrivateKey privateKeyFor(String kid) {
            return signingKeys.computeIfAbsent(kid, ignored -> generate()).getPrivate();
        }

        @Override
        public JSONWebKeySet get() {
            throw new UnsupportedOperationException("use jwks()");
        }

        JSONWebKeySet jwks() {
            List<JWK> jwkList = new ArrayList<>();
            for (Map.Entry<String, KeyPair> entry : publishedKeys.entrySet()) {
                jwkList.add(JWKBuilder.create()
                        .kid(entry.getKey())
                        .algorithm(Algorithm.RS256)
                        .rs256(entry.getValue().getPublic()));
            }
            JSONWebKeySet keySet = new JSONWebKeySet();
            keySet.setKeys(jwkList.toArray(JWK[]::new));
            return keySet;
        }

        private KeyPair generate() {
            return generator.generateKeyPair();
        }
    }

    /** Hand-written scripted token exchanger (no mocking framework). */
    private static final class ScriptedTokenExchanger implements SampleBffApp.TokenExchanger {

        AccessTokenResponse successResponse;
        IOException failure;
        SampleBffApp.CodeExchangeRequest lastRequest;

        @Override
        public AccessTokenResponse exchangeCode(SampleBffApp.CodeExchangeRequest request) throws IOException {
            this.lastRequest = request;
            if (failure != null) {
                throw failure;
            }
            return successResponse;
        }
    }

    /** Clock whose instant can be advanced to exercise JWKS cache TTL behaviour. */
    private static final class MutableClock extends Clock {

        private Instant instant;

        MutableClock(Instant start) {
            this.instant = start;
        }

        void advance(Duration duration) {
            instant = instant.plus(duration);
        }

        @Override
        public ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return this;
        }

        @Override
        public Instant instant() {
            return instant;
        }
    }
}
