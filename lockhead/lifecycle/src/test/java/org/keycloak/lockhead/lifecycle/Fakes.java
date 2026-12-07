package org.keycloak.lockhead.lifecycle;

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
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Stream;

import org.keycloak.credential.CredentialModel;
import org.keycloak.models.GroupModel;
import org.keycloak.models.GroupProvider;
import org.keycloak.models.KeycloakSession;
import org.keycloak.models.RealmModel;
import org.keycloak.models.SubjectCredentialManager;
import org.keycloak.models.UserModel;
import org.keycloak.models.UserProvider;
import org.keycloak.models.UserSessionProvider;

/**
 * Minimal in-memory Keycloak model for unit tests, built with {@link Proxy} (the project accepts no mocking
 * framework). Only the methods the lifecycle calls are implemented; any other call fails the test.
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

    static final class FakeGroup {
        final String id = UUID.randomUUID().toString();
        final String name;
        final FakeGroup parent;
        final Map<String, List<String>> attributes = new HashMap<>();
        final List<FakeGroup> children = new ArrayList<>();
        final GroupModel model;

        FakeGroup(String name, FakeGroup parent, String orgUnitCode) {
            this.name = name;
            this.parent = parent;
            if (orgUnitCode != null) {
                attributes.put(LifecycleAttributes.ORG_UNIT_CODE, List.of(orgUnitCode));
            }
            if (parent != null) {
                parent.children.add(this);
            }
            model = proxy(GroupModel.class, (p, m, a) -> switch (m.getName()) {
                case "getId" -> id;
                case "getName" -> name;
                case "getParent" -> parent == null ? null : parent.model;
                case "getParentId" -> parent == null ? null : parent.id;
                case "getFirstAttribute" -> first(attributes, (String) a[0]);
                case "getSubGroupsStream" -> children.stream().map(c -> c.model);
                default -> throw unsupported(m);
            });
        }
    }

    static final class FakeUser {
        final String id = UUID.randomUUID().toString();
        String username;
        String email;
        String firstName;
        String lastName;
        boolean enabled = true;
        boolean emailVerified;
        final Map<String, List<String>> attributes = new LinkedHashMap<>();
        final Set<String> requiredActions = new LinkedHashSet<>();
        final Set<GroupModel> groups = new LinkedHashSet<>();
        final List<CredentialModel> credentials = new ArrayList<>();
        final UserModel model;

        FakeUser(String username) {
            this.username = username;
            SubjectCredentialManager credentialManager = proxy(SubjectCredentialManager.class,
                    (p, m, a) -> switch (m.getName()) {
                        case "getStoredCredentialsStream" -> new ArrayList<>(credentials).stream();
                        case "getStoredCredentialsByTypeStream" -> new ArrayList<>(credentials).stream()
                                .filter(c -> c.getType().equals(a[0]));
                        case "removeStoredCredentialById" -> credentials.removeIf(c -> c.getId().equals(a[0]));
                        default -> throw unsupported(m);
                    });
            model = proxy(UserModel.class, (p, m, a) -> switch (m.getName()) {
                case "getId" -> id;
                case "getUsername" -> this.username;
                case "getEmail" -> email;
                case "setEmail" -> {
                    email = (String) a[0];
                    yield null;
                }
                case "getFirstName" -> firstName;
                case "getLastName" -> lastName;
                case "isEnabled" -> enabled;
                case "setEnabled" -> {
                    enabled = (Boolean) a[0];
                    yield null;
                }
                case "setEmailVerified" -> {
                    emailVerified = (Boolean) a[0];
                    yield null;
                }
                case "getCreatedTimestamp" -> 0L;
                case "getServiceAccountClientLink" -> null;
                case "getFirstAttribute" -> first(attributes, (String) a[0]);
                case "setSingleAttribute" -> {
                    attributes.put((String) a[0], List.of((String) a[1]));
                    yield null;
                }
                case "removeAttribute" -> {
                    attributes.remove((String) a[0]);
                    yield null;
                }
                case "addRequiredAction" -> {
                    requiredActions.add(a[0].toString());
                    yield null;
                }
                case "getRequiredActionsStream" -> requiredActions.stream();
                case "joinGroup" -> {
                    groups.add((GroupModel) a[0]);
                    yield null;
                }
                case "credentialManager" -> credentialManager;
                default -> throw unsupported(m);
            });
        }

        FakeUser attribute(String name, String value) {
            attributes.put(name, List.of(value));
            return this;
        }

        FakeUser credential(String type) {
            CredentialModel credential = new CredentialModel();
            credential.setId(UUID.randomUUID().toString());
            credential.setType(type);
            credentials.add(credential);
            return this;
        }
    }

    /** One realm with users and groups, and the session that reaches them. */
    static final class World {
        final Map<String, String> realmAttributes = new HashMap<>();
        final List<FakeUser> users = new ArrayList<>();
        final List<FakeGroup> groups = new ArrayList<>();
        final List<String> sessionsRemovedFor = new ArrayList<>();
        final RealmModel realm = proxy(RealmModel.class, (p, m, a) -> switch (m.getName()) {
            case "getId", "getName" -> "lockhead";
            case "getAttribute" -> realmAttributes.get((String) a[0]);
            case "isBruteForceProtected" -> false;
            default -> throw unsupported(m);
        });
        final KeycloakSession session;

        World() {
            UserProvider userProvider = proxy(UserProvider.class, (p, m, a) -> switch (m.getName()) {
                case "getUserById" -> find(u -> u.id.equals(a[1]));
                case "getUserByUsername" -> find(u -> u.username.equalsIgnoreCase((String) a[1]));
                case "getUserByEmail" -> find(u -> u.email != null && u.email.equalsIgnoreCase((String) a[1]));
                case "searchForUserByUserAttributeStream" -> users.stream()
                        .filter(u -> Objects.equals(first(u.attributes, (String) a[1]), a[2])).map(u -> u.model);
                case "searchForUserStream" -> searchPage(a);
                default -> throw unsupported(m);
            });
            GroupProvider groupProvider = proxy(GroupProvider.class, (p, m, a) -> switch (m.getName()) {
                case "searchGroupsByAttributes" -> {
                    @SuppressWarnings("unchecked")
                    Map<String, String> wanted = (Map<String, String>) a[1];
                    yield groups.stream().filter(g -> wanted.entrySet().stream()
                            .allMatch(e -> e.getValue().equals(first(g.attributes, e.getKey())))).map(g -> g.model);
                }
                default -> throw unsupported(m);
            });
            UserSessionProvider sessions = proxy(UserSessionProvider.class, (p, m, a) -> switch (m.getName()) {
                case "removeUserSessions" -> {
                    sessionsRemovedFor.add(((UserModel) a[1]).getId());
                    yield null;
                }
                default -> throw unsupported(m);
            });
            session = proxy(KeycloakSession.class, (p, m, a) -> switch (m.getName()) {
                case "users" -> userProvider;
                case "groups" -> groupProvider;
                case "sessions" -> sessions;
                case "loginFailures" -> null;
                default -> throw unsupported(m);
            });
        }

        private Stream<UserModel> searchPage(Object[] a) {
            Integer first = (Integer) a[2];
            Integer max = (Integer) a[3];
            Stream<FakeUser> stream = users.stream().sorted((x, y) -> x.username.compareTo(y.username));
            if (first != null) {
                stream = stream.skip(first);
            }
            if (max != null) {
                stream = stream.limit(max);
            }
            return stream.map(u -> u.model);
        }

        private UserModel find(java.util.function.Predicate<FakeUser> predicate) {
            return users.stream().filter(predicate).map(u -> u.model).findFirst().orElse(null);
        }

        FakeUser user(String username) {
            FakeUser user = new FakeUser(username);
            users.add(user);
            return user;
        }

        FakeGroup group(String name, FakeGroup parent, String code) {
            FakeGroup group = new FakeGroup(name, parent, code);
            groups.add(group);
            return group;
        }

        FakeUser byUsername(String username) {
            return users.stream().filter(u -> u.username.equals(username)).findFirst().orElseThrow();
        }

        /** A user creator that stores the attributes as the user profile would. */
        LifecycleService.UserCreator creator() {
            return (session, realm, username, attributes) -> {
                FakeUser user = user(username);
                attributes.forEach((name, values) -> {
                    switch (name) {
                        case UserModel.EMAIL -> user.email = values.get(0);
                        case UserModel.FIRST_NAME -> user.firstName = values.get(0);
                        case UserModel.LAST_NAME -> user.lastName = values.get(0);
                        default -> user.attributes.put(name, values);
                    }
                });
                return user.model;
            };
        }
    }

    static String first(Map<String, List<String>> attributes, String name) {
        List<String> values = attributes.get(name);
        return values == null || values.isEmpty() ? null : values.get(0);
    }
}
