package org.keycloak.lockhead.governance;

import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import org.keycloak.lockhead.governance.jpa.ApprovalRequestEntity;
import org.keycloak.lockhead.governance.jpa.ApprovalRequestStore;
import org.keycloak.models.ClientModel;
import org.keycloak.models.KeycloakSession;
import org.keycloak.models.KeycloakTransactionManager;
import org.keycloak.models.RealmModel;
import org.keycloak.models.UserModel;
import org.keycloak.models.UserProvider;

/**
 * Minimal in-memory Keycloak model for governance unit tests, built with {@link Proxy} (the project accepts no
 * mocking framework). Only the methods the governance classes call are implemented; any other call fails the test.
 */
final class GovernanceFakes {

    private GovernanceFakes() {
    }

    @SuppressWarnings("unchecked")
    static <T> T proxy(Class<T> type, InvocationHandler handler) {
        return (T) Proxy.newProxyInstance(GovernanceFakes.class.getClassLoader(), new Class<?>[] { type },
                (p, m, a) -> {
                    switch (m.getName()) {
                        case "equals":
                            return p == a[0];
                        case "hashCode":
                            return System.identityHashCode(p);
                        case "toString":
                            return type.getSimpleName() + "@fake";
                        default:
                            return handler.invoke(p, m, a);
                    }
                });
    }

    static UnsupportedOperationException unsupported(Method method) {
        return new UnsupportedOperationException("Fake does not implement " + method.getName());
    }

    /** A clock the test moves. */
    static final class MutableClock extends Clock {

        Instant now;

        MutableClock(Instant now) {
            this.now = now;
        }

        void plus(Duration duration) {
            now = now.plus(duration);
        }

        @Override
        public ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return this;
        }

        @Override
        public Instant instant() {
            return now;
        }
    }

    /** In-memory {@link ApprovalRequestStore} mirroring the JPA filtering semantics. */
    static final class InMemoryApprovalRequestStore implements ApprovalRequestStore {

        final Map<String, ApprovalRequestEntity> rows = new LinkedHashMap<>();

        @Override
        public ApprovalRequestEntity save(ApprovalRequestEntity entity) {
            rows.put(entity.getId(), entity);
            return entity;
        }

        @Override
        public ApprovalRequestEntity findById(String realmId, String id) {
            ApprovalRequestEntity entity = rows.get(id);
            return entity != null && realmId != null && realmId.equals(entity.getRealmId()) ? entity : null;
        }

        @Override
        public List<ApprovalRequestEntity> list(String realmId, String status, String kind, String target, int first,
                int max) {
            List<ApprovalRequestEntity> page = new ArrayList<>(rows.values().stream()
                    .filter(e -> realmId.equals(e.getRealmId()))
                    .filter(e -> status == null || status.equals(e.getStatus()))
                    .filter(e -> kind == null || kind.equals(e.getKind()))
                    .filter(e -> target == null || target.equals(e.getTarget()))
                    .sorted(Comparator.comparingLong(ApprovalRequestEntity::getRequestedAt).reversed()
                            .thenComparing(Comparator.comparing(ApprovalRequestEntity::getId).reversed()))
                    .toList());
            int from = Math.max(0, first);
            int to = max <= 0 ? page.size() : Math.min(page.size(), from + max);
            return from >= page.size() ? List.of() : page.subList(from, to);
        }

        @Override
        public long count(String realmId, String status, String kind, String target) {
            return rows.values().stream()
                    .filter(e -> realmId.equals(e.getRealmId()))
                    .filter(e -> status == null || status.equals(e.getStatus()))
                    .filter(e -> kind == null || kind.equals(e.getKind()))
                    .filter(e -> target == null || target.equals(e.getTarget()))
                    .count();
        }

        @Override
        public int expirePendingBefore(String realmId, long nowMillis) {
            int updated = 0;
            for (ApprovalRequestEntity entity : rows.values()) {
                if (realmId.equals(entity.getRealmId())
                        && ApprovalStatus.PENDING.value().equals(entity.getStatus())
                        && entity.getExpiresAt() <= nowMillis) {
                    entity.setStatus(ApprovalStatus.EXPIRED.value());
                    updated++;
                }
            }
            return updated;
        }
    }

    static final class FakeClient {

        final String id = UUID.randomUUID().toString();
        final String clientId;
        String name;
        String description;
        boolean enabled = true;
        int updateClientCalls;
        final Map<String, String> attributes = new LinkedHashMap<>();
        final Set<String> redirectUris = new LinkedHashSet<>();
        final ClientModel model;
        RealmModel realm;

        FakeClient(String clientId, String name) {
            this.clientId = clientId;
            this.name = name;
            model = proxy(ClientModel.class, (p, m, a) -> switch (m.getName()) {
                case "getId" -> id;
                case "getClientId" -> clientId;
                case "getName" -> this.name;
                case "setName" -> {
                    this.name = (String) a[0];
                    yield null;
                }
                case "getDescription" -> description;
                case "setDescription" -> {
                    description = (String) a[0];
                    yield null;
                }
                case "isEnabled" -> enabled;
                case "setEnabled" -> {
                    enabled = (Boolean) a[0];
                    yield null;
                }
                case "getAttribute" -> attributes.get((String) a[0]);
                case "setAttribute" -> {
                    attributes.put((String) a[0], (String) a[1]);
                    yield null;
                }
                case "removeAttribute" -> {
                    attributes.remove((String) a[0]);
                    yield null;
                }
                case "getRedirectUris" -> redirectUris;
                case "setRedirectUris" -> {
                    redirectUris.clear();
                    redirectUris.addAll((Set<String>) a[0]);
                    yield null;
                }
                case "updateClient" -> {
                    updateClientCalls++;
                    yield null;
                }
                case "getRealm" -> realm;
                default -> throw unsupported(m);
            });
        }

        FakeClient attribute(String name, String value) {
            attributes.put(name, value);
            return this;
        }
    }

    static final class FakeUser {

        final String id = UUID.randomUUID().toString();
        final String username;
        String email;
        boolean enabled = true;
        final UserModel model;

        FakeUser(String username) {
            this.username = username;
            model = proxy(UserModel.class, (p, m, a) -> switch (m.getName()) {
                case "getId" -> id;
                case "getUsername" -> username;
                case "getEmail" -> email;
                case "isEnabled" -> enabled;
                case "getCreatedTimestamp" -> 0L;
                default -> throw unsupported(m);
            });
        }
    }

    /** One realm with clients and users, the session that reaches them, and a rollback-only marker. */
    static final class World {

        final String realmId = UUID.randomUUID().toString();
        final String realmName;
        final Map<String, String> realmAttributes = new LinkedHashMap<>();
        final List<FakeClient> clients = new ArrayList<>();
        final List<FakeUser> users = new ArrayList<>();
        final Map<String, Object> sessionAttributes = new LinkedHashMap<>();
        boolean rollbackOnly;
        final RealmModel realm;
        final KeycloakSession session;

        World(String realmName) {
            this.realmName = realmName;
            final RealmModel[] realmRef = new RealmModel[1];
            realm = proxy(RealmModel.class, (p, m, a) -> switch (m.getName()) {
                case "getId" -> realmId;
                case "getName" -> realmName;
                case "getAttribute" -> realmAttributes.get((String) a[0]);
                case "setAttribute" -> {
                    realmAttributes.put((String) a[0], String.valueOf(a[1]));
                    yield null;
                }
                case "getClientById" -> clients.stream()
                        .filter(c -> c.id.equals(a[0])).map(c -> c.model).findFirst().orElse(null);
                case "getClientByClientId" -> clients.stream()
                        .filter(c -> c.clientId.equals(a[0])).map(c -> c.model).findFirst().orElse(null);
                case "addClient" -> {
                    FakeClient added = new FakeClient((String) a[0], null);
                    added.realm = realmRef[0];
                    clients.add(added);
                    yield added.model;
                }
                case "getRole" -> null;
                default -> throw unsupported(m);
            });
            realmRef[0] = realm;
            KeycloakTransactionManager transactions = proxy(KeycloakTransactionManager.class, (p, m, a) -> switch (m.getName()) {
                case "setRollbackOnly" -> {
                    rollbackOnly = true;
                    yield null;
                }
                case "isRollbackOnly" -> rollbackOnly;
                case "isActive" -> true;
                default -> throw unsupported(m);
            });
            UserProvider userProvider = proxy(UserProvider.class, (p, m, a) -> switch (m.getName()) {
                case "getUserById" -> users.stream()
                        .filter(u -> u.id.equals(a[1])).map(u -> u.model).findFirst().orElse(null);
                case "getUserByUsername" -> users.stream()
                        .filter(u -> u.username.equalsIgnoreCase((String) a[1])).map(u -> u.model).findFirst()
                        .orElse(null);
                default -> throw unsupported(m);
            });
            session = proxy(KeycloakSession.class, (p, m, a) -> switch (m.getName()) {
                case "users" -> userProvider;
                case "getTransactionManager" -> transactions;
                case "getAttribute" -> sessionAttributes.get((String) a[0]);
                case "setAttribute" -> {
                    sessionAttributes.put((String) a[0], a[1]);
                    yield null;
                }
                case "removeAttribute" -> {
                    sessionAttributes.remove((String) a[0]);
                    yield null;
                }
                default -> throw unsupported(m);
            });
        }

        FakeClient client(String clientId) {
            FakeClient client = new FakeClient(clientId, clientId);
            client.realm = realm;
            clients.add(client);
            return client;
        }

        FakeUser user(String username) {
            FakeUser user = new FakeUser(username);
            users.add(user);
            return user;
        }
    }
}
