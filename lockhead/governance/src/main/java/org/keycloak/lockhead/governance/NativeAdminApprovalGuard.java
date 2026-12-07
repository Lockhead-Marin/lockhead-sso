package org.keycloak.lockhead.governance;

import java.util.EnumSet;
import java.util.Set;

import org.keycloak.events.Event;
import org.keycloak.events.EventListenerProvider;
import org.keycloak.events.admin.AdminEvent;
import org.keycloak.events.admin.OperationType;
import org.keycloak.events.admin.ResourceType;
import org.keycloak.models.ClientModel;
import org.keycloak.models.IdentityProviderModel;
import org.keycloak.models.KeycloakSession;
import org.keycloak.models.KeycloakTransactionManager;
import org.keycloak.models.RealmModel;
import org.keycloak.provider.ProviderEvent;
import org.keycloak.provider.ProviderEventListener;

/**
 * Prevents bypassing two-person approval through the native Keycloak Admin REST API for production-gated objects
 * (LH-009, FR-SSO-08.05, FR-SSO-10.05).
 * <p>
 * The guard intercepts:
 * <ul>
 * <li>{@link ProviderEvent} mutations ({@link ClientModel.ClientUpdatedEvent},
 * {@link ClientModel.ClientRemovedEvent}, {@link RealmModel.IdentityProviderUpdatedEvent},
 * {@link RealmModel.IdentityProviderRemovedEvent}) published synchronously inside the request transaction; and</li>
 * <li>Native {@link AdminEvent}s on {@code CLIENT}, {@code IDENTITY_PROVIDER}, and {@code REALM} resources.</li>
 * </ul>
 * Any direct modification of a production-gated object outside {@link ApprovalExecution} marks the transaction
 * rollback-only and throws a 403 {@link GovernanceProblem#approvalRequired(String)} Problem Details exception.
 */
public final class NativeAdminApprovalGuard implements ProviderEventListener, EventListenerProvider {

    private static final Set<OperationType> MUTATING_OPERATIONS = EnumSet.of(
            OperationType.CREATE,
            OperationType.UPDATE,
            OperationType.DELETE);

    private final KeycloakSession session;
    private final RealmModel defaultRealm;

    public NativeAdminApprovalGuard() {
        this(null, null);
    }

    public NativeAdminApprovalGuard(KeycloakSession session) {
        this(session, null);
    }

    public NativeAdminApprovalGuard(KeycloakSession session, RealmModel defaultRealm) {
        this.session = session;
        this.defaultRealm = defaultRealm;
    }

    @Override
    public void onEvent(ProviderEvent event) {
        if (event instanceof ClientModel.ClientUpdatedEvent clientUpdated) {
            ClientModel client = clientUpdated.getUpdatedClient();
            RealmModel realm = client == null ? defaultRealm : safeClientRealm(client);
            guardClientModification(clientUpdated.getKeycloakSession(), realm, client);
        } else if (event instanceof ClientModel.ClientRemovedEvent clientRemoved) {
            ClientModel client = clientRemoved.getClient();
            RealmModel realm = client == null ? defaultRealm : safeClientRealm(client);
            guardClientModification(clientRemoved.getKeycloakSession(), realm, client);
        } else if (event instanceof RealmModel.IdentityProviderUpdatedEvent idpUpdated) {
            IdentityProviderModel idp = idpUpdated.getUpdatedIdentityProvider();
            guardIdentityProviderModification(
                    idpUpdated.getKeycloakSession(),
                    idpUpdated.getRealm() != null ? idpUpdated.getRealm() : defaultRealm,
                    idp == null ? null : idp.getAlias());
        } else if (event instanceof RealmModel.IdentityProviderRemovedEvent idpRemoved) {
            IdentityProviderModel idp = idpRemoved.getRemovedIdentityProvider();
            guardIdentityProviderModification(
                    idpRemoved.getKeycloakSession(),
                    idpRemoved.getRealm() != null ? idpRemoved.getRealm() : defaultRealm,
                    idp == null ? null : idp.getAlias());
        }
    }

    @Override
    public void onEvent(Event event) {
        // User authentication events are not gated by two-person admin approval.
    }

    @Override
    public void onEvent(AdminEvent adminEvent, boolean includeRepresentation) {
        if (adminEvent == null || !MUTATING_OPERATIONS.contains(adminEvent.getOperationType())) {
            return;
        }
        if (ApprovalExecution.isApplying(session)) {
            return;
        }
        ResourceType resourceType = adminEvent.getResourceType();
        if (resourceType == null) {
            return;
        }
        RealmModel realm = resolveRealm(adminEvent.getRealmId());
        if (realm == null) {
            return;
        }
        switch (resourceType) {
            case CLIENT -> {
                String clientRef = extractSegmentAfter(adminEvent.getResourcePath(), "clients");
                ClientModel client = clientRef == null ? null : EnvironmentGate.findClient(realm, clientRef);
                if (client != null) {
                    guardClientModification(session, realm, client);
                } else if (EnvironmentGate.isRealmProduction(realm)) {
                    refuse(session, "Direct client modification in production realm '" + realm.getName()
                            + "' is forbidden; submit an approval request");
                }
            }
            case IDENTITY_PROVIDER -> {
                String alias = extractSegmentAfter(adminEvent.getResourcePath(), "identity-provider/instances");
                guardIdentityProviderModification(session, realm, alias);
            }
            case REALM -> {
                if (adminEvent.getOperationType() == OperationType.UPDATE) {
                    guardRealmPolicyModification(session, realm);
                }
            }
            default -> {
            }
        }
    }

    public void guardClientModification(KeycloakSession activeSession, RealmModel realm, ClientModel client) {
        KeycloakSession targetSession = activeSession != null ? activeSession : session;
        if (ApprovalExecution.isApplying(targetSession)) {
            return;
        }
        RealmModel targetRealm = realm != null ? realm : defaultRealm;
        if (EnvironmentGate.isClientGated(targetRealm, client)) {
            refuse(targetSession, "Direct modification of production client '" + client.getClientId()
                    + "' is forbidden; submit an approval request");
        }
    }

    public void guardIdentityProviderModification(KeycloakSession activeSession, RealmModel realm, String alias) {
        KeycloakSession targetSession = activeSession != null ? activeSession : session;
        if (ApprovalExecution.isApplying(targetSession)) {
            return;
        }
        RealmModel targetRealm = realm != null ? realm : defaultRealm;
        if (EnvironmentGate.isRealmProduction(targetRealm)) {
            String targetName = alias == null || alias.isBlank() ? "identity provider"
                    : "identity provider '" + alias + "'";
            refuse(targetSession, "Direct modification of " + targetName
                    + " in production realm is forbidden; submit an approval request");
        }
    }

    public void guardRealmPolicyModification(KeycloakSession activeSession, RealmModel realm) {
        KeycloakSession targetSession = activeSession != null ? activeSession : session;
        if (ApprovalExecution.isApplying(targetSession)) {
            return;
        }
        RealmModel targetRealm = realm != null ? realm : defaultRealm;
        if (EnvironmentGate.isRealmProduction(targetRealm)) {
            refuse(targetSession, "Direct modification of production realm policy settings is forbidden; "
                    + "submit an approval request");
        }
    }

    @Override
    public void close() {
    }

    private RealmModel resolveRealm(String realmId) {
        if (defaultRealm != null && (realmId == null || realmId.equals(defaultRealm.getId())
                || realmId.equals(defaultRealm.getName()))) {
            return defaultRealm;
        }
        if (session == null) {
            return defaultRealm;
        }
        try {
            if (realmId != null) {
                RealmModel byId = session.realms().getRealm(realmId);
                if (byId != null) {
                    return byId;
                }
            }
        } catch (UnsupportedOperationException ignored) {
        }
        try {
            return session.getContext().getRealm();
        } catch (UnsupportedOperationException ignored) {
            return defaultRealm;
        }
    }

    private RealmModel safeClientRealm(ClientModel client) {
        try {
            RealmModel realm = client.getRealm();
            return realm != null ? realm : defaultRealm;
        } catch (UnsupportedOperationException e) {
            return defaultRealm;
        }
    }

    private static String extractSegmentAfter(String resourcePath, String prefix) {
        if (resourcePath == null || resourcePath.isBlank()) {
            return null;
        }
        String normalized = resourcePath.startsWith("/") ? resourcePath.substring(1) : resourcePath;
        String token = prefix + "/";
        int idx = normalized.indexOf(token);
        if (idx < 0) {
            return null;
        }
        String rest = normalized.substring(idx + token.length());
        int slash = rest.indexOf('/');
        String segment = slash < 0 ? rest : rest.substring(0, slash);
        return segment.isBlank() ? null : segment;
    }

    private static void refuse(KeycloakSession session, String detail) {
        if (session != null) {
            try {
                KeycloakTransactionManager tm = session.getTransactionManager();
                if (tm != null) {
                    tm.setRollbackOnly();
                }
            } catch (UnsupportedOperationException ignored) {
            }
        }
        throw GovernanceProblem.approvalRequired(detail).toException();
    }
}
