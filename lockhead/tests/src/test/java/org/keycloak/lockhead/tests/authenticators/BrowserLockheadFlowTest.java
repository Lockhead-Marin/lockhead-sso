package org.keycloak.lockhead.tests.authenticators;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import org.keycloak.events.EventType;
import org.keycloak.lockhead.authenticators.LockheadAcr;
import org.keycloak.models.utils.TimeBasedOTP;
import org.keycloak.representations.IDToken;
import org.keycloak.representations.idm.AuthenticationExecutionInfoRepresentation;
import org.keycloak.representations.idm.ClientRepresentation;
import org.keycloak.representations.idm.ClientScopeRepresentation;
import org.keycloak.representations.idm.EventRepresentation;
import org.keycloak.representations.idm.ProtocolMapperRepresentation;
import org.keycloak.representations.idm.RealmRepresentation;
import org.keycloak.testframework.annotations.InjectEvents;
import org.keycloak.testframework.annotations.InjectRealm;
import org.keycloak.testframework.annotations.KeycloakIntegrationTest;
import org.keycloak.testframework.events.Events;
import org.keycloak.testframework.oauth.DefaultOAuthClientConfiguration;
import org.keycloak.testframework.oauth.OAuthClient;
import org.keycloak.testframework.oauth.annotations.InjectOAuthClient;
import org.keycloak.testframework.realm.AuthenticationExecutionExportBuilder;
import org.keycloak.testframework.realm.AuthenticationFlowBuilder;
import org.keycloak.testframework.realm.ClientBuilder;
import org.keycloak.testframework.realm.ClientConfig;
import org.keycloak.testframework.realm.ManagedRealm;
import org.keycloak.testframework.realm.RealmBuilder;
import org.keycloak.testframework.realm.RealmConfig;
import org.keycloak.testframework.realm.UserBuilder;
import org.keycloak.testframework.ui.annotations.InjectPage;
import org.keycloak.testframework.ui.annotations.InjectWebDriver;
import org.keycloak.testframework.ui.page.LoginPage;
import org.keycloak.testframework.ui.page.LoginTotpPage;
import org.keycloak.testframework.ui.page.SelectAuthenticatorPage;
import org.keycloak.testframework.ui.webdriver.ManagedWebDriver;
import org.keycloak.tests.webauthn.authenticators.DefaultVirtualAuthOptions;
import org.keycloak.tests.webauthn.authenticators.VirtualAuthenticatorManager;
import org.keycloak.tests.webauthn.page.WebAuthnErrorPage;
import org.keycloak.tests.webauthn.page.WebAuthnLoginPage;
import org.keycloak.tests.webauthn.page.WebAuthnRegisterPage;
import org.keycloak.testsuite.util.oauth.AccessTokenResponse;
import org.keycloak.testsuite.util.oauth.AuthorizationEndpointResponse;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.openqa.selenium.By;
import org.openqa.selenium.JavascriptExecutor;
import org.openqa.selenium.WebElement;

import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.empty;
import static org.hamcrest.Matchers.everyItem;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.in;
import static org.hamcrest.Matchers.is;
import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.notNullValue;
import static org.hamcrest.Matchers.nullValue;

/**
 * LH-005 acceptance: TC-SSO-01, 02, 05 and 24 (lockhead/wiki/testing.md) against the flow in lockhead/realm-config/flows.
 * Passkeys are enrolled through a test-only client whose browser flow is password only, so that each user's TOTP code
 * is used at most once (Keycloak refuses a code reused within its window).
 */
@KeycloakIntegrationTest
public class BrowserLockheadFlowTest {

    static final String PASSKEY_GROUP = "/func/passkey-required";
    static final String PASSWORD = "Lockhead-test-password-1";
    static final String ENROL_CLIENT = "enrol-app";
    static final String ENROL_FLOW_ID = "0a1b2c3d-0000-4000-8000-000000000005";

    /** Deployment variables of lockhead/realm-config with development values (dev/compose.yaml). */
    static final Map<String, String> ENV = Map.of("LOCKHEAD_REALM", "lockhead", "LOCKHEAD_WEBAUTHN_RP_ID", "localhost",
            "LOCKHEAD_SMTP_HOST", "localhost", "LOCKHEAD_SMTP_FROM", "no-reply@example.test");

    @InjectRealm(config = LockheadRealm.class)
    ManagedRealm realm;

    @InjectOAuthClient(config = SampleApp.class)
    OAuthClient oauth;

    @InjectEvents
    Events events;

    @InjectWebDriver
    ManagedWebDriver driver;

    @InjectPage
    LoginPage loginPage;

    @InjectPage
    LoginTotpPage totpPage;

    @InjectPage
    SelectAuthenticatorPage selectPage;

    @InjectPage
    WebAuthnLoginPage webAuthnLoginPage;

    @InjectPage
    WebAuthnRegisterPage webAuthnRegisterPage;

    @InjectPage
    WebAuthnErrorPage webAuthnErrorPage;

    VirtualAuthenticatorManager authenticators;

    @BeforeEach
    void virtualAuthenticator() {
        authenticators = new VirtualAuthenticatorManager(driver.driver());
        authenticators.useAuthenticator(DefaultVirtualAuthOptions.PASSKEYS.getOptions());
        clearBrowserSession();
        events.clear();
    }

    @AfterEach
    void removeVirtualAuthenticator() {
        driver.open("about:blank");
        authenticators.removeAuthenticator();
    }

    /** TC-SSO-01: accountant, password plus passkey; token acr lockhead-phr, amr pwd and hwk; LOGIN event. */
    @Test
    void accountantLogsInWithPasswordAndPasskey() {
        enrolPasskey("acct.one");

        oauth.openLoginForm();
        loginPage.fillLogin("acct.one", PASSWORD);
        loginPage.submit();
        webAuthnLoginPage.assertCurrent();
        webAuthnLoginPage.clickAuthenticate();

        IDToken token = tokens();
        assertThat(token.getAcr(), is(LockheadAcr.PHR));
        assertThat(amr(token), containsInAnyOrder("pwd", "hwk"));
        assertThat(loginEvents("acct.one"), not(empty()));
    }

    /** TC-SSO-02: staff uses TOTP; "try another way" lists only second factors at or above lockhead-mfa. */
    @Test
    void staffUsesTotpAndAnotherWayListsOnlySecondFactors() {
        enrolPasskey("staff.one");

        oauth.openLoginForm();
        loginPage.fillLogin("staff.one", PASSWORD);
        loginPage.submit();
        totpPage.assertCurrent();
        clickTryAnotherWay();

        selectPage.assertCurrent();
        Set<String> offered = offeredAuthenticators();
        assertThat(offered, hasItem("auth-otp-form"));
        assertThat(offered, hasItem("webauthn-authenticator-passwordless"));
        assertThat(offered, everyItem(is(in(Set.of("auth-otp-form", "webauthn-authenticator", "webauthn-authenticator-passwordless")))));

        selectExecution("auth-otp-form");
        totpPage.assertCurrent();
        totpPage.login(new TimeBasedOTP().generateTOTP(totpSecret("staff.one")));

        IDToken token = tokens();
        assertThat(token.getAcr(), is(LockheadAcr.MFA));
        assertThat(amr(token), containsInAnyOrder("pwd", "otp"));
    }

    /** lockhead-pwd is internal only: a client asking for it still gets a second factor. */
    @Test
    void passwordOnlyAcrStillRequiresSecondFactor() {
        oauth.loginForm().param("acr_values", LockheadAcr.PWD).open();
        loginPage.fillLogin("staff.three", PASSWORD);
        loginPage.submit();
        totpPage.assertCurrent();
        assertNoCode();
    }

    /** TC-SSO-05: an accountant is never offered TOTP, and a crafted POST of a valid TOTP code is refused. */
    @Test
    void accountantCannotUseTotpEvenWithCraftedPost() {
        enrolPasskey("acct.two");

        oauth.openLoginForm();
        loginPage.fillLogin("acct.two", PASSWORD);
        loginPage.submit();
        webAuthnLoginPage.assertCurrent();
        assertThat(pageId(), not(is(totpPage.getExpectedPageId())));
        if (!driver.driver().findElements(By.id("try-another-way")).isEmpty()) {
            clickTryAnotherWay();
            assertThat(offeredAuthenticators(), everyItem(is(in(Set.of("webauthn-authenticator", "webauthn-authenticator-passwordless")))));
        }

        // Post the TOTP execution with a valid code to the current login action URL, as a crafted request would.

        String otpExecution = executionId("lockhead mfa", "auth-otp-form");
        String code = new TimeBasedOTP().generateTOTP(totpSecret("acct.two"));
        ((JavascriptExecutor) driver.driver()).executeScript(
                "var src = document.querySelector('form[action*=\"login-actions/authenticate\"]');"
                        + "var f = document.createElement('form'); f.method = 'post'; f.action = src.action;"
                        + "[['authenticationExecution', arguments[0]], ['otp', arguments[1]]].forEach(function (p) {"
                        + "  var i = document.createElement('input'); i.type = 'hidden'; i.name = p[0]; i.value = p[1]; f.appendChild(i); });"
                        + "document.body.appendChild(f); f.submit();",
                otpExecution, code);

        assertNoCode();
        assertThat(loginEvents("acct.two"), empty());
    }

    /** TC-SSO-05: an accountant without a passkey cannot finish login with TOTP. */
    @Test
    void accountantWithoutPasskeyGetsNoAccess() {
        oauth.openLoginForm();
        loginPage.fillLogin("acct.three", PASSWORD);
        loginPage.submit();

        assertThat(pageId(), not(is(totpPage.getExpectedPageId())));
        assertNoCode();
        assertThat(loginEvents("acct.three"), empty());
    }

    /** TC-SSO-24: a TOTP-only session hitting a client that requests lockhead-phr is forced to passkey (step-up). */
    @Test
    void totpSessionStepsUpToPasskey() {
        enrolPasskey("staff.two");

        oauth.openLoginForm();
        loginPage.fillLogin("staff.two", PASSWORD);
        loginPage.submit();
        totpPage.assertCurrent();
        totpPage.login(new TimeBasedOTP().generateTOTP(totpSecret("staff.two")));
        IDToken first = tokens();
        assertThat(first.getAcr(), is(LockheadAcr.MFA));

        oauth.loginForm().param("acr_values", LockheadAcr.PHR).maxAge(1800).open();
        webAuthnLoginPage.assertCurrent();
        assertThat(loginPage.isPasswordInputPresent(), is(false));
        webAuthnLoginPage.clickAuthenticate();

        IDToken stepUp = tokens();
        assertThat(stepUp.getAcr(), is(LockheadAcr.PHR));
        assertThat(amr(stepUp), hasItem("hwk"));
    }

    // Helpers

    /** Registers a passkey through the password-only enrolment client, then clears the browser session. */
    private void enrolPasskey(String username) {
        String userId = realm.admin().users().search(username, true).get(0).getId();
        var user = realm.admin().users().get(userId);
        var rep = user.toRepresentation();
        rep.setRequiredActions(List.of("webauthn-register-passwordless"));
        user.update(rep);

        oauth.client(ENROL_CLIENT, "enrol-secret");
        try {
            oauth.openLoginForm();
            loginPage.fillLogin(username, PASSWORD);
            loginPage.submit();
            webAuthnRegisterPage.assertCurrent();
            webAuthnRegisterPage.clickRegister();
            // Virtual authenticators with resident keys sometimes need a second attempt (see AbstractWebAuthnVirtualTest).
            for (int i = 0; i < 5 && !webAuthnRegisterPage.isRegisterAlertPresent(); i++) {
                webAuthnErrorPage.clickTryAgain();
                webAuthnRegisterPage.assertCurrent();
                webAuthnRegisterPage.clickRegister();
            }
            webAuthnRegisterPage.registerWebAuthnCredential("passkey of " + username);
            assertThat(oauth.parseLoginResponse().getCode(), notNullValue());
        } finally {
            oauth.client(SampleApp.CLIENT_ID, SampleApp.SECRET);
        }
        realm.admin().users().get(userId).logout();
        clearBrowserSession();
        events.clear();
    }

    /**
     * Ends every session of the realm and drops the browser's cookies, so the next login cannot reuse the previous user's
     * session (Keycloak reuses the root authentication session id from the cookie).
     */
    private void clearBrowserSession() {
        realm.admin().logoutAll();
        driver.open(realm.getBaseUrl() + "/.well-known/openid-configuration");
        driver.cookies().deleteAll();
    }

    /** The browser did not reach the client with an authorization code. */
    private void assertNoCode() {
        assertThat(driver.getCurrentUrl(), not(containsString("code=")));
        assertThat(driver.getCurrentUrl(), containsString("/realms/"));
    }

    private void clickTryAnotherWay() {
        driver.findElement(By.id("try-another-way")).click();
    }

    private String pageId() {
        return driver.page().getCurrentPageId();
    }

    private IDToken tokens() {
        AuthorizationEndpointResponse response = oauth.parseLoginResponse();
        assertThat("login did not return a code: " + driver.getCurrentUrl(), response.getCode(), notNullValue());
        AccessTokenResponse tokens = oauth.doAccessTokenRequest(response.getCode());
        assertThat(tokens.getError(), nullValue());
        return oauth.verifyIDToken(tokens.getIdToken());
    }

    @SuppressWarnings("unchecked")
    private static List<String> amr(IDToken token) {
        Object amr = token.getOtherClaims().get("amr");
        return amr == null ? List.of() : new ArrayList<>((List<String>) amr);
    }

    private List<EventRepresentation> loginEvents(String username) {
        String userId = realm.admin().users().search(username, true).get(0).getId();
        return realm.admin().getEvents(List.of(EventType.LOGIN.name()), null, userId, null, null, null, null, null);
    }

    private Set<String> offeredAuthenticators() {
        Map<String, String> providerById = realm.admin().flows().getExecutions("browser-lockhead").stream()
                .filter(e -> e.getProviderId() != null)
                .collect(Collectors.toMap(AuthenticationExecutionInfoRepresentation::getId, AuthenticationExecutionInfoRepresentation::getProviderId));
        return driver.driver().findElements(By.name("authenticationExecution")).stream()
                .map(e -> providerById.get(e.getAttribute("value")))
                .collect(Collectors.toSet());
    }

    private void selectExecution(String providerId) {
        for (WebElement input : driver.driver().findElements(By.name("authenticationExecution"))) {
            String provider = realm.admin().flows().getExecutions("browser-lockhead").stream()
                    .filter(e -> input.getAttribute("value").equals(e.getId())).findFirst().orElseThrow().getProviderId();
            if (providerId.equals(provider)) {
                ((JavascriptExecutor) driver.driver()).executeScript("arguments[0].form.requestSubmit()", input);
                return;
            }
        }
        throw new AssertionError("Execution " + providerId + " not offered");
    }

    private String executionId(String flowAlias, String providerId) {
        return realm.admin().flows().getExecutions(flowAlias).stream()
                .filter(e -> providerId.equals(e.getProviderId()))
                .findFirst().orElseThrow().getId();
    }

    private static String totpSecret(String username) {
        return "lockhead-totp-" + username;
    }

    // Configuration

    public static class LockheadRealm implements RealmConfig {

        @Override
        public RealmBuilder configure(RealmBuilder builder) {
            RealmRepresentation flows = RealmConfigFiles.load("flows/10-browser-lockhead.yaml", ENV);
            RealmRepresentation groups = RealmConfigFiles.load("base/20-roles-groups.yaml", ENV);
            RealmRepresentation base = RealmConfigFiles.load("base/00-realm.yaml", ENV);

            builder.eventsEnabled(true)
                    .enabledEventTypes(EventType.LOGIN.name(), EventType.LOGIN_ERROR.name())
                    .attribute("acr.loa.map", flows.getAttributes().get("acr.loa.map"))
                    .otpLookAheadWindow(base.getOtpPolicyLookAheadWindow())
                    .webAuthnPolicyPasswordlessRpEntityName(base.getWebAuthnPolicyPasswordlessRpEntityName())
                    .webAuthnPolicyPasswordlessRpId(base.getWebAuthnPolicyPasswordlessRpId())
                    .webAuthnPolicyPasswordlessUserVerificationRequirement(base.getWebAuthnPolicyPasswordlessUserVerificationRequirement())
                    .webAuthnPolicyPasswordlessResidentKey(base.getWebAuthnPolicyPasswordlessResidentKey())
                    .users(staff("staff.one"), staff("staff.two"), staff("staff.three"),
                            accountant("acct.one"), accountant("acct.two"), accountant("acct.three"))
                    .clients(ClientBuilder.create(ENROL_CLIENT).secret("enrol-secret").redirectUris("*")
                            .build());

            // Test-only enrolment flow: password only, so passkeys can be registered without spending a TOTP code.
            builder.authenticationFlows(AuthenticationFlowBuilder.create("test enrol", "test only", "basic-flow", true, false)
                    .authenticationExecutions(AuthenticationExecutionExportBuilder.authenticator("auth-username-password-form", "REQUIRED", 10, false)));

            RealmRepresentation rep = builder.build();
            rep.getAuthenticationFlows().addAll(flows.getAuthenticationFlows());
            rep.getAuthenticationFlows().stream().filter(f -> "test enrol".equals(f.getAlias())).forEach(f -> f.setId(ENROL_FLOW_ID));
            rep.setAuthenticatorConfig(flows.getAuthenticatorConfig());
            rep.setBrowserFlow(flows.getBrowserFlow());
            rep.setGroups(groups.getGroups());
            for (ClientRepresentation client : rep.getClients()) {
                if (ENROL_CLIENT.equals(client.getClientId())) {
                    client.setAuthenticationFlowBindingOverrides(Map.of("browser", ENROL_FLOW_ID));
                }
            }
            return builder;
        }

        private static UserBuilder staff(String username) {
            return UserBuilder.create(username).email(username + "@example.test").name("Test", username).emailVerified(true)
                    .password(PASSWORD).totpSecret(totpSecret(username));
        }

        private static UserBuilder accountant(String username) {
            return staff(username).groups(PASSKEY_GROUP);
        }
    }

    /** Sample app client with the AMR mapper of lockhead/realm-config/flows/20-amr-client-scope.yaml. */
    public static class SampleApp implements ClientConfig {

        static final String CLIENT_ID = "test-app";
        static final String SECRET = "test-secret";

        @Override
        public ClientBuilder configure(ClientBuilder client) {
            RealmRepresentation scopes = RealmConfigFiles.load("flows/20-amr-client-scope.yaml", ENV);
            ClientScopeRepresentation amrScope = scopes.getClientScopes().stream()
                    .filter(s -> "lockhead-amr".equals(s.getName())).findFirst().orElseThrow();
            return new DefaultOAuthClientConfiguration().configure(client)
                    .protocolMappers(amrScope.getProtocolMappers().toArray(ProtocolMapperRepresentation[]::new));
        }
    }

}
