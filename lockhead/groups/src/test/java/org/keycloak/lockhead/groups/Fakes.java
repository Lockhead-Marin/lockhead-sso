package org.keycloak.lockhead.groups;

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
import java.util.Set;
import java.util.UUID;
import java.util.stream.Stream;

import org.keycloak.credential.CredentialModel;
import org.keycloak.models.ClientModel;
import org.keycloak.models.GroupModel;
import org.keycloak.models.GroupProvider;
import org.keycloak.models.KeycloakSession;
import org.keycloak.models.RealmModel;
import org.keycloak.models.SubjectCredentialManager;
import org.keycloak.models.UserModel;
import org.keycloak.models.UserProvider;

/**
 * Minimal in-memory Keycloak model for unit tests, built with {@link Proxy} (the project accepts no mocking
 * framework). Only the methods the groups module calls are implemented; any other call fails the test.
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

    /** A hook that records every event for assertions. */
    static final class RecordingHook implements GroupLifecycleHook {
        final List<GroupChangedEvent> groupChanged = new ArrayList<>();
        final List<UserUpdatedEvent> userUpdated = new ArrayList<>();

        @Override
        public void onGroupChanged(KeycloakSession session, RealmModel realm, GroupChangedEvent event) {
            groupChanged.add(event);
        }

        @Override
        public void onUserUpdated(KeycloakSession session, RealmModel realm, UserUpdatedEvent event) {
            userUpdated.add(event);
        }
    }

    static final class FakeGroup {
        final String id = UUID.randomUUID().toString();
        String name;
        FakeGroup parent;
        String description;
        final Map<String, List<String>> attributes = new HashMap<>();
        final List<FakeGroup> children = new ArrayList<>();
        final GroupModel model;

        FakeGroup(String name, FakeGroup parent) {
            this.name = name;
            this.parent = parent;
            if (parent != null) {
                parent.children.add(this);
            }
            model = proxy(GroupModel.class, (p, m, a) -> switch (m.getName()) {
                case "getId" -> id;
                case "getName" -> this.name;
                case "setName" -> {
                    this.name = (String) a[0];
                    yield null;
                }
                case "getParent" -> this.parent == null ? null : this.parent.model;
                case "getParentId" -> this.parent == null ? null : this.parent.id;
                case "getSubGroupsStream" -> children.stream().map(c -> c.model);
                case "getFirstAttribute" -> first(attributes, (String) a[0]);
                case "setSingleAttribute" -> {
                    attributes.put((String) a[0], List.of((String) a[1]));
                    yield null;
                }
                case "setAttribute" -> {
                    attributes.put((String) a[0], List.copyOf((List<String>) a[1]));
                    yield null;
                }
                case "getAttributeStream" -> attributes.getOrDefault((String) a[0], List.of()).stream();
                case "removeAttribute" -> {
                    attributes.remove((String) a[0]);
                    yield null;
                }
                case "getDescription" -> description;
                case "setDescription" -> {
                    description = (String) a[0];
                    yield null;
                }
                default -> throw unsupported(m);
            });
        }

        void setSingleAttribute(String key, String value) {
            attributes.put(key, List.of(value));
        }
    }

    static final class FakeUser {
        final String id = UUID.randomUUID().toString();
        String username;
        String email;
        String firstName;
        String lastName;
        boolean enabled = true;
        final Map<String, List<String>> attributes = new LinkedHashMap<>();
        final Set<GroupModel> groups = new LinkedHashSet<>();
        final List<CredentialModel> credentials = new ArrayList<>();
        final UserModel model;

        FakeUser(String username) {
            this.username = username;
            SubjectCredentialManager credentialManager = proxy(SubjectCredentialManager.class,
                    (p, m, a) -> switch (m.getName()) {
                        case "getStoredCredentialsStream" -> new ArrayList<>(credentials).stream();
                        default -> throw unsupported(m);
                    });
            model = proxy(UserModel.class, (p, m, a) -> switch (m.getName()) {
                case "getId" -> id;
                case "getUsername" -> username;
                case "getEmail" -> email;
                case "getFirstName" -> firstName;
                case "getLastName" -> lastName;
                case "isEnabled" -> enabled;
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
                case "getGroupsStream" -> new ArrayList<>(groups).stream();
                case "joinGroup" -> {
                    groups.add((GroupModel) a[0]);
                    yield null;
                }
                case "leaveGroup" -> {
                    groups.remove((GroupModel) a[0]);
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
    }

    static final class FakeClient {
        final String clientId;
        final Map<String, String> attributes = new HashMap<>();
        final ClientModel model;

        FakeClient(String clientId) {
            this.clientId = clientId;
            model = proxy(ClientModel.class, (p, m, a) -> switch (m.getName()) {
                case "getClientId" -> clientId;
                case "getAttribute" -> attributes.get((String) a[0]);
                default -> throw unsupported(m);
            });
        }

        FakeClient attribute(String name, String value) {
            attributes.put(name, value);
            return this;
        }
    }

    /** One realm with users, groups and clients, and the session that reaches them. */
    static final class World {
        final Map<String, String> realmAttributes = new HashMap<>();
        final List<FakeUser> users = new ArrayList<>();
        final List<FakeGroup> groups = new ArrayList<>();
        final List<FakeClient> clients = new ArrayList<>();
        final RealmModel realm = proxy(RealmModel.class, (p, m, a) -> switch (m.getName()) {
            case "getId", "getName" -> "lockhead";
            case "getAttribute" -> realmAttributes.get((String) a[0]);
            case "getClientsStream" -> clients.stream().map(c -> c.model);
            default -> throw unsupported(m);
        });
        final KeycloakSession session;

        World() {
            UserProvider userProvider = proxy(UserProvider.class, (p, m, a) -> switch (m.getName()) {
                case "getUserById" -> findUser(u -> u.id.equals(a[1]));
                case "searchForUserStream" -> searchPage((Integer) a[2], (Integer) a[3]);
                case "getGroupMembersStream" -> users.stream()
                        .filter(u -> u.groups.stream().anyMatch(g -> g.getId().equals(((GroupModel) a[1]).getId())))
                        .map(u -> u.model);
                default -> throw unsupported(m);
            });
            GroupProvider groupProvider = proxy(GroupProvider.class, (p, m, a) -> switch (m.getName()) {
                case "getTopLevelGroupsStream" -> groups.stream().filter(g -> g.parent == null).map(g -> g.model);
                case "getGroupById" -> findGroup(g -> g.id.equals(a[1]));
                case "createGroup" -> createGroup(a);
                case "moveGroup" -> {
                    move((GroupModel) a[1], (GroupModel) a[2]);
                    yield null;
                }
                case "removeGroup" -> {
                    remove((GroupModel) a[1]);
                    yield false;
                }
                default -> throw unsupported(m);
            });
            session = proxy(KeycloakSession.class, (p, m, a) -> switch (m.getName()) {
                case "users" -> userProvider;
                case "groups" -> groupProvider;
                default -> throw unsupported(m);
            });
        }

        private GroupModel createGroup(Object[] a) {
            String name;
            GroupModel parentModel;
            if (a.length == 3) {
                name = (String) a[1];
                parentModel = (GroupModel) a[2];
            } else if (a.length == 4) {
                name = (String) a[2];
                parentModel = (GroupModel) a[3];
            } else {
                throw new UnsupportedOperationException("Unexpected createGroup arity " + a.length);
            }
            FakeGroup parent = parentModel == null ? null : fake(parentModel);
            return group(name, parent).model;
        }

        private Stream<UserModel> searchPage(Integer first, Integer max) {
            Stream<FakeUser> stream = users.stream().sorted((x, y) -> x.username.compareTo(y.username));
            if (first != null) {
                stream = stream.skip(first);
            }
            if (max != null) {
                stream = stream.limit(max);
            }
            return stream.map(u -> u.model);
        }

        private UserModel findUser(java.util.function.Predicate<FakeUser> predicate) {
            return users.stream().filter(predicate).map(u -> u.model).findFirst().orElse(null);
        }

        private GroupModel findGroup(java.util.function.Predicate<FakeGroup> predicate) {
            return groups.stream().filter(predicate).map(g -> g.model).findFirst().orElse(null);
        }

        private void move(GroupModel groupModel, GroupModel newParentModel) {
            FakeGroup group = fake(groupModel);
            FakeGroup newParent = newParentModel == null ? null : fake(newParentModel);
            if (group.parent != null) {
                group.parent.children.remove(group);
            }
            group.parent = newParent;
            if (newParent != null) {
                newParent.children.add(group);
            }
        }

        private void remove(GroupModel groupModel) {
            FakeGroup group = fake(groupModel);
            if (group.parent != null) {
                group.parent.children.remove(group);
            }
            groups.remove(group);
            users.forEach(u -> u.groups.removeIf(g -> g.getId().equals(group.id)));
        }

        FakeGroup fake(GroupModel model) {
            return groups.stream().filter(g -> g.model == model).findFirst()
                    .orElseThrow(() -> new IllegalArgumentException("Unknown group model"));
        }

        FakeUser user(String username) {
            FakeUser user = new FakeUser(username);
            users.add(user);
            return user;
        }

        FakeGroup group(String name, FakeGroup parent, String orgUnitCode) {
            FakeGroup group = new FakeGroup(name, parent);
            if (orgUnitCode != null) {
                group.setSingleAttribute(GroupAttributes.ORG_UNIT_CODE, orgUnitCode);
            }
            groups.add(group);
            return group;
        }

        FakeGroup group(String name, FakeGroup parent) {
            FakeGroup group = new FakeGroup(name, parent);
            groups.add(group);
            return group;
        }

        FakeUser byUsername(String username) {
            return users.stream().filter(u -> u.username.equals(username)).findFirst().orElseThrow();
        }

        FakeGroup byName(String name) {
            return groups.stream().filter(g -> g.name.equals(name)).findFirst().orElseThrow();
        }

        boolean isMember(FakeUser user, FakeGroup group) {
            return user.groups.stream().anyMatch(g -> g.getId().equals(group.id));
        }
    }

    static String first(Map<String, List<String>> attributes, String name) {
        List<String> values = attributes.get(name);
        return values == null || values.isEmpty() ? null : values.get(0);
    }
}
