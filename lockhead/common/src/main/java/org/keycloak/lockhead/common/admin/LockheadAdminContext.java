package org.keycloak.lockhead.common.admin;

import java.util.Arrays;

import jakarta.ws.rs.ForbiddenException;

import org.keycloak.models.KeycloakSession;
import org.keycloak.models.RealmModel;
import org.keycloak.models.UserModel;
import org.keycloak.services.resources.admin.AdminAuth;
import org.keycloak.services.resources.admin.AdminEventBuilder;
import org.keycloak.services.resources.admin.fgap.AdminPermissionEvaluator;

/**
 * What a Lockhead admin resource gets for one request: session, target realm, caller and admin event builder.
 * Role checks follow assumption A04: the caller must be a user of the target realm holding one of the given realm roles.
 * Administrators of the master realm get no implicit access.
 */
public class LockheadAdminContext {

    private final KeycloakSession session;
    private final RealmModel realm;
    private final AdminPermissionEvaluator auth;
    private final AdminEventBuilder adminEvent;

    public LockheadAdminContext(KeycloakSession session, RealmModel realm, AdminPermissionEvaluator auth,
            AdminEventBuilder adminEvent) {
        this.session = session;
        this.realm = realm;
        this.auth = auth;
        this.adminEvent = adminEvent;
    }

    public KeycloakSession session() {
        return session;
    }

    public RealmModel realm() {
        return realm;
    }

    public AdminPermissionEvaluator auth() {
        return auth;
    }

    public AdminEventBuilder adminEvent() {
        return adminEvent;
    }

    /** The calling user, a user of {@link #realm()} once a role check has passed. */
    public UserModel caller() {
        return auth.adminAuth().getUser();
    }

    /** Whether the caller belongs to the target realm and holds at least one of the realm roles. */
    public boolean hasAnyRealmRole(String... roles) {
        AdminAuth adminAuth = auth.adminAuth();
        if (adminAuth == null || adminAuth.getUser() == null || !realm.equals(adminAuth.getRealm())) {
            return false;
        }
        return Arrays.stream(roles).anyMatch(adminAuth::hasRealmRole);
    }

    /** Throws 403 unless {@link #hasAnyRealmRole(String...)}. */
    public void requireAnyRealmRole(String... roles) {
        if (!hasAnyRealmRole(roles)) {
            throw new ForbiddenException();
        }
    }

    /** Starts recording an admin action that needs a reason; see {@link AdminAction}. */
    public AdminAction action() {
        return AdminAction.of(adminEvent);
    }
}
