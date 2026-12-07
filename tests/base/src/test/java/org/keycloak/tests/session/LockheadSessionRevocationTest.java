/*
 * Copyright 2026 Red Hat, Inc. and/or its affiliates
 * and other contributors as indicated by the @author tags.
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 * http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package org.keycloak.tests.session;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;

import org.keycloak.OAuthErrorException;
import org.keycloak.admin.client.resource.UserResource;
import org.keycloak.events.EventType;
import org.keycloak.jose.jws.JWSInput;
import org.keycloak.jose.jws.JWSInputException;
import org.keycloak.lockhead.session.LockheadBackchannelLogoutRetry;
import org.keycloak.lockhead.session.LockheadSessionRevocation;
import org.keycloak.lockhead.session.LockheadSessionRevocationEventListenerProviderFactory;
import org.keycloak.models.RealmModel;
import org.keycloak.models.UserModel.RequiredAction;
import org.keycloak.models.UserSessionModel;
import org.keycloak.protocol.oidc.BackchannelLogoutResponse;
import org.keycloak.protocol.oidc.OIDCConfigAttributes;
import org.keycloak.representations.LogoutToken;
import org.keycloak.representations.idm.CredentialRepresentation;
import org.keycloak.representations.idm.EventRepresentation;
import org.keycloak.representations.idm.UserRepresentation;
import org.keycloak.services.managers.AuthenticationManager;
import org.keycloak.testframework.annotations.InjectHttpServer;
import org.keycloak.testframework.annotations.InjectRealm;
import org.keycloak.testframework.annotations.InjectUser;
import org.keycloak.testframework.annotations.KeycloakIntegrationTest;
import org.keycloak.testframework.injection.LifeCycle;
import org.keycloak.testframework.oauth.OAuthClient;
import org.keycloak.testframework.oauth.annotations.InjectOAuthClient;
import org.keycloak.testframework.realm.ClientBuilder;
import org.keycloak.testframework.realm.ManagedRealm;
import org.keycloak.testframework.realm.ManagedUser;
import org.keycloak.testframework.realm.RealmBuilder;
import org.keycloak.testframework.realm.RealmConfig;
import org.keycloak.testframework.realm.UserBuilder;
import org.keycloak.testframework.realm.UserConfig;
import org.keycloak.testframework.remote.runonserver.InjectRunOnServer;
import org.keycloak.testframework.remote.runonserver.RunOnServerClient;
import org.keycloak.testframework.ui.annotations.InjectPage;
import org.keycloak.testframework.ui.annotations.InjectWebDriver;
import org.keycloak.testframework.ui.page.LoginPasswordUpdatePage;
import org.keycloak.testframework.ui.webdriver.ManagedWebDriver;
import org.keycloak.testframework.util.HttpServerUtil;
import org.keycloak.testsuite.util.oauth.AccessTokenResponse;

import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.empty;
import static org.hamcrest.Matchers.hasEntry;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.is;
import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.notNullValue;
import static org.hamcrest.Matchers.nullValue;

/**
 * Lockhead LH-011: back-channel logout retry, acknowledged clients, refresh-token reuse and session revocation on
 * account changes (FR-SSO-05.02, 05.03, 05.04, 05.07; TC-SSO-09).
 */
@KeycloakIntegrationTest
public class LockheadSessionRevocationTest {

    private static final String SECOND_APP = "second-app";
    private static final String SECOND_APP_SECRET = "second-secret";
    private static final String PASSWORD = "password";

    @InjectRealm(config = LockheadRealmConfig.class)
    ManagedRealm realm;

    @InjectOAuthClient
    OAuthClient oauth;

    @InjectWebDriver
    ManagedWebDriver driver;

    @InjectUser(config = LockheadUserConfig.class, lifecycle = LifeCycle.METHOD)
    ManagedUser user;

    @InjectHttpServer
    HttpServer httpServer;

    @InjectPage
    LoginPasswordUpdatePage passwordUpdatePage;

    @InjectRunOnServer(permittedPackages = {"org.keycloak.tests", "org.keycloak.admin", "org.keycloak.lockhead"})
    RunOnServerClient runOnServer;

    private final BlockingQueue<LogoutToken> firstAppLogouts = new LinkedBlockingQueue<>();
    private final BlockingQueue<LogoutToken> secondAppLogouts = new LinkedBlockingQueue<>();
    // HTTP status codes the second app answers with, in order; 200 once used up
    private final BlockingQueue<Integer> secondAppStatuses = new LinkedBlockingQueue<>();

    public static class LockheadRealmConfig implements RealmConfig {
        @Override
        public RealmBuilder configure(RealmBuilder realm) {
            return realm.eventsListeners("jboss-logging", LockheadSessionRevocationEventListenerProviderFactory.ID)
                    .eventsEnabled(true)
                    .enabledEventTypes(EventType.REFRESH_TOKEN_ERROR.name())
                    .revokeRefreshToken(true)
                    .attribute(LockheadBackchannelLogoutRetry.RETRY_ENABLED, "true")
                    .attribute(LockheadBackchannelLogoutRetry.RETRY_DELAYS, "2,2,2")
                    .attribute(LockheadSessionRevocation.REFRESH_TOKEN_REUSE_REVOKES_SESSION, "true")
                    .clients(ClientBuilder.create().clientId(SECOND_APP).secret(SECOND_APP_SECRET)
                            .redirectUris("*").directAccessGrantsEnabled());
        }
    }

    public static class LockheadUserConfig implements UserConfig {
        @Override
        public UserBuilder configure(UserBuilder user) {
            return user.username("lockhead-user").name("Lockhead", "User").email("lockhead-user@localhost")
                    .emailVerified(true).password(PASSWORD);
        }
    }

    @BeforeEach
    public void receiveBackchannelLogouts() {
        createLogoutEndpoint("/first-app-logout", firstAppLogouts, null);
        createLogoutEndpoint("/second-app-logout", secondAppLogouts, secondAppStatuses);
        setBackchannelLogoutUrl(oauth.getClientId(), "/first-app-logout");
        setBackchannelLogoutUrl(SECOND_APP, "/second-app-logout");
    }

    @AfterEach
    public void cleanup() {
        httpServer.removeContext("/first-app-logout");
        httpServer.removeContext("/second-app-logout");
        oauth.client("test-app", "test-secret");
    }

    // TC-SSO-09: logout in one app reaches the other; a failing endpoint is retried and succeeds on retry
    @Test
    public void backchannelLogoutIsRetriedAndAcknowledgedClientsAreRecorded() throws InterruptedException {
        AccessTokenResponse first = loginFirstApp();
        loginSecondAppWithSso();
        secondAppStatuses.add(503);

        String userSessionId = oauth.parseRefreshToken(first.getRefreshToken()).getSessionId();
        String realmName = realm.getName();
        Map<String, String> responses = runOnServer.fetch(session -> {
            RealmModel realmModel = session.realms().getRealmByName(realmName);
            session.getContext().setRealm(realmModel);
            UserSessionModel userSession = session.sessions().getUserSession(realmModel, userSessionId);
            BackchannelLogoutResponse response = AuthenticationManager.backchannelLogout(session, realmModel,
                    userSession, session.getContext().getUri(), session.getContext().getConnection(),
                    session.getContext().getRequestHeaders(), true);
            return response.getClientResponses().stream().collect(Collectors.toMap(
                    BackchannelLogoutResponse.DownStreamBackchannelLogoutResponse::getClientId,
                    r -> String.valueOf(r.getResponseCode().orElse(null))));
        }, Map.class);

        assertThat(responses, hasEntry("test-app", "200"));
        assertThat(responses, hasEntry(SECOND_APP, "503"));

        assertThat(firstAppLogouts.poll(5, TimeUnit.SECONDS), notNullValue());
        LogoutToken failed = secondAppLogouts.poll(5, TimeUnit.SECONDS);
        assertThat(failed, notNullValue());
        LogoutToken retried = secondAppLogouts.poll(15, TimeUnit.SECONDS);
        assertThat("failed back-channel logout is retried", retried, notNullValue());
        assertThat(retried.getSubject(), is(user.getId()));
        assertThat(retried.getId(), not(failed.getId()));

        // acknowledged on the first retry, so no more attempts
        assertThat(secondAppLogouts.poll(5, TimeUnit.SECONDS), nullValue());
    }

    @Test
    public void refreshTokenReuseEndsTheWholeSession() throws InterruptedException {
        AccessTokenResponse first = loginFirstApp();
        AccessTokenResponse second = loginSecondAppWithSso();
        oauth.client("test-app", "test-secret");

        AccessTokenResponse rotated = oauth.doRefreshTokenRequest(first.getRefreshToken());
        assertThat(rotated.getStatusCode(), is(200));

        AccessTokenResponse reused = oauth.doRefreshTokenRequest(first.getRefreshToken());
        assertThat(reused.getStatusCode(), is(400));
        assertThat(reused.getError(), is(OAuthErrorException.INVALID_GRANT));

        // both apps are told to log out
        assertThat(firstAppLogouts.poll(10, TimeUnit.SECONDS), notNullValue());
        assertThat(secondAppLogouts.poll(10, TimeUnit.SECONDS), notNullValue());

        assertThat(userResource().getUserSessions(), empty());
        assertThat(oauth.doRefreshTokenRequest(rotated.getRefreshToken()).getStatusCode(), is(400));
        oauth.client(SECOND_APP, SECOND_APP_SECRET);
        assertThat(oauth.doRefreshTokenRequest(second.getRefreshToken()).getStatusCode(), is(400));

        List<EventRepresentation> errors = realm.admin().getEvents(List.of(EventType.REFRESH_TOKEN_ERROR.name()),
                null, user.getId(), null, null, null, null, null);
        // the later refreshes of the ended session are ordinary errors; only the reuse is flagged
        List<EventRepresentation> flagged = errors.stream()
                .filter(e -> e.getDetails() != null && "true".equals(
                        e.getDetails().get(LockheadSessionRevocation.DETAIL_REFRESH_TOKEN_REUSE)))
                .toList();
        assertThat(flagged, hasSize(1));
        assertThat(flagged.get(0).getDetails(), hasEntry(LockheadSessionRevocation.DETAIL_SEVERITY,
                LockheadSessionRevocation.SEVERITY_HIGH));
    }

    @Test
    public void passwordChangeRevokesOtherSessions() {
        AccessTokenResponse other = oauth.doPasswordGrantRequest(user.getUsername(), PASSWORD);
        assertThat(other.getStatusCode(), is(200));

        UserRepresentation rep = userResource().toRepresentation();
        rep.setRequiredActions(List.of(RequiredAction.UPDATE_PASSWORD.name()));
        userResource().update(rep);

        oauth.openLoginForm();
        oauth.fillLoginForm(user.getUsername(), PASSWORD);
        passwordUpdatePage.changePassword("new-password", "new-password");
        String code = oauth.parseLoginResponse().getCode();
        assertThat(code, notNullValue());
        AccessTokenResponse current = oauth.doAccessTokenRequest(code);
        assertThat(current.getStatusCode(), is(200));

        assertThat(oauth.doRefreshTokenRequest(other.getRefreshToken()).getStatusCode(), is(400));
        assertThat(oauth.doRefreshTokenRequest(current.getRefreshToken()).getStatusCode(), is(200));
        assertThat(userResource().getUserSessions(), hasSize(1));
    }

    @Test
    public void adminDisableRevokesAllSessions() throws InterruptedException {
        loginFirstApp();
        loginSecondAppWithSso();

        UserRepresentation rep = userResource().toRepresentation();
        rep.setEnabled(false);
        userResource().update(rep);

        assertThat(userResource().getUserSessions(), empty());
        assertThat(firstAppLogouts.poll(10, TimeUnit.SECONDS), notNullValue());
        assertThat(secondAppLogouts.poll(10, TimeUnit.SECONDS), notNullValue());
    }

    @Test
    public void adminPasswordResetRevokesAllSessions() {
        AccessTokenResponse first = oauth.doPasswordGrantRequest(user.getUsername(), PASSWORD);
        AccessTokenResponse second = oauth.doPasswordGrantRequest(user.getUsername(), PASSWORD);
        assertThat(userResource().getUserSessions(), hasSize(2));

        CredentialRepresentation password = new CredentialRepresentation();
        password.setType(CredentialRepresentation.PASSWORD);
        password.setValue("reset-password");
        password.setTemporary(false);
        userResource().resetPassword(password);

        assertThat(userResource().getUserSessions(), empty());
        assertThat(oauth.doRefreshTokenRequest(first.getRefreshToken()).getStatusCode(), is(400));
        assertThat(oauth.doRefreshTokenRequest(second.getRefreshToken()).getStatusCode(), is(400));
    }

    private AccessTokenResponse loginFirstApp() {
        oauth.client("test-app", "test-secret");
        AccessTokenResponse tokens = oauth.doAccessTokenRequest(oauth.doLogin(user.getUsername(), PASSWORD).getCode());
        assertThat(tokens.getStatusCode(), is(200));
        return tokens;
    }

    private AccessTokenResponse loginSecondAppWithSso() {
        oauth.client(SECOND_APP, SECOND_APP_SECRET);
        oauth.openLoginForm();
        AccessTokenResponse tokens = oauth.doAccessTokenRequest(oauth.parseLoginResponse().getCode());
        assertThat(tokens.getStatusCode(), is(200));
        assertThat(oauth.parseRefreshToken(tokens.getRefreshToken()).getSessionId(), notNullValue());
        return tokens;
    }

    private UserResource userResource() {
        return realm.admin().users().get(user.getId());
    }

    private void createLogoutEndpoint(String path, BlockingQueue<LogoutToken> received, BlockingQueue<Integer> statuses) {
        httpServer.createContext(path, exchange -> {
            String body = new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
            try {
                received.add(new JWSInput(body.substring("logout_token=".length())).readJsonContent(LogoutToken.class));
            } catch (JWSInputException e) {
                throw new IOException(e);
            }
            Integer status = statuses == null ? null : statuses.poll();
            HttpServerUtil.sendResponse(exchange, status == null ? 200 : status, Map.of());
        });
    }

    private void setBackchannelLogoutUrl(String clientId, String path) {
        var clients = realm.admin().clients();
        var client = clients.findByClientId(clientId).get(0);
        client.getAttributes().put(OIDCConfigAttributes.BACKCHANNEL_LOGOUT_URL,
                "http://" + httpServer.getAddress().getHostString() + ":" + httpServer.getAddress().getPort() + path);
        client.setFrontchannelLogout(false);
        clients.get(client.getId()).update(client);
    }
}
