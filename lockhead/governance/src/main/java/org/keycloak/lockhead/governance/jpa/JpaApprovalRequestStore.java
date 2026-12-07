package org.keycloak.lockhead.governance.jpa;

import java.util.ArrayList;
import java.util.List;

import jakarta.persistence.EntityManager;
import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.CriteriaQuery;
import jakarta.persistence.criteria.CriteriaUpdate;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;

import org.keycloak.connections.jpa.JpaConnectionProvider;
import org.keycloak.lockhead.governance.ApprovalStatus;
import org.keycloak.models.KeycloakSession;

/**
 * JPA-backed {@link ApprovalRequestStore} over {@code LOCKHEAD_APPROVAL_REQUEST}.
 */
public final class JpaApprovalRequestStore implements ApprovalRequestStore {

    private final KeycloakSession session;

    public JpaApprovalRequestStore(KeycloakSession session) {
        this.session = session;
    }

    @Override
    public ApprovalRequestEntity save(ApprovalRequestEntity entity) {
        EntityManager em = em();
        if (em.contains(entity)) {
            em.flush();
            return entity;
        }
        ApprovalRequestEntity existing = entity.getId() == null ? null
                : em.find(ApprovalRequestEntity.class, entity.getId());
        if (existing == null) {
            em.persist(entity);
            em.flush();
            return entity;
        }
        ApprovalRequestEntity merged = em.merge(entity);
        em.flush();
        return merged;
    }

    @Override
    public ApprovalRequestEntity findById(String realmId, String id) {
        if (realmId == null || id == null) {
            return null;
        }
        ApprovalRequestEntity entity = em().find(ApprovalRequestEntity.class, id);
        if (entity == null || !realmId.equals(entity.getRealmId())) {
            return null;
        }
        return entity;
    }

    @Override
    public List<ApprovalRequestEntity> list(String realmId, String status, String kind, String target, int first,
            int max) {
        EntityManager em = em();
        CriteriaBuilder cb = em.getCriteriaBuilder();
        CriteriaQuery<ApprovalRequestEntity> cq = cb.createQuery(ApprovalRequestEntity.class);
        Root<ApprovalRequestEntity> root = cq.from(ApprovalRequestEntity.class);
        cq.select(root)
                .where(predicates(cb, root, realmId, status, kind, target))
                .orderBy(cb.desc(root.get("requestedAt")), cb.desc(root.get("id")));
        return em.createQuery(cq)
                .setFirstResult(Math.max(0, first))
                .setMaxResults(Math.max(0, max))
                .getResultList();
    }

    @Override
    public long count(String realmId, String status, String kind, String target) {
        EntityManager em = em();
        CriteriaBuilder cb = em.getCriteriaBuilder();
        CriteriaQuery<Long> cq = cb.createQuery(Long.class);
        Root<ApprovalRequestEntity> root = cq.from(ApprovalRequestEntity.class);
        cq.select(cb.count(root)).where(predicates(cb, root, realmId, status, kind, target));
        return em.createQuery(cq).getSingleResult();
    }

    @Override
    public int expirePendingBefore(String realmId, long nowMillis) {
        EntityManager em = em();
        CriteriaBuilder cb = em.getCriteriaBuilder();
        CriteriaUpdate<ApprovalRequestEntity> cu = cb.createCriteriaUpdate(ApprovalRequestEntity.class);
        Root<ApprovalRequestEntity> root = cu.from(ApprovalRequestEntity.class);
        cu.set(root.get("status"), ApprovalStatus.EXPIRED.value())
                .where(
                        cb.equal(root.get("realmId"), realmId),
                        cb.equal(root.get("status"), ApprovalStatus.PENDING.value()),
                        cb.lessThanOrEqualTo(root.get("expiresAt"), nowMillis));
        return em.createQuery(cu).executeUpdate();
    }

    private static Predicate[] predicates(CriteriaBuilder cb, Root<ApprovalRequestEntity> root, String realmId,
            String status, String kind, String target) {
        List<Predicate> p = new ArrayList<>();
        p.add(cb.equal(root.get("realmId"), realmId));
        if (status != null && !status.isBlank()) {
            p.add(cb.equal(root.get("status"), status));
        }
        if (kind != null && !kind.isBlank()) {
            p.add(cb.equal(root.get("kind"), kind));
        }
        if (target != null && !target.isBlank()) {
            p.add(cb.equal(root.get("target"), target));
        }
        return p.toArray(Predicate[]::new);
    }

    private EntityManager em() {
        return session.getProvider(JpaConnectionProvider.class).getEntityManager();
    }
}
