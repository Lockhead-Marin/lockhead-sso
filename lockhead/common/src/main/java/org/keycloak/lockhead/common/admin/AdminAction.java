package org.keycloak.lockhead.common.admin;

import jakarta.ws.rs.BadRequestException;

import org.keycloak.events.admin.OperationType;
import org.keycloak.services.resources.admin.AdminEventBuilder;

/**
 * Records an admin action as a Keycloak admin event that always carries a reason.
 * <pre>
 * context.action().operation(OperationType.ACTION).resource("LOCKHEAD_USER")
 *         .path("users", userId, "lock").reason(reason).record();
 * </pre>
 * {@link #record()} throws 400 when the reason is blank, before anything is recorded,
 * so call it before changing state or let the transaction roll back.
 */
public final class AdminAction {

    /** Admin event detail key holding the reason. */
    public static final String REASON = "reason";

    private final AdminEventBuilder adminEvent;
    private OperationType operation = OperationType.ACTION;
    private String resourceType;
    private String[] path = new String[0];
    private Object representation;
    private String reason;

    private AdminAction(AdminEventBuilder adminEvent) {
        this.adminEvent = adminEvent;
    }

    public static AdminAction of(AdminEventBuilder adminEvent) {
        return new AdminAction(adminEvent);
    }

    public AdminAction operation(OperationType operation) {
        this.operation = operation;
        return this;
    }

    /** Resource type of the admin event, for example {@code LOCKHEAD_USER}. */
    public AdminAction resource(String resourceType) {
        this.resourceType = resourceType;
        return this;
    }

    /** Path of the affected resource relative to the realm, for example {@code "users", id}. */
    public AdminAction path(String... pathElements) {
        this.path = pathElements;
        return this;
    }

    /** Optional representation; secrets are stripped by the admin event builder. */
    public AdminAction representation(Object representation) {
        this.representation = representation;
        return this;
    }

    public AdminAction reason(String reason) {
        this.reason = reason;
        return this;
    }

    /** Validates the reason without recording anything. */
    public AdminAction validate() {
        if (resourceType == null || resourceType.isBlank()) {
            throw new IllegalStateException("Admin action needs a resource type");
        }
        requireReason(reason);
        return this;
    }

    public void record() {
        validate();
        adminEvent.operation(operation)
                .resource(resourceType)
                .resourcePath(path)
                .representation(representation)
                .detail(REASON, reason.strip())
                .success();
    }

    public static boolean isValidReason(String reason) {
        return reason != null && !reason.isBlank();
    }

    /** Throws 400 when the reason is null or blank, else returns it stripped. */
    public static String requireReason(String reason) {
        if (!isValidReason(reason)) {
            throw new BadRequestException("A reason is required");
        }
        return reason.strip();
    }
}
