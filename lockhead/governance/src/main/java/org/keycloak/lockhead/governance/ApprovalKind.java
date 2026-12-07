package org.keycloak.lockhead.governance;

import java.util.List;
import java.util.Locale;

/**
 * Approval request kinds supported by {@code lockhead/governance} (data-model.md, LH-009).
 */
public final class ApprovalKind {

    public static final String CLIENT_CREATE = "client_create";
    public static final String CLIENT_UPDATE = "client_update";
    public static final String POLICY_CHANGE = "policy_change";
    public static final String MFA_RESET_PRIVILEGED = "mfa_reset_privileged";
    public static final String IDP_CREATE = "idp_create";

    public static final List<String> ALL = List.of(
            CLIENT_CREATE,
            CLIENT_UPDATE,
            POLICY_CHANGE,
            MFA_RESET_PRIVILEGED,
            IDP_CREATE);

    private ApprovalKind() {
    }

    public static String normalize(String kind) {
        if (kind == null || kind.isBlank()) {
            throw GovernanceProblem.invalid("kind", "kind is required");
        }
        return kind.strip().toLowerCase(Locale.ROOT);
    }
}
