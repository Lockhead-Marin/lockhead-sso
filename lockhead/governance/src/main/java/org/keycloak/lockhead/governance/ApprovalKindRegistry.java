package org.keycloak.lockhead.governance;

import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.ServiceLoader;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

import org.keycloak.credential.CredentialModel;
import org.keycloak.lockhead.governance.jpa.ApprovalRequestEntity;
import org.keycloak.models.ClientModel;
import org.keycloak.models.IdentityProviderModel;
import org.keycloak.models.KeycloakSession;
import org.keycloak.models.RealmModel;
import org.keycloak.models.UserModel;

/**
 * Registry of {@link ApprovalKindHandler} implementations keyed by {@link ApprovalKind}.
 * <p>
 * Ships default handlers for the five standard kinds ({@code client_create}, {@code client_update},
 * {@code policy_change}, {@code mfa_reset_privileged}, {@code idp_create}) and lets feature modules
 * (LH-010, LH-018, LH-020, LH-036) register or override handlers via {@link #register(ApprovalKindHandler)}
 * or {@link ServiceLoader}.
 */
public final class ApprovalKindRegistry {

    private static final ApprovalKindRegistry SHARED = createDefault();

    private final Map<String, ApprovalKindHandler> handlers = new ConcurrentHashMap<>();

    public ApprovalKindRegistry() {
    }

    public static ApprovalKindRegistry shared() {
        return SHARED;
    }

    public static ApprovalKindRegistry createDefault() {
        ApprovalKindRegistry registry = new ApprovalKindRegistry();
        registry.register(new ClientCreateHandler());
        registry.register(new ClientUpdateHandler());
        registry.register(new PolicyChangeHandler());
        registry.register(new MfaResetPrivilegedHandler());
        registry.register(new IdpCreateHandler());
        for (ApprovalKindHandler loaded : ServiceLoader.load(ApprovalKindHandler.class,
                ApprovalKindRegistry.class.getClassLoader())) {
            registry.register(loaded);
        }
        return registry;
    }

    public ApprovalKindRegistry register(ApprovalKindHandler handler) {
        Objects.requireNonNull(handler, "handler");
        String kind = ApprovalKind.normalize(handler.kind());
        handlers.put(kind, handler);
        return this;
    }

    public ApprovalKindHandler require(String kind) {
        String normalized = ApprovalKind.normalize(kind);
        ApprovalKindHandler handler = handlers.get(normalized);
        if (handler == null) {
            throw GovernanceProblem.invalid("kind",
                    "kind must be one of " + String.join(", ", ApprovalKind.ALL));
        }
        return handler;
    }

    public Set<String> kinds() {
        return Set.copyOf(handlers.keySet());
    }

    static final class ClientCreateHandler implements ApprovalKindHandler {

        @Override
        public String kind() {
            return ApprovalKind.CLIENT_CREATE;
        }

        @Override
        public void validate(KeycloakSession session, RealmModel realm, String target, Map<String, Object> diff) {
            requireTargetAndDiff(target, diff);
            String clientId = stringOrDefault(diff.get("clientId"), target);
            if (EnvironmentGate.findClient(realm, clientId) != null) {
                throw GovernanceProblem.revalidationFailed("clientId",
                        "Client " + clientId + " already exists");
            }
            if (EnvironmentGate.requiresApproval(realm, ApprovalKind.CLIENT_CREATE, clientId, diff)) {
                validateProductionRedirectUris(diff.get("redirectUris"));
            }
        }

        @Override
        public Object apply(KeycloakSession session, RealmModel realm, ApprovalRequestEntity request,
                Map<String, Object> diff) {
            String clientId = stringOrDefault(diff.get("clientId"), request.getTarget());
            ClientModel client = realm.addClient(clientId);
            applyClientFields(client, diff);
            return Map.of("clientId", clientId, "id", client.getId());
        }
    }

    static final class ClientUpdateHandler implements ApprovalKindHandler {

        @Override
        public String kind() {
            return ApprovalKind.CLIENT_UPDATE;
        }

        @Override
        public void validate(KeycloakSession session, RealmModel realm, String target, Map<String, Object> diff) {
            requireTargetAndDiff(target, diff);
            ClientModel client = EnvironmentGate.findClient(realm, target);
            if (client == null) {
                throw GovernanceProblem.revalidationFailed("target",
                        "Client " + target + " does not exist");
            }
            Object expectedName = diff.get("expectedName");
            if (expectedName instanceof String expected && !Objects.equals(expected, client.getName())) {
                throw GovernanceProblem.revalidationFailed("name",
                        "Client name changed since the approval request was created");
            }
            if (EnvironmentGate.isClientGated(realm, client) || EnvironmentGate.isDiffProduction(diff)) {
                validateProductionRedirectUris(diff.get("redirectUris"));
            }
        }

        @Override
        public Object apply(KeycloakSession session, RealmModel realm, ApprovalRequestEntity request,
                Map<String, Object> diff) {
            ClientModel client = EnvironmentGate.findClient(realm, request.getTarget());
            if (client == null) {
                throw GovernanceProblem.revalidationFailed("target",
                        "Client " + request.getTarget() + " does not exist");
            }
            applyClientFields(client, diff);
            return Map.of("clientId", client.getClientId(), "id", client.getId());
        }
    }

    static final class PolicyChangeHandler implements ApprovalKindHandler {

        @Override
        public String kind() {
            return ApprovalKind.POLICY_CHANGE;
        }

        @Override
        public void validate(KeycloakSession session, RealmModel realm, String target, Map<String, Object> diff) {
            requireTargetAndDiff(target, diff);
            if (Boolean.TRUE.equals(diff.get("disableMfa")) || "none".equalsIgnoreCase(asString(diff.get("mfa")))) {
                throw GovernanceProblem.invalid("mfa", "MFA cannot be disabled for any group");
            }
            Object minLength = diff.get("passwordMinLength");
            if (minLength instanceof Number n && n.intValue() < 12) {
                throw GovernanceProblem.invalid("passwordMinLength", "passwordMinLength must be at least 12");
            }
            Object expectedVersion = diff.get("expectedVersion");
            if (expectedVersion != null && realm != null) {
                String currentVersion = realm.getAttribute("lockhead.policy.version");
                if (!Objects.equals(String.valueOf(expectedVersion), currentVersion)) {
                    throw GovernanceProblem.revalidationFailed("expectedVersion",
                            "Active policy version changed since the approval request was created");
                }
            }
        }

        @Override
        public Object apply(KeycloakSession session, RealmModel realm, ApprovalRequestEntity request,
                Map<String, Object> diff) {
            if (realm != null) {
                for (Map.Entry<String, Object> entry : diff.entrySet()) {
                    if ("expectedVersion".equals(entry.getKey()) || entry.getValue() == null) {
                        continue;
                    }
                    try {
                        realm.setAttribute("lockhead.policy." + entry.getKey(), String.valueOf(entry.getValue()));
                    } catch (UnsupportedOperationException ignored) {
                    }
                }
            }
            return Map.of("target", request.getTarget());
        }
    }

    static final class MfaResetPrivilegedHandler implements ApprovalKindHandler {

        private static final Set<String> MFA_TYPES = Set.of(
                "otp",
                "webauthn",
                "webauthn-passwordless",
                "recovery-codes");

        @Override
        public String kind() {
            return ApprovalKind.MFA_RESET_PRIVILEGED;
        }

        @Override
        public void validate(KeycloakSession session, RealmModel realm, String target, Map<String, Object> diff) {
            requireTargetAndDiff(target, diff);
            if (session != null && realm != null) {
                UserModel user = findUser(session, realm, target);
                if (user == null || !user.isEnabled()) {
                    throw GovernanceProblem.revalidationFailed("target",
                            "Privileged user " + target + " does not exist or is disabled");
                }
            }
        }

        @Override
        public Object apply(KeycloakSession session, RealmModel realm, ApprovalRequestEntity request,
                Map<String, Object> diff) {
            UserModel user = findUser(session, realm, request.getTarget());
            if (user == null || !user.isEnabled()) {
                throw GovernanceProblem.revalidationFailed("target",
                        "Privileged user " + request.getTarget() + " does not exist or is disabled");
            }
            int removed = 0;
            try {
                List<CredentialModel> creds = user.credentialManager().getStoredCredentialsStream()
                        .filter(c -> MFA_TYPES.contains(c.getType()))
                        .toList();
                for (CredentialModel cred : creds) {
                    user.credentialManager().removeStoredCredentialById(cred.getId());
                    removed++;
                }
            } catch (UnsupportedOperationException ignored) {
            }
            try {
                user.addRequiredAction(UserModel.RequiredAction.CONFIGURE_TOTP.name());
            } catch (UnsupportedOperationException ignored) {
            }
            return Map.of("userId", user.getId(), "credentialsRemoved", removed);
        }

        private static UserModel findUser(KeycloakSession session, RealmModel realm, String target) {
            try {
                UserModel byId = session.users().getUserById(realm, target);
                if (byId != null) {
                    return byId;
                }
            } catch (UnsupportedOperationException ignored) {
            }
            try {
                return session.users().getUserByUsername(realm, target);
            } catch (UnsupportedOperationException ignored) {
                return null;
            }
        }
    }

    static final class IdpCreateHandler implements ApprovalKindHandler {

        @Override
        public String kind() {
            return ApprovalKind.IDP_CREATE;
        }

        @Override
        public void validate(KeycloakSession session, RealmModel realm, String target, Map<String, Object> diff) {
            requireTargetAndDiff(target, diff);
            String alias = stringOrDefault(diff.get("alias"), target);
            if (realm != null) {
                try {
                    if (realm.getIdentityProviderByAlias(alias) != null) {
                        throw GovernanceProblem.revalidationFailed("alias",
                                "Identity provider " + alias + " already exists");
                    }
                } catch (UnsupportedOperationException ignored) {
                }
            }
        }

        @Override
        @SuppressWarnings("unchecked")
        public Object apply(KeycloakSession session, RealmModel realm, ApprovalRequestEntity request,
                Map<String, Object> diff) {
            String alias = stringOrDefault(diff.get("alias"), request.getTarget());
            String providerId = stringOrDefault(diff.get("providerId"), "oidc");
            IdentityProviderModel model = new IdentityProviderModel();
            model.setAlias(alias);
            model.setProviderId(providerId);
            model.setEnabled(diff.get("enabled") instanceof Boolean b ? b : false);
            if (diff.get("config") instanceof Map<?, ?> cfg) {
                Map<String, String> configMap = new LinkedHashMap<>();
                ((Map<String, Object>) cfg).forEach((k, v) -> {
                    if (v != null) {
                        configMap.put(k, String.valueOf(v));
                    }
                });
                model.setConfig(configMap);
            }
            if (realm != null) {
                try {
                    realm.addIdentityProvider(model);
                } catch (UnsupportedOperationException ignored) {
                }
            }
            return Map.of("alias", alias, "providerId", providerId);
        }
    }

    private static void requireTargetAndDiff(String target, Map<String, Object> diff) {
        if (target == null || target.isBlank()) {
            throw GovernanceProblem.invalid("target", "target is required");
        }
        if (diff == null || diff.isEmpty()) {
            throw GovernanceProblem.invalid("diff", "diff must not be empty");
        }
    }

    private static void validateProductionRedirectUris(Object rawUris) {
        if (!(rawUris instanceof Collection<?> uris)) {
            return;
        }
        for (Object item : uris) {
            if (!(item instanceof String uri) || uri.isBlank()) {
                throw GovernanceProblem.invalid("redirectUris", "Redirect URI must not be blank");
            }
            String trimmed = uri.strip();
            if (trimmed.contains("*")) {
                throw GovernanceProblem.invalid("redirectUris",
                        "Wildcard redirect URIs are forbidden in production: " + trimmed);
            }
            if (!trimmed.startsWith("https://")) {
                throw GovernanceProblem.invalid("redirectUris",
                        "Production redirect URIs must use https://: " + trimmed);
            }
        }
    }

    @SuppressWarnings("unchecked")
    private static void applyClientFields(ClientModel client, Map<String, Object> diff) {
        if (diff.get("name") instanceof String name) {
            setSafely(() -> client.setName(name));
        }
        if (diff.get("description") instanceof String description) {
            setSafely(() -> client.setDescription(description));
        }
        if (diff.get("enabled") instanceof Boolean enabled) {
            setSafely(() -> client.setEnabled(enabled));
        }
        if (diff.get("rootUrl") instanceof String rootUrl) {
            setSafely(() -> client.setRootUrl(rootUrl));
        }
        if (diff.get("baseUrl") instanceof String baseUrl) {
            setSafely(() -> client.setBaseUrl(baseUrl));
        }
        if (diff.get("redirectUris") instanceof Collection<?> uris) {
            Set<String> set = new LinkedHashSet<>();
            for (Object u : uris) {
                if (u != null) {
                    set.add(String.valueOf(u));
                }
            }
            setSafely(() -> client.setRedirectUris(set));
        }
        if (diff.get("webOrigins") instanceof Collection<?> origins) {
            Set<String> set = new LinkedHashSet<>();
            for (Object o : origins) {
                if (o != null) {
                    set.add(String.valueOf(o));
                }
            }
            setSafely(() -> client.setWebOrigins(set));
        }
        if (diff.get(EnvironmentGate.ENVIRONMENT_ATTRIBUTE) instanceof String env) {
            setSafely(() -> client.setAttribute(EnvironmentGate.ENVIRONMENT_ATTRIBUTE, env));
        }
        if (diff.get("min_acr") instanceof String minAcr) {
            setSafely(() -> client.setAttribute("min_acr", minAcr));
        }
        if (diff.get("owner_business") instanceof String ownerBusiness) {
            setSafely(() -> client.setAttribute("owner_business", ownerBusiness));
        }
        if (diff.get("owner_tech") instanceof String ownerTech) {
            setSafely(() -> client.setAttribute("owner_tech", ownerTech));
        }
        if (diff.get("attributes") instanceof Map<?, ?> attrs) {
            ((Map<String, Object>) attrs).forEach((k, v) -> {
                if (v != null) {
                    setSafely(() -> client.setAttribute(k, String.valueOf(v)));
                }
            });
        }
        setSafely(client::updateClient);
    }

    private static void setSafely(Runnable action) {
        try {
            action.run();
        } catch (UnsupportedOperationException ignored) {
        }
    }

    private static String asString(Object value) {
        return value instanceof String s ? s : null;
    }

    private static String stringOrDefault(Object value, String fallback) {
        return value instanceof String s && !s.isBlank() ? s.strip() : fallback;
    }
}
