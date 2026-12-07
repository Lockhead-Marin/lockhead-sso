package org.keycloak.lockhead.governance.admin;

import org.keycloak.lockhead.common.admin.LockheadAdminContext;
import org.keycloak.lockhead.common.admin.LockheadAdminResourceProviderFactory;
import org.keycloak.lockhead.governance.NativeAdminApprovalGuard;
import org.keycloak.models.KeycloakSessionFactory;

/**
 * Mounts {@link GovernanceResource} at {@code /admin/realms/{realm}/lockhead-governance} (A04, LH-009)
 * and registers {@link NativeAdminApprovalGuard} on the session factory so direct native admin updates on
 * production-gated objects are refused even if the realm event listener is not enabled.
 */
public class LockheadGovernanceAdminResourceProviderFactory extends LockheadAdminResourceProviderFactory {

    public static final String ID = "lockhead-governance";

    private final NativeAdminApprovalGuard guard = new NativeAdminApprovalGuard();

    @Override
    public String getId() {
        return ID;
    }

    @Override
    protected Object createResource(LockheadAdminContext context) {
        return new GovernanceResource(context);
    }

    @Override
    public void postInit(KeycloakSessionFactory factory) {
        factory.register(guard);
    }
}
