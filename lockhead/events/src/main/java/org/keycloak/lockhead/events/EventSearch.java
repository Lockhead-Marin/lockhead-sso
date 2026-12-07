package org.keycloak.lockhead.events;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

import jakarta.persistence.EntityManager;
import jakarta.persistence.TypedQuery;
import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.CriteriaQuery;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;

import org.keycloak.connections.jpa.JpaConnectionProvider;
import org.keycloak.lockhead.events.jpa.AuthEventEntity;
import org.keycloak.models.KeycloakSession;

/**
 * Read API over {@code LOCKHEAD_AUTH_EVENT} for the admin endpoints and for other Lockhead modules
 * (login alerts, device trust, account history):
 * <pre>
 * List&lt;AuthEventEntity&gt; recent = EventSearch.realm(session, realm.getId())
 *         .user(user.getId()).types("LOGIN", "LOGIN_ERROR").from(since).max(50).list();
 * </pre>
 * Results are newest first. Every filter is optional except the realm; time bounds are epoch milliseconds,
 * {@code from} inclusive and {@code to} exclusive.
 */
public final class EventSearch {

    private final KeycloakSession session;
    private final String realmId;
    private String userId;
    private String ipAddress;
    private List<String> types = List.of();
    private String category;
    private String clientId;
    private List<String> risks = List.of();
    private String result;
    private String sessionId;
    private String deviceFingerprint;
    private Long from;
    private Long to;
    private int first;
    private int max = 100;

    private EventSearch(KeycloakSession session, String realmId) {
        this.session = session;
        this.realmId = realmId;
    }

    public static EventSearch realm(KeycloakSession session, String realmId) {
        if (realmId == null) {
            throw new IllegalArgumentException("realmId");
        }
        return new EventSearch(session, realmId);
    }

    public EventSearch user(String userId) {
        this.userId = userId;
        return this;
    }

    public EventSearch ipAddress(String ipAddress) {
        this.ipAddress = ipAddress;
        return this;
    }

    /** Event types such as {@code LOGIN}, {@code LOGIN_ERROR} or {@code ADMIN_UPDATE}. */
    public EventSearch types(String... types) {
        return types(List.of(types));
    }

    public EventSearch types(List<String> types) {
        this.types = types == null ? List.of() : List.copyOf(types);
        return this;
    }

    /** {@link AuthEventEntity#CATEGORY_USER} or {@link AuthEventEntity#CATEGORY_ADMIN}. */
    public EventSearch category(String category) {
        this.category = category;
        return this;
    }

    public EventSearch client(String clientId) {
        this.clientId = clientId;
        return this;
    }

    public EventSearch risks(List<String> risks) {
        this.risks = risks == null ? List.of() : List.copyOf(risks);
        return this;
    }

    /** {@link AuthEventEntity#RESULT_SUCCESS} or {@link AuthEventEntity#RESULT_FAILURE}. */
    public EventSearch result(String result) {
        this.result = result;
        return this;
    }

    public EventSearch session(String sessionId) {
        this.sessionId = sessionId;
        return this;
    }

    public EventSearch deviceFingerprint(String deviceFingerprint) {
        this.deviceFingerprint = deviceFingerprint;
        return this;
    }

    public EventSearch from(Long fromMillis) {
        this.from = fromMillis;
        return this;
    }

    public EventSearch to(Long toMillis) {
        this.to = toMillis;
        return this;
    }

    public EventSearch first(int first) {
        this.first = Math.max(0, first);
        return this;
    }

    public EventSearch max(int max) {
        this.max = Math.max(0, max);
        return this;
    }

    public List<AuthEventEntity> list() {
        return query().getResultList();
    }

    public Stream<AuthEventEntity> stream() {
        return query().getResultStream();
    }

    public long count() {
        EntityManager em = em();
        CriteriaBuilder cb = em.getCriteriaBuilder();
        CriteriaQuery<Long> cq = cb.createQuery(Long.class);
        Root<AuthEventEntity> root = cq.from(AuthEventEntity.class);
        cq.select(cb.count(root)).where(predicates(cb, root));
        return em.createQuery(cq).getSingleResult();
    }

    private TypedQuery<AuthEventEntity> query() {
        EntityManager em = em();
        CriteriaBuilder cb = em.getCriteriaBuilder();
        CriteriaQuery<AuthEventEntity> cq = cb.createQuery(AuthEventEntity.class);
        Root<AuthEventEntity> root = cq.from(AuthEventEntity.class);
        cq.select(root).where(predicates(cb, root)).orderBy(cb.desc(root.get("time")), cb.desc(root.get("id")));
        return em.createQuery(cq).setFirstResult(first).setMaxResults(max);
    }

    private Predicate[] predicates(CriteriaBuilder cb, Root<AuthEventEntity> root) {
        List<Predicate> p = new ArrayList<>();
        p.add(cb.equal(root.get("realmId"), realmId));
        equal(cb, root, p, "userId", userId);
        equal(cb, root, p, "ipAddress", ipAddress);
        equal(cb, root, p, "category", category);
        equal(cb, root, p, "clientId", clientId);
        equal(cb, root, p, "result", result);
        equal(cb, root, p, "sessionId", sessionId);
        equal(cb, root, p, "deviceFingerprint", deviceFingerprint);
        if (!types.isEmpty()) {
            p.add(root.get("type").in(types));
        }
        if (!risks.isEmpty()) {
            p.add(root.get("risk").in(risks));
        }
        if (from != null) {
            p.add(cb.greaterThanOrEqualTo(root.get("time"), from));
        }
        if (to != null) {
            p.add(cb.lessThan(root.get("time"), to));
        }
        return p.toArray(Predicate[]::new);
    }

    private static void equal(CriteriaBuilder cb, Root<AuthEventEntity> root, List<Predicate> p, String attribute,
            String value) {
        if (value != null) {
            p.add(cb.equal(root.get(attribute), value));
        }
    }

    private EntityManager em() {
        return session.getProvider(JpaConnectionProvider.class).getEntityManager();
    }
}
