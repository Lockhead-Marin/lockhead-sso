package org.keycloak.lockhead.governance;

import java.util.Locale;

/**
 * Lifecycle states of a {@code LOCKHEAD_APPROVAL_REQUEST} row (data-model.md, LH-009).
 */
public enum ApprovalStatus {

    PENDING("pending"),
    APPROVED("approved"),
    REJECTED("rejected"),
    EXPIRED("expired"),
    APPLIED("applied");

    private final String value;

    ApprovalStatus(String value) {
        this.value = value;
    }

    public String value() {
        return value;
    }

    public static ApprovalStatus parse(String raw) {
        if (raw == null || raw.isBlank()) {
            throw GovernanceProblem.invalid("status",
                    "status must be one of pending, approved, rejected, expired, applied");
        }
        String normalized = raw.strip().toLowerCase(Locale.ROOT);
        for (ApprovalStatus status : values()) {
            if (status.value.equals(normalized)) {
                return status;
            }
        }
        throw GovernanceProblem.invalid("status",
                "status must be one of pending, approved, rejected, expired, applied");
    }
}
