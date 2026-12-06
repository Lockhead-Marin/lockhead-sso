package org.keycloak.lockhead.common.admin;

import java.util.Map;

import jakarta.ws.rs.GET;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.MediaType;

import org.keycloak.lockhead.common.LockheadRoles;

/**
 * Smoke-test endpoint proving Lockhead providers load:
 * {@code GET /admin/realms/{realm}/lockhead/ping} answers 200 to an {@code iam.admin} of that realm, 403 otherwise.
 */
public class LockheadPingResourceProviderFactory extends LockheadAdminResourceProviderFactory {

    public static final String ID = "lockhead";

    @Override
    public String getId() {
        return ID;
    }

    @Override
    protected Object createResource(LockheadAdminContext context) {
        return new PingResource(context);
    }

    public static class PingResource {

        private final LockheadAdminContext context;

        public PingResource(LockheadAdminContext context) {
            this.context = context;
        }

        @GET
        @Path("ping")
        @Produces(MediaType.APPLICATION_JSON)
        public Map<String, String> ping() {
            context.requireAnyRealmRole(LockheadRoles.IAM_ADMIN);
            return Map.of("status", "ok", "realm", context.realm().getName());
        }
    }
}
