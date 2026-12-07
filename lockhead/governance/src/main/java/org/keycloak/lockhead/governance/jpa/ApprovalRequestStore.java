package org.keycloak.lockhead.governance.jpa;

import java.util.List;

/**
 * Persistence contract for {@link ApprovalRequestEntity}.
 */
public interface ApprovalRequestStore {

    ApprovalRequestEntity save(ApprovalRequestEntity entity);

    ApprovalRequestEntity findById(String realmId, String id);

    List<ApprovalRequestEntity> list(String realmId, String status, String kind, String target, int first, int max);

    long count(String realmId, String status, String kind, String target);

    /**
     * Marks all {@code pending} requests in {@code realmId} whose {@code expiresAt <= nowMillis} as {@code expired}.
     *
     * @return number of expired rows updated
     */
    int expirePendingBefore(String realmId, long nowMillis);
}
