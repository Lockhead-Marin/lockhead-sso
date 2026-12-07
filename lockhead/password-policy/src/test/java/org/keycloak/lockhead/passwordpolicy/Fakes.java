package org.keycloak.lockhead.passwordpolicy;

import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.keycloak.common.ClientConnection;
import org.keycloak.models.KeycloakContext;
import org.keycloak.models.KeycloakSession;
import org.keycloak.models.RealmModel;
import org.keycloak.models.UserModel;
import org.keycloak.models.UserProvider;
import org.keycloak.models.UserSessionModel;
import org.keycloak.sessions.AuthenticationSessionModel;
import org.keycloak.sessions.RootAuthenticationSessionModel;

/**
 * Minimal in-memory Keycloak model for unit tests, built with {@link Proxy} (the project accepts no mocking
 * framework). Only the methods the module calls are implemented; any other call fails the test.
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

    static final class FakeUser {
        final String id = UUID.randomUUID().toString();
        final String username;
        String email;
        String firstName;
        String lastName;
        final Map<String, List<String>> attributes = new LinkedHashMap<>();
        final UserModel model;

        FakeUser(String username, String firstName, String lastName) {
            this.username = username;
            this.firstName = firstName;
            this.lastName = lastName;
            model = proxy(UserModel.class, (p, m, a) -> switch (m.getName()) {
                case "getId" -> id;
                case "getUsername" -> username;
                case "getEmail" -> email;
                case "getFirstName" -> firstName;
                case "getLastName" -> lastName;
                case "getFirstAttribute" -> first(attributes, (String) a[0]);
                default -> throw unsupported(m);
            });
        }

        FakeUser attribute(String name, String value) {
            attributes.put(name, List.of(value));
            return this;
        }
    }

    /** One realm with users, an optional authentication or user session, and the session that reaches them. */
    static final class FakeEnv {
        final RealmModel realm = proxy(RealmModel.class, (p, m, a) -> switch (m.getName()) {
            case "getId", "getName" -> "lockhead";
            case "getPasswordPolicy" -> null;
            default -> throw unsupported(m);
        });
        final List<FakeUser> users = new ArrayList<>();
        AuthenticationSessionModel authSession;
        UserSessionModel userSession;
        String remoteAddr = "203.0.113.7";

        final ClientConnection connection = proxy(ClientConnection.class, (p, m, a) -> switch (m.getName()) {
            case "getRemoteAddr" -> remoteAddr;
            default -> throw unsupported(m);
        });

        final RootAuthenticationSessionModel rootAuthSession = proxy(RootAuthenticationSessionModel.class,
                (p, m, a) -> switch (m.getName()) {
                    case "getId" -> "root-auth-session";
                    default -> throw unsupported(m);
                });

        final UserProvider userProvider = proxy(UserProvider.class, (p, m, a) -> switch (m.getName()) {
            case "getUserByUsername" -> users.stream()
                    .filter(u -> u.username.equalsIgnoreCase((String) a[1]))
                    .map(u -> u.model)
                    .findFirst()
                    .orElse(null);
            default -> throw unsupported(m);
        });

        final KeycloakContext context = proxy(KeycloakContext.class, (p, m, a) -> switch (m.getName()) {
            case "getRealm" -> realm;
            case "getAuthenticationSession" -> authSession;
            case "getUserSession" -> userSession;
            case "getConnection" -> connection;
            default -> throw unsupported(m);
        });

        final KeycloakSession session = proxy(KeycloakSession.class, (p, m, a) -> switch (m.getName()) {
            case "getContext" -> context;
            case "users" -> userProvider;
            default -> throw unsupported(m);
        });

        FakeUser user(String username, String firstName, String lastName) {
            FakeUser user = new FakeUser(username, firstName, lastName);
            users.add(user);
            return user;
        }

        /** Marks the caller as logged in through an authentication session bound to {@code user}. */
        FakeEnv loginAs(FakeUser user) {
            authSession = proxy(AuthenticationSessionModel.class, (p, m, a) -> switch (m.getName()) {
                case "getId" -> "auth-session";
                case "getRealm" -> realm;
                case "getParentSession" -> rootAuthSession;
                case "getAuthenticatedUser" -> user.model;
                default -> throw unsupported(m);
            });
            return this;
        }

        /** Marks the caller as logged in through a user session bound to {@code user}. */
        FakeEnv userSessionAs(FakeUser user) {
            userSession = proxy(UserSessionModel.class, (p, m, a) -> switch (m.getName()) {
                case "getId" -> "user-session";
                case "getRealm" -> realm;
                case "getUser" -> user.model;
                default -> throw unsupported(m);
            });
            return this;
        }
    }

    static String first(Map<String, List<String>> attributes, String name) {
        List<String> values = attributes.get(name);
        return values == null || values.isEmpty() ? null : values.get(0);
    }
}
