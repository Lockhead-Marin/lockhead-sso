package org.keycloak.lockhead.clients;

import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Stream;

import org.keycloak.models.AuthenticatedClientSessionModel;
import org.keycloak.models.ClientModel;
import org.keycloak.models.KeycloakSession;
import org.keycloak.models.ProtocolMapperModel;
import org.keycloak.models.RealmModel;
import org.keycloak.models.UserModel;
import org.keycloak.models.UserProvider;
import org.keycloak.models.UserSessionModel;
import org.keycloak.models.UserSessionProvider;

/**
 * Minimal in-memory Keycloak model for unit tests, built with {@link Proxy} (the project accepts no mocking
 * framework). Only the methods the clients module calls are implemented; any other call fails the test.
 */
final class Fakes {

    private Fakes() {
    }

    @SuppressWarnings("unchecked")
    static <T> T proxy(Class<T> type, InvocationHandler handler) {
        return (T) Proxy.newProxyInstance(Fakes.class.getClassLoader(), new Class<?>[] { type }, (p, m, a) -> {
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

    static final class FakeClient {
        final String id = UUID.randomUUID().toString();
        final String clientId;
        String name;
        String description;
        String rootUrl;
        String baseUrl;
        String protocol;
        String secret;
        String clientAuthenticatorType;
        boolean enabled = true;
        boolean publicClient;
        boolean standardFlowEnabled = true;
        boolean implicitFlowEnabled;
        boolean directAccessGrantsEnabled;
        boolean serviceAccountsEnabled;
        final Map<String, String> attributes = new HashMap<>();
        Set<String> redirectUris = new LinkedHashSet<>();
        Set<String> webOrigins = new LinkedHashSet<>();
        final List<ProtocolMapperModel> protocolMappers = new ArrayList<>();
        final ClientModel model;

        FakeClient(String clientId) {
            this.clientId = clientId;
            model = proxy(ClientModel.class, (p, m, a) -> switch (m.getName()) {
                case "getId" -> id;
                case "getClientId" -> clientId;
                case "getName" -> name;
                case "setName" -> {
                    name = (String) a[0];
                    yield null;
                }
                case "getDescription" -> description;
                case "setDescription" -> {
                    description = (String) a[0];
                    yield null;
                }
                case "getRootUrl" -> rootUrl;
                case "setRootUrl" -> {
                    rootUrl = (String) a[0];
                    yield null;
                }
                case "getBaseUrl" -> baseUrl;
                case "setBaseUrl" -> {
                    baseUrl = (String) a[0];
                    yield null;
                }
                case "getProtocol" -> protocol;
                case "setProtocol" -> {
                    protocol = (String) a[0];
                    yield null;
                }
                case "getSecret" -> secret;
                case "setSecret" -> {
                    secret = (String) a[0];
                    yield null;
                }
                case "getClientAuthenticatorType" -> clientAuthenticatorType;
                case "setClientAuthenticatorType" -> {
                    clientAuthenticatorType = (String) a[0];
                    yield null;
                }
                case "isEnabled" -> enabled;
                case "setEnabled" -> {
                    enabled = (Boolean) a[0];
                    yield null;
                }
                case "isPublicClient" -> publicClient;
                case "setPublicClient" -> {
                    publicClient = (Boolean) a[0];
                    yield null;
                }
                case "isStandardFlowEnabled" -> standardFlowEnabled;
                case "setStandardFlowEnabled" -> {
                    standardFlowEnabled = (Boolean) a[0];
                    yield null;
                }
                case "isImplicitFlowEnabled" -> implicitFlowEnabled;
                case "setImplicitFlowEnabled" -> {
                    implicitFlowEnabled = (Boolean) a[0];
                    yield null;
                }
                case "isDirectAccessGrantsEnabled" -> directAccessGrantsEnabled;
                case "setDirectAccessGrantsEnabled" -> {
                    directAccessGrantsEnabled = (Boolean) a[0];
                    yield null;
                }
                case "isServiceAccountsEnabled" -> serviceAccountsEnabled;
                case "setServiceAccountsEnabled" -> {
                    serviceAccountsEnabled = (Boolean) a[0];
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
                case "getRedirectUris" -> new LinkedHashSet<>(redirectUris);
                case "setRedirectUris" -> {
                    redirectUris = new LinkedHashSet<>((Set<String>) a[0]);
                    yield null;
                }
                case "getWebOrigins" -> new LinkedHashSet<>(webOrigins);
                case "setWebOrigins" -> {
                    webOrigins = new LinkedHashSet<>((Set<String>) a[0]);
                    yield null;
                }
                case "addProtocolMapper" -> {
                    protocolMappers.add((ProtocolMapperModel) a[0]);
                    yield null;
                }
                case "getProtocolMapperByName" -> protocolMappers.stream()
                        .filter(x -> x.getName().equals((String) a[1]))
                        .findFirst()
                        .orElse(null);
                case "getProtocolMappersStream" -> new ArrayList<>(protocolMappers).stream();
                default -> throw unsupported(m);
            });
        }

        FakeClient attribute(String name, String value) {
            attributes.put(name, value);
            return this;
        }

        ProtocolMapperModel mapperByName(String name) {
            return protocolMappers.stream().filter(m -> name.equals(m.getName())).findFirst().orElse(null);
        }
    }

    static final class FakeUserSession {
        final String id = UUID.randomUUID().toString();
        final String clientId;
        final FakeUser user;
        final boolean offline;
        final UserSessionModel model;
        boolean removed;

        FakeUserSession(String clientId, FakeUser user, boolean offline) {
            this.clientId = clientId;
            this.user = user;
            this.offline = offline;
            model = proxy(UserSessionModel.class, (p, m, a) -> switch (m.getName()) {
                case "getId" -> id;
                case "getUser" -> user.model;
                case "isOffline" -> offline;
                case "getAuthenticatedClientSessions" -> Map.<String, AuthenticatedClientSessionModel>of();
                default -> throw unsupported(m);
            });
        }
    }

    static final class FakeUser {
        final String id = UUID.randomUUID().toString();
        final String username;
        boolean enabled = true;
        final UserModel model;

        FakeUser(String username) {
            this.username = username;
            model = proxy(UserModel.class, (p, m, a) -> switch (m.getName()) {
                case "getId" -> id;
                case "getUsername" -> username;
                case "isEnabled" -> enabled;
                default -> throw unsupported(m);
            });
        }
    }

    /** One realm with clients, users, and the session that reaches them. */
    static final class World {
        final Map<String, String> realmAttributes = new HashMap<>();
        final List<FakeClient> clients = new ArrayList<>();
        final List<FakeUser> users = new ArrayList<>();
        final List<FakeUserSession> sessions = new ArrayList<>();
        final List<String> removedSessions = new ArrayList<>();
        final RealmModel realm;
        final KeycloakSession session;

        World() {
            realm = proxy(RealmModel.class, (p, m, a) -> switch (m.getName()) {
                case "getId", "getName" -> "lockhead";
                case "getAttribute" -> realmAttributes.get((String) a[0]);
                case "setAttribute" -> {
                    realmAttributes.put((String) a[0], (String) a[1]);
                    yield null;
                }
                case "getClientsStream" -> clients.stream().map(c -> c.model);
                case "addClient" -> client((String) a[0]).model;
                case "getClientById" -> clients.stream()
                        .filter(c -> c.id.equals(a[0]))
                        .map(c -> c.model)
                        .findFirst()
                        .orElse(null);
                case "getClientByClientId" -> clients.stream()
                        .filter(c -> c.clientId.equals(a[0]))
                        .map(c -> c.model)
                        .findFirst()
                        .orElse(null);
                default -> throw unsupported(m);
            });
            UserProvider userProvider = proxy(UserProvider.class, (p, m, a) -> switch (m.getName()) {
                case "getUserByUsername" -> users.stream()
                        .filter(u -> u.username.equalsIgnoreCase((String) a[1]))
                        .map(u -> u.model)
                        .findFirst()
                        .orElse(null);
                default -> throw unsupported(m);
            });
            UserSessionProvider sessionsProvider = proxy(UserSessionProvider.class, (p, m, a) -> switch (m.getName()) {
                case "getUserSessionsStream" -> clientSessions((ClientModel) a[1], false);
                case "readOnlyStreamUserSessions" -> clientSessions((ClientModel) a[1], false);
                case "readOnlyStreamOfflineUserSessions" -> clientSessions((ClientModel) a[1], true);
                case "getActiveUserSessions" -> (long) clientSessions((ClientModel) a[1], false).count();
                case "removeUserSession" -> {
                    removeSession((UserSessionModel) a[1], false);
                    yield null;
                }
                case "removeOfflineUserSession" -> {
                    removeSession((UserSessionModel) a[1], true);
                    yield null;
                }
                default -> throw unsupported(m);
            });
            session = proxy(KeycloakSession.class, (p, m, a) -> switch (m.getName()) {
                case "users" -> userProvider;
                case "sessions" -> sessionsProvider;
                default -> throw unsupported(m);
            });
        }

        private Stream<UserSessionModel> clientSessions(ClientModel client, boolean offline) {
            return sessions.stream()
                    .filter(s -> !s.removed && s.offline == offline)
                    .filter(s -> s.clientId.equals(client.getClientId()))
                    .map(s -> s.model);
        }

        private void removeSession(UserSessionModel userSession, boolean offline) {
            sessions.stream()
                    .filter(s -> s.id.equals(userSession.getId()) && s.offline == offline)
                    .findFirst()
                    .ifPresent(s -> {
                        s.removed = true;
                        removedSessions.add(s.id);
                    });
        }

        FakeClient client(String clientId) {
            FakeClient client = new FakeClient(clientId);
            clients.add(client);
            return client;
        }

        FakeUser user(String username) {
            FakeUser user = new FakeUser(username);
            users.add(user);
            return user;
        }

        FakeUserSession onlineSession(FakeClient client, FakeUser user) {
            FakeUserSession session = new FakeUserSession(client.clientId, user, false);
            sessions.add(session);
            return session;
        }

        FakeUserSession offlineSession(FakeClient client, FakeUser user) {
            FakeUserSession session = new FakeUserSession(client.clientId, user, true);
            sessions.add(session);
            return session;
        }

        FakeClient byClientId(String clientId) {
            return clients.stream().filter(c -> c.clientId.equals(clientId)).findFirst().orElseThrow();
        }
    }
}
