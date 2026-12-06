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
package org.keycloak.lockhead.session;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

import org.keycloak.OAuth2Constants;
import org.keycloak.common.util.SecretGenerator;
import org.keycloak.common.util.Time;
import org.keycloak.connections.httpclient.HttpClientProvider;
import org.keycloak.models.AbstractKeycloakTransaction;
import org.keycloak.models.ClientModel;
import org.keycloak.models.KeycloakSession;
import org.keycloak.models.KeycloakSessionFactory;
import org.keycloak.models.RealmModel;
import org.keycloak.models.utils.KeycloakModelUtils;
import org.keycloak.representations.LogoutToken;

import org.apache.http.NameValuePair;
import org.apache.http.client.entity.UrlEncodedFormEntity;
import org.apache.http.client.methods.CloseableHttpResponse;
import org.apache.http.client.methods.HttpPost;
import org.apache.http.message.BasicNameValuePair;
import org.apache.http.util.EntityUtils;
import org.jboss.logging.Logger;

/**
 * Lockhead (LH-011, FR-SSO-05.02, OI-18): retries a failed OIDC back-channel logout request asynchronously.
 * <p>
 * Off unless the realm attribute {@link #RETRY_ENABLED} is {@code true}.
 * Each retry waits for the next delay of {@link #RETRY_DELAYS} (default 10, 30, 90 seconds) after the previous
 * attempt, and sends a freshly signed copy of the original logout token, as logout tokens expire after two minutes.
 * Retries live in memory on the node that sent the first request: they are lost if that node stops.
 */
public final class LockheadBackchannelLogoutRetry {

    /** Realm attribute: {@code true} enables back-channel logout retries. */
    public static final String RETRY_ENABLED = "lockhead.backchannelLogoutRetry";
    /** Realm attribute: comma-separated delays in seconds between attempts; one retry per delay. */
    public static final String RETRY_DELAYS = "lockhead.backchannelLogoutRetryDelays";
    public static final String DEFAULT_RETRY_DELAYS = "10,30,90";

    private static final Logger logger = Logger.getLogger(LockheadBackchannelLogoutRetry.class);

    private static final ScheduledExecutorService SCHEDULER = Executors.newSingleThreadScheduledExecutor(r -> {
        Thread thread = new Thread(r, "lockhead-backchannel-logout-retry");
        thread.setDaemon(true);
        return thread;
    });

    private LockheadBackchannelLogoutRetry() {
    }

    /**
     * Schedules retries of a failed back-channel logout once the current transaction commits, if the realm enables it.
     */
    public static void scheduleIfEnabled(KeycloakSession session, ClientModel client, String logoutUrl,
            LogoutToken logoutToken) {
        RealmModel realm = session.getContext().getRealm();
        if (realm == null || logoutToken == null
                || !LockheadSessionRevocation.isRealmFlagEnabled(realm, RETRY_ENABLED)) {
            return;
        }
        List<Integer> delays = parseDelays(realm.getAttribute(RETRY_DELAYS));
        if (delays.isEmpty()) {
            return;
        }

        Attempt first = new Attempt(session.getKeycloakSessionFactory(), realm.getId(), client.getId(),
                client.getClientId(), logoutUrl, logoutToken, delays, 0);

        if (session.getTransactionManager().isActive()) {
            session.getTransactionManager().enlistAfterCompletion(new AbstractKeycloakTransaction() {
                @Override
                protected void commitImpl() {
                    first.schedule();
                }

                @Override
                protected void rollbackImpl() {
                    // the logout itself was rolled back
                }
            });
        } else {
            first.schedule();
        }
    }

    static List<Integer> parseDelays(String value) {
        List<Integer> delays = new ArrayList<>();
        for (String part : (value == null || value.isBlank() ? DEFAULT_RETRY_DELAYS : value).split(",")) {
            try {
                int delay = Integer.parseInt(part.trim());
                if (delay >= 0) {
                    delays.add(delay);
                }
            } catch (NumberFormatException e) {
                logger.warnf("Ignoring invalid back-channel logout retry delay '%s'", part);
            }
        }
        return delays;
    }

    private record Attempt(KeycloakSessionFactory factory, String realmId, String clientUuid, String clientId,
            String logoutUrl, LogoutToken logoutToken, List<Integer> delays, int index) {

        void schedule() {
            SCHEDULER.schedule(this::run, delays.get(index), TimeUnit.SECONDS);
        }

        private void run() {
            int retry = index + 1;
            boolean acknowledged = false;
            try {
                acknowledged = KeycloakModelUtils.runJobInTransactionWithResult(factory, this::send);
            } catch (RuntimeException e) {
                logger.debugf(e, "Back-channel logout retry failed. clientId='%s' url='%s' retry=%d", clientId,
                        logoutUrl, retry);
            }

            if (acknowledged) {
                logger.infof("Back-channel logout acknowledged on retry. clientId='%s' url='%s' retry=%d", clientId,
                        logoutUrl, retry);
            } else if (retry < delays.size()) {
                new Attempt(factory, realmId, clientUuid, clientId, logoutUrl, logoutToken, delays, retry).schedule();
            } else {
                logger.warnf("Back-channel logout failed after %d retries. clientId='%s' url='%s'", retry, clientId,
                        logoutUrl);
            }
        }

        private Boolean send(KeycloakSession session) {
            RealmModel realm = session.realms().getRealm(realmId);
            ClientModel client = realm == null ? null : realm.getClientById(clientUuid);
            if (client == null || !client.isEnabled()) {
                return Boolean.TRUE; // nothing left to log out
            }
            session.getContext().setRealm(realm);
            session.getContext().setClient(client);

            // re-sign with a new id and lifetime, the original token may have expired
            logoutToken.id(SecretGenerator.getInstance().generateSecureID());
            logoutToken.issuedNow();
            logoutToken.exp((long) Time.currentTime() + 120);
            String token = session.tokens().encode(logoutToken);

            HttpPost post = new HttpPost(logoutUrl);
            try {
                List<NameValuePair> parameters = List.of(new BasicNameValuePair(OAuth2Constants.LOGOUT_TOKEN, token));
                post.setEntity(new UrlEncodedFormEntity(parameters));
                try (CloseableHttpResponse response = session.getProvider(HttpClientProvider.class).getHttpClient()
                        .execute(post)) {
                    EntityUtils.consumeQuietly(response.getEntity());
                    return LockheadSessionRevocation.isAcknowledged(response.getStatusLine().getStatusCode());
                }
            } catch (java.io.IOException e) {
                logger.debugf(e, "Back-channel logout retry request failed. clientId='%s'", clientId);
                return Boolean.FALSE;
            } finally {
                post.releaseConnection();
            }
        }
    }
}
