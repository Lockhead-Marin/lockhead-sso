package org.keycloak.lockhead.groups.admin;

import jakarta.ws.rs.ForbiddenException;

import org.keycloak.Config;
import org.keycloak.events.Event;
import org.keycloak.events.EventListenerProvider;
import org.keycloak.events.EventListenerProviderFactory;
import org.keycloak.events.admin.AdminEvent;
import org.keycloak.events.admin.AuthDetails;
import org.keycloak.events.admin.ResourceType;
import org.keycloak.lockhead.common.LockheadRoles;
import org.keycloak.lockhead.groups.GroupService;
import org.keycloak.models.GroupModel;
import org.keycloak.models.KeycloakSession;
import org.keycloak.models.KeycloakSessionFactory;
import org.keycloak.models.RealmModel;
import org.keycloak.models.RoleModel;
import org.keycloak.models.UserModel;

/**
 * Guards {@code /org} groups against modifications through Keycloak's native Admin REST API by callers who do not
 * hold the {@link LockheadRoles#IAM_ADMIN} role in the target realm (FR-SSO-07.02, OI-13).
 * <p>
 * Because {@link EventListenerProvider#onEvent(AdminEvent, boolean)} executes inside the active transaction when
 * {@code AdminEventBuilder.success()} is called, throwing {@link ForbiddenException} rolls back the unauthorized
 * native group or membership change.
 */
public class OrgGroupGuardEventListenerProviderFactory implements EventListenerProviderFactory {

    public static final String ID = "lockhead-groups-guard";

    @Override
    public EventListenerProvider create(KeycloakSession session) {
        return new Guard(session);
    }

    @Override
    public void init(Config.Scope config) {
    }

    @Override
    public void postInit(KeycloakSessionFactory factory) {
    }

    @Override
    public void close() {
    }

    @Override
    public String getId() {
        return ID;
    }

    public static final class Guard implements EventListenerProvider {

        private final KeycloakSession session;

        public Guard(KeycloakSession session) {
            this.session = session;
        }

        @Override
        public void onEvent(Event event) {
        }

        @Override
        public void onEvent(AdminEvent event, boolean includeRepresentation) {
            if (event == null) {
                return;
            }
            String resourceType = event.getResourceTypeAsString();
            if (!ResourceType.GROUP.name().equals(resourceType)
                    && !ResourceType.GROUP_MEMBERSHIP.name().equals(resourceType)) {
                return;
            }
            String path = event.getResourcePath();
            if (path == null || path.startsWith(GroupsAdminResourceProviderFactory.ID)) {
                return;
            }
            RealmModel realm = resolveRealm(event);
            if (realm == null) {
                return;
            }
            GroupModel targetGroup = resolveTargetGroup(realm, path);
            if (targetGroup == null || !GroupService.isOrgGroupOrRoot(targetGroup)) {
                return;
            }
            if (!isCallerIamAdmin(realm, event.getAuthDetails())) {
                throw new ForbiddenException("Only iam.admin may modify /org groups");
            }
        }

        private RealmModel resolveRealm(AdminEvent event) {
            if (event.getRealmId() != null) {
                RealmModel byId = session.realms().getRealm(event.getRealmId());
                if (byId != null) {
                    return byId;
                }
            }
            return session.getContext() == null ? null : session.getContext().getRealm();
        }

        private GroupModel resolveTargetGroup(RealmModel realm, String resourcePath) {
            String[] segments = resourcePath.split("/");
            for (int i = 0; i < segments.length - 1; i++) {
                if ("groups".equals(segments[i])) {
                    String groupId = segments[i + 1];
                    return session.groups().getGroupById(realm, groupId);
                }
            }
            return null;
        }

        private boolean isCallerIamAdmin(RealmModel realm, AuthDetails auth) {
            if (auth == null || auth.getUserId() == null) {
                return false;
            }
            if (auth.getRealmId() != null && !realm.getId().equals(auth.getRealmId())) {
                return false;
            }
            RoleModel adminRole = realm.getRole(LockheadRoles.IAM_ADMIN);
            if (adminRole == null) {
                return false;
            }
            UserModel caller = session.users().getUserById(realm, auth.getUserId());
            return caller != null && caller.hasRole(adminRole);
        }

        @Override
        public void close() {
        }
    }
}
