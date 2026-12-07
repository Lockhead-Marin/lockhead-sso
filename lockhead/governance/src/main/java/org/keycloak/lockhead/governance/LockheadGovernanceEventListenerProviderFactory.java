package org.keycloak.lockhead.governance;

import org.keycloak.Config;
import org.keycloak.events.EventListenerProvider;
import org.keycloak.events.EventListenerProviderFactory;
import org.keycloak.models.KeycloakSession;
import org.keycloak.models.KeycloakSessionFactory;

/**
 * Registers {@link NativeAdminApprovalGuard} both as a {@code lockhead-governance} event listener and as a
 * {@link KeycloakSessionFactory} provider-event listener so direct native admin updates on production-gated
 * objects are refused.
 */
public class LockheadGovernanceEventListenerProviderFactory implements EventListenerProviderFactory {

    public static final String ID = "lockhead-governance";

    private final NativeAdminApprovalGuard providerEventGuard = new NativeAdminApprovalGuard();

    @Override
    public EventListenerProvider create(KeycloakSession session) {
        return new NativeAdminApprovalGuard(session);
    }

    @Override
    public void init(Config.Scope config) {
    }

    @Override
    public void postInit(KeycloakSessionFactory factory) {
        factory.register(providerEventGuard);
    }

    @Override
    public void close() {
    }

    @Override
    public String getId() {
        return ID;
    }
}
