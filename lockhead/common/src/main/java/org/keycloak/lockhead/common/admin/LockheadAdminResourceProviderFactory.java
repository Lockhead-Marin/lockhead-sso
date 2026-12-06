package org.keycloak.lockhead.common.admin;

import org.keycloak.Config;
import org.keycloak.models.KeycloakSession;
import org.keycloak.models.KeycloakSessionFactory;
import org.keycloak.models.RealmModel;
import org.keycloak.services.resources.admin.AdminEventBuilder;
import org.keycloak.services.resources.admin.ext.AdminRealmResourceProvider;
import org.keycloak.services.resources.admin.ext.AdminRealmResourceProviderFactory;
import org.keycloak.services.resources.admin.fgap.AdminPermissionEvaluator;

/**
 * Base for a Lockhead admin REST resource mounted at {@code /admin/realms/{realm}/{id}} (assumption A04).
 * <p>
 * A module subclasses it, returns its id from {@link #getId()} (convention: {@code lockhead-<module>}),
 * builds its JAX-RS resource in {@link #createResource(LockheadAdminContext)}, and registers the subclass in
 * {@code META-INF/services/org.keycloak.services.resources.admin.ext.AdminRealmResourceProviderFactory}.
 * The module also needs an empty {@code META-INF/beans.xml} so that the server indexes its JAX-RS classes.
 * Each endpoint checks roles with {@link LockheadAdminContext#requireAnyRealmRole(String...)}.
 */
public abstract class LockheadAdminResourceProviderFactory
        implements AdminRealmResourceProviderFactory, AdminRealmResourceProvider {

    @Override
    public AdminRealmResourceProvider create(KeycloakSession session) {
        return this;
    }

    @Override
    public Object getResource(KeycloakSession session, RealmModel realm, AdminPermissionEvaluator auth,
            AdminEventBuilder adminEvent) {
        return createResource(new LockheadAdminContext(session, realm, auth, adminEvent));
    }

    /** Returns the JAX-RS sub-resource for one request. */
    protected abstract Object createResource(LockheadAdminContext context);

    @Override
    public void init(Config.Scope config) {
    }

    @Override
    public void postInit(KeycloakSessionFactory factory) {
    }

    @Override
    public void close() {
    }
}
