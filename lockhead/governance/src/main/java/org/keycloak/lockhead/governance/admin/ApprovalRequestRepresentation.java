package org.keycloak.lockhead.governance.admin;

import java.util.Map;

import org.keycloak.lockhead.governance.ApprovalService;
import org.keycloak.lockhead.governance.jpa.ApprovalRequestEntity;

/**
 * JSON representation of one row of {@code LOCKHEAD_APPROVAL_REQUEST} returned by the governance admin API.
 */
public record ApprovalRequestRepresentation(
        String id,
        String realmId,
        String kind,
        String target,
        Map<String, Object> diff,
        String requestedBy,
        String requestedByUsername,
        long requestedAt,
        String requestReason,
        String status,
        String decidedBy,
        String decidedByUsername,
        Long decidedAt,
        String decisionNote,
        Long appliedAt,
        long expiresAt) {

    public static ApprovalRequestRepresentation of(ApprovalRequestEntity entity) {
        return new ApprovalRequestRepresentation(
                entity.getId(),
                entity.getRealmId(),
                entity.getKind(),
                entity.getTarget(),
                ApprovalService.readJson(entity.getDiffJson()),
                entity.getRequestedBy(),
                entity.getRequestedByUsername(),
                entity.getRequestedAt(),
                entity.getRequestReason(),
                entity.getStatus(),
                entity.getDecidedBy(),
                entity.getDecidedByUsername(),
                entity.getDecidedAt(),
                entity.getDecisionNote(),
                entity.getAppliedAt(),
                entity.getExpiresAt());
    }
}
