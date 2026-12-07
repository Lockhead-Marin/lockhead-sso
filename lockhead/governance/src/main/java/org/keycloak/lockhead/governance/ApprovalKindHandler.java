package org.keycloak.lockhead.governance;

import java.util.Map;

import org.keycloak.lockhead.governance.jpa.ApprovalRequestEntity;
import org.keycloak.models.KeycloakSession;
import org.keycloak.models.RealmModel;

/**
 * SPI implemented by Lockhead modules to register a two-person approval kind with validation and apply callbacks
 * (LH-009, used by LH-010, LH-018, LH-020, LH-036).
 */
public interface ApprovalKindHandler {

    /**
     * The kind identifier, such as {@link ApprovalKind#CLIENT_UPDATE} or {@link ApprovalKind#POLICY_CHANGE}.
     */
    String kind();

    /**
     * Validates the target and proposed diff when the approval request is created and again immediately before it is
     * applied. Throws {@link GovernanceProblem} when the diff is invalid or when target state has drifted so the
     * change can no longer be applied.
     */
    void validate(KeycloakSession session, RealmModel realm, String target, Map<String, Object> diff);

    /**
     * Applies the approved diff to the realm or target entity. Executed inside {@link ApprovalExecution} so the
     * native admin guard permits the mutation.
     *
     * @return optional result metadata to include in the approval event
     */
    Object apply(KeycloakSession session, RealmModel realm, ApprovalRequestEntity request, Map<String, Object> diff);
}
