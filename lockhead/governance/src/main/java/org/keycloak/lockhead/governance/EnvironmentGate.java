package org.keycloak.lockhead.governance;

import java.util.Map;
import java.util.Set;

import org.keycloak.models.ClientModel;
import org.keycloak.models.RealmModel;

/**
 * Determines whether a realm, client, or proposed change is gated by two-person approval (FR-SSO-08.05, 10.05, 02.10).
 * <p>
 * A realm is marked production when attribute {@code lockhead.environment} (or {@code environment}) is
 * {@code production}. A client is marked production when its {@code environment} (or {@code lockhead.environment})
 * attribute is {@code production}, or when it belongs to a production realm and is not explicitly marked as a
 * non-production environment ({@code development}, {@code uat}).
 */
public final class EnvironmentGate {

    public static final String REALM_ENVIRONMENT_ATTRIBUTE = "lockhead.environment";
    public static final String ENVIRONMENT_ATTRIBUTE = "environment";
    public static final String PRODUCTION = "production";

    private static final Set<String> SYSTEM_CLIENTS = Set.of(
            "account",
            "account-console",
            "admin-cli",
            "broker",
            "realm-management",
            "security-admin-console");

    private EnvironmentGate() {
    }

    public static boolean isProductionValue(String value) {
        return value != null && PRODUCTION.equalsIgnoreCase(value.strip());
    }

    public static boolean isRealmProduction(RealmModel realm) {
        if (realm == null) {
            return false;
        }
        return isProductionValue(realm.getAttribute(REALM_ENVIRONMENT_ATTRIBUTE))
                || isProductionValue(realm.getAttribute(ENVIRONMENT_ATTRIBUTE));
    }

    public static boolean isSystemClient(ClientModel client) {
        return client != null && client.getClientId() != null && SYSTEM_CLIENTS.contains(client.getClientId());
    }

    public static boolean isClientProduction(ClientModel client) {
        if (client == null || isSystemClient(client)) {
            return false;
        }
        return isProductionValue(client.getAttribute(ENVIRONMENT_ATTRIBUTE))
                || isProductionValue(client.getAttribute(REALM_ENVIRONMENT_ATTRIBUTE));
    }

    /**
     * Whether direct modifications to {@code client} are gated by two-person approval.
     */
    public static boolean isClientGated(RealmModel realm, ClientModel client) {
        if (client == null || isSystemClient(client)) {
            return false;
        }
        if (isClientProduction(client)) {
            return true;
        }
        String clientEnv = firstNonBlank(
                client.getAttribute(ENVIRONMENT_ATTRIBUTE),
                client.getAttribute(REALM_ENVIRONMENT_ATTRIBUTE));
        if (clientEnv != null) {
            return isProductionValue(clientEnv);
        }
        return isRealmProduction(realm);
    }

    /**
     * Whether a change of the given {@code kind} and {@code diff} requires two-person approval in {@code realm}.
     */
    public static boolean requiresApproval(RealmModel realm, String kind, String target, Map<String, Object> diff) {
        String normalizedKind = ApprovalKind.normalize(kind);
        return switch (normalizedKind) {
            case ApprovalKind.MFA_RESET_PRIVILEGED -> true;
            case ApprovalKind.CLIENT_CREATE -> isDiffProduction(diff)
                    || (extractDiffEnvironment(diff) == null && isRealmProduction(realm));
            case ApprovalKind.CLIENT_UPDATE -> {
                ClientModel client = findClient(realm, target);
                yield isClientGated(realm, client)
                        || isDiffProduction(diff)
                        || (client == null && isRealmProduction(realm));
            }
            case ApprovalKind.POLICY_CHANGE, ApprovalKind.IDP_CREATE -> isRealmProduction(realm);
            default -> isRealmProduction(realm);
        };
    }

    public static ClientModel findClient(RealmModel realm, String target) {
        if (realm == null || target == null || target.isBlank()) {
            return null;
        }
        try {
            ClientModel byId = realm.getClientById(target);
            if (byId != null) {
                return byId;
            }
        } catch (UnsupportedOperationException ignored) {
            // Fall through to getClientByClientId if a test stub only implements one lookup.
        }
        try {
            return realm.getClientByClientId(target);
        } catch (UnsupportedOperationException ignored) {
            return null;
        }
    }

    @SuppressWarnings("unchecked")
    public static String extractDiffEnvironment(Map<String, Object> diff) {
        if (diff == null) {
            return null;
        }
        Object top = diff.get(ENVIRONMENT_ATTRIBUTE);
        if (top instanceof String s && !s.isBlank()) {
            return s.strip();
        }
        Object altTop = diff.get(REALM_ENVIRONMENT_ATTRIBUTE);
        if (altTop instanceof String s && !s.isBlank()) {
            return s.strip();
        }
        Object attrs = diff.get("attributes");
        if (attrs instanceof Map<?, ?> attrMap) {
            Object env = ((Map<String, Object>) attrMap).get(ENVIRONMENT_ATTRIBUTE);
            if (env instanceof String s && !s.isBlank()) {
                return s.strip();
            }
            Object altEnv = ((Map<String, Object>) attrMap).get(REALM_ENVIRONMENT_ATTRIBUTE);
            if (altEnv instanceof String s && !s.isBlank()) {
                return s.strip();
            }
        }
        return null;
    }

    public static boolean isDiffProduction(Map<String, Object> diff) {
        return isProductionValue(extractDiffEnvironment(diff));
    }

    private static String firstNonBlank(String a, String b) {
        if (a != null && !a.isBlank()) {
            return a.strip();
        }
        if (b != null && !b.isBlank()) {
            return b.strip();
        }
        return null;
    }
}
