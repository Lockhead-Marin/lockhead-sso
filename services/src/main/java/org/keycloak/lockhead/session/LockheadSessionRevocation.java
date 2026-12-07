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

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

import jakarta.enterprise.context.ContextNotActiveException;
import jakarta.ws.rs.core.HttpHeaders;
import jakarta.ws.rs.core.UriInfo;

import org.keycloak.common.ClientConnection;
import org.keycloak.common.util.Time;
import org.keycloak.events.EventBuilder;
import org.keycloak.models.KeycloakContext;
import org.keycloak.models.KeycloakSession;
import org.keycloak.models.RealmModel;
import org.keycloak.models.UserModel;
import org.keycloak.models.UserSessionModel;
import org.keycloak.models.light.LightweightUserAdapter;
import org.keycloak.models.utils.KeycloakModelUtils;
import org.keycloak.services.managers.AuthenticationManager;
import org.keycloak.sessions.AuthenticationSessionModel;

import org.jboss.logging.Logger;

/**
 * Lockhead (LH-011, FR-SSO-05.03, 05.04, 05.07): session revocation helpers used by the Lockhead hooks in core.
 * Every behavior here is opt-in per realm, so upstream behavior is unchanged unless a realm enables it.
 */
public final class LockheadSessionRevocation {

    /** Realm attribute: {@code true} makes refresh-token reuse end the whole user session (FR-SSO-05.03). */
    public static final String REFRESH_TOKEN_REUSE_REVOKES_SESSION = "lockhead.refreshTokenReuseRevokesSession";

    /** Event detail flagging a security-relevant event for {@code lockhead-events}. */
    public static final String DETAIL_SEVERITY = "lockhead_severity";
    public static final String SEVERITY_HIGH = "high";
    /** Event detail set on {@code REFRESH_TOKEN_ERROR} when the error is a refresh-token reuse. */
    public static final String DETAIL_REFRESH_TOKEN_REUSE = "lockhead_refresh_token_reuse";

    /**
     * Auth note on the logout authentication session holding the client ids that acknowledged back-channel logout,
     * separated by spaces (FR-SSO-05.07).
     */
    public static final String LOGOUT_ACKNOWLEDGED_CLIENTS = "lockhead.logout.acknowledgedClients";

    private static final Logger logger = Logger.getLogger(LockheadSessionRevocation.class);

    private LockheadSessionRevocation() {
    }

    public static boolean isRealmFlagEnabled(RealmModel realm, String attribute) {
        return realm != null && Boolean.parseBoolean(realm.getAttribute(attribute));
    }

    public static boolean isRefreshTokenReuseRevokesSession(RealmModel realm) {
        return isRealmFlagEnabled(realm, REFRESH_TOKEN_REUSE_REVOKES_SESSION);
    }

    /**
     * Flags a refresh-token reuse on the {@code REFRESH_TOKEN_ERROR} event as high severity, naming the user whose
     * session it hit (upstream sets the user only after the reuse check).
     */
    public static void markRefreshTokenReuse(RealmModel realm, EventBuilder event, UserModel user) {
        if (isRefreshTokenReuseRevokesSession(realm)) {
            event.user(user)
                    .detail(DETAIL_REFRESH_TOKEN_REUSE, Boolean.TRUE.toString())
                    .detail(DETAIL_SEVERITY, SEVERITY_HIGH);
        }
    }

    /**
     * Ends the whole user session, with back-channel logout to every client, once the current transaction rolls back.
     * The refresh-token error response rolls the request transaction back, so the work runs in a new one.
     */
    public static void revokeUserSessionAfterRollback(KeycloakSession session, UserSessionModel userSession) {
        UriInfo uriInfo = getUri(session.getContext());
        ClientConnection connection = session.getContext().getConnection();
        HttpHeaders headers = session.getContext().getRequestHeaders();

        KeycloakModelUtils.enlistAfterRollback(session, lookup -> {
            UserSessionModel current = lookup.findUserSession(userSession);
            if (current != null) {
                logger.infof("Refresh token reuse detected, ending user session. realm='%s' user='%s' userSession='%s'",
                        lookup.realm().getName(), current.getUser().getId(), current.getId());
                AuthenticationManager.backchannelLogout(lookup.session(), lookup.realm(), current, uriInfo, connection,
                        headers, true);
            }
        });
    }

    /**
     * Logs out the user's online and offline sessions with back-channel logout to their clients.
     *
     * @param exceptUserSessionId a session to keep (the one the user is acting in), or {@code null} to revoke all and
     *                            also set the user's not-before so no previously issued token is accepted
     */
    public static void revokeUserSessions(KeycloakSession session, RealmModel realm, UserModel user,
            String exceptUserSessionId) {
        KeycloakContext context = session.getContext();
        RealmModel previousRealm = context.getRealm();
        try {
            context.setRealm(realm);

            if (exceptUserSessionId == null && !LightweightUserAdapter.isLightweightUser(user)) {
                session.users().setNotBeforeForUser(realm, user, Time.currentTime());
            }

            UriInfo uriInfo = getUri(context);
            ClientConnection connection = context.getConnection();
            HttpHeaders headers = getHeaders(context);

            // online sessions go first, as logging out an offline session removes the matching online session
            // without notifying its clients
            List<UserSessionModel> online = session.sessions().getUserSessionsStream(realm, user)
                    .filter(us -> !us.getId().equals(exceptUserSessionId)).toList();
            online.forEach(us -> AuthenticationManager.backchannelLogout(session, realm, us, uriInfo, connection, headers,
                    true));

            List<UserSessionModel> offline = session.sessions().getOfflineUserSessionsStream(realm, user)
                    .filter(us -> !us.getId().equals(exceptUserSessionId)).toList();
            offline.forEach(us -> AuthenticationManager.backchannelLogout(session, realm, us, uriInfo, connection,
                    headers, true));

            logger.debugf("Revoked %d online and %d offline sessions. realm='%s' user='%s' kept='%s'", online.size(),
                    offline.size(), realm.getName(), user.getId(), exceptUserSessionId);
        } finally {
            context.setRealm(previousRealm);
        }
    }

    /**
     * Records that a client acknowledged back-channel logout (HTTP 200 or 204) on the logout authentication session.
     */
    public static void recordAcknowledgedClient(AuthenticationSessionModel logoutAuthSession, String clientId) {
        if (logoutAuthSession == null || clientId == null) {
            return;
        }
        Set<String> clients = getAcknowledgedClients(logoutAuthSession);
        clients.add(clientId);
        logoutAuthSession.setAuthNote(LOGOUT_ACKNOWLEDGED_CLIENTS, String.join(" ", clients));
    }

    /**
     * Client ids that acknowledged back-channel logout during this logout, in the order they acknowledged.
     */
    public static Set<String> getAcknowledgedClients(AuthenticationSessionModel logoutAuthSession) {
        Set<String> clients = new LinkedHashSet<>();
        String note = logoutAuthSession == null ? null : logoutAuthSession.getAuthNote(LOGOUT_ACKNOWLEDGED_CLIENTS);
        if (note != null && !note.isBlank()) {
            clients.addAll(List.of(note.trim().split(" ")));
        }
        return clients;
    }

    public static boolean isAcknowledged(int status) {
        return status == 200 || status == 204;
    }

    private static UriInfo getUri(KeycloakContext context) {
        try {
            // without an active request (brute-force lockout runs in a background job) there is no URI
            return context.getUri();
        } catch (ContextNotActiveException | IllegalStateException e) {
            return null;
        }
    }

    private static HttpHeaders getHeaders(KeycloakContext context) {
        try {
            return context.getRequestHeaders();
        } catch (ContextNotActiveException | IllegalStateException e) {
            return null;
        }
    }
}
