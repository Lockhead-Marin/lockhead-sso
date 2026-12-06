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

import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.keycloak.events.Event;
import org.keycloak.events.EventListenerProvider;
import org.keycloak.events.admin.AdminEvent;
import org.keycloak.events.admin.OperationType;
import org.keycloak.events.admin.ResourceType;
import org.keycloak.models.KeycloakSession;
import org.keycloak.models.RealmModel;
import org.keycloak.models.UserModel;
import org.keycloak.sessions.AuthenticationSessionModel;

import org.jboss.logging.Logger;

/**
 * Lockhead (LH-011, FR-SSO-05.04): revokes a user's sessions, with back-channel logout to their clients, when the
 * account is locked or disabled, or its password or second factor changes.
 * <ul>
 * <li>Permanent brute-force lockout, admin disable, admin password reset and admin credential removal revoke all
 * sessions and set the user's not-before.</li>
 * <li>A password change or credential removal by the user revokes all sessions except the one they act in.</li>
 * </ul>
 * Active only in realms that list {@link LockheadSessionRevocationEventListenerProviderFactory#ID} as an event
 * listener. Runs inside the transaction of the change, like the upstream "sign out other devices" option.
 */
public class LockheadSessionRevocationEventListenerProvider implements EventListenerProvider {

    private static final Logger logger = Logger.getLogger(LockheadSessionRevocationEventListenerProvider.class);

    // users/{id}, users/{id}/reset-password, users/{id}/credentials/{credentialId}
    private static final Pattern USER_PATH = Pattern.compile("^users/([^/]+)(/reset-password|/credentials/[^/]+)?$");

    private final KeycloakSession session;

    public LockheadSessionRevocationEventListenerProvider(KeycloakSession session) {
        this.session = session;
    }

    @Override
    public void onEvent(Event event) {
        if (event.getUserId() == null || event.getError() != null) {
            return;
        }
        switch (event.getType()) {
            case USER_DISABLED_BY_PERMANENT_LOCKOUT -> revoke(event.getRealmId(), event.getUserId(), null);
            case UPDATE_PASSWORD, REMOVE_TOTP, REMOVE_CREDENTIAL ->
                    revoke(event.getRealmId(), event.getUserId(), currentUserSessionId(event));
            default -> {
            }
        }
    }

    @Override
    public void onEvent(AdminEvent event, boolean includeRepresentation) {
        if (event.getResourceType() != ResourceType.USER || event.getResourcePath() == null) {
            return;
        }
        Matcher matcher = USER_PATH.matcher(event.getResourcePath());
        if (!matcher.matches()) {
            return;
        }
        String userId = matcher.group(1);
        String subPath = matcher.group(2);
        OperationType operation = event.getOperationType();

        if (subPath == null && operation == OperationType.UPDATE) {
            RealmModel realm = session.realms().getRealm(event.getRealmId());
            UserModel user = realm == null ? null : session.users().getUserById(realm, userId);
            if (user != null && !user.isEnabled()) {
                revoke(realm, user, null);
            }
        } else if (subPath != null && operation == OperationType.ACTION) {
            revoke(event.getRealmId(), userId, null);
        }
    }

    private String currentUserSessionId(Event event) {
        if (event.getSessionId() != null) {
            return event.getSessionId();
        }
        // during a login flow the user session has the id of the root authentication session
        AuthenticationSessionModel authSession = session.getContext().getAuthenticationSession();
        return authSession == null ? null : authSession.getParentSession().getId();
    }

    private void revoke(String realmId, String userId, String exceptUserSessionId) {
        RealmModel realm = session.realms().getRealm(realmId);
        UserModel user = realm == null ? null : session.users().getUserById(realm, userId);
        if (user != null) {
            revoke(realm, user, exceptUserSessionId);
        }
    }

    private void revoke(RealmModel realm, UserModel user, String exceptUserSessionId) {
        logger.debugf("Revoking sessions of user '%s' in realm '%s', keeping '%s'", user.getId(), realm.getName(),
                exceptUserSessionId);
        LockheadSessionRevocation.revokeUserSessions(session, realm, user, exceptUserSessionId);
    }

    @Override
    public void close() {
    }
}
