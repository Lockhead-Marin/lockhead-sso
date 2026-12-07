package org.keycloak.lockhead.groups;

import java.time.Instant;
import java.util.List;
import java.util.Map;

import org.keycloak.models.KeycloakSession;
import org.keycloak.models.RealmModel;

/**
 * Outbound lifecycle hook for group and user organisation changes (FR-SSO-07.06, FR-SSO-06.03, TC-SSO-13).
 * <p>
 * {@code LH-039} ({@code lockhead/outbox}) consumes these events to persist and deliver {@code lockhead.iam.group.changed}
 * and {@code lockhead.iam.user.updated} CloudEvents webhooks transactionally.
 */
public interface GroupLifecycleHook {

    String GROUP_CHANGED = "group.changed";
    String USER_UPDATED = "user.updated";
    String CLOUD_EVENT_GROUP_CHANGED = "lockhead.iam.group.changed";
    String CLOUD_EVENT_USER_UPDATED = "lockhead.iam.user.updated";

    /** Emitted whenever an org unit or functional group is created, updated, dissolved, deleted, or changes membership. */
    record GroupChangedEvent(
            String realmId,
            String groupId,
            String groupName,
            String groupPath,
            String action,
            String userId,
            String reason,
            Instant timestamp,
            Map<String, Object> details) {

        public String type() {
            return GROUP_CHANGED;
        }

        public String cloudEventType() {
            return CLOUD_EVENT_GROUP_CHANGED;
        }
    }

    /** Emitted whenever a user's primary/secondary org units, {@code org_unit_code}, or rule-derived groups change. */
    record UserUpdatedEvent(
            String realmId,
            String userId,
            String username,
            String primaryOrgUnitCode,
            List<String> groups,
            String reason,
            Instant timestamp,
            Map<String, Object> details) {

        public String type() {
            return USER_UPDATED;
        }

        public String cloudEventType() {
            return CLOUD_EVENT_USER_UPDATED;
        }
    }

    default void onGroupChanged(KeycloakSession session, RealmModel realm, GroupChangedEvent event) {
    }

    default void onUserUpdated(KeycloakSession session, RealmModel realm, UserUpdatedEvent event) {
    }
}
