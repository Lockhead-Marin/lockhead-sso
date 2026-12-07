package org.keycloak.lockhead.clients;

import java.net.URI;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Base64;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Stream;

import org.keycloak.models.ClientModel;
import org.keycloak.models.KeycloakSession;
import org.keycloak.models.ProtocolMapperModel;
import org.keycloak.models.RealmModel;
import org.keycloak.models.UserSessionModel;
import org.keycloak.models.UserSessionProvider;

/**
 * Core service for Lockhead connected application governance: validation, creation with secure defaults,
 * one-time secret generation (LH-D07), two-person production approval integration (LH-D06), and client
 * suspension/resumption with session revocation.
 */
public class ClientGovernanceService {

    public static final Duration SECRET_LIFETIME = Duration.ofDays(180);
    public static final int DEFAULT_ACCESS_TOKEN_LIFESPAN = 300;
    public static final String AUDIENCE_MAPPER_NAME = "lockhead-audience";
    public static final String AUDIENCE_MAPPER_PROVIDER = "oidc-audience-mapper";

    private static final SecureRandom RANDOM = new SecureRandom();

    public record CreatedClient(ClientModel client, String oneTimeSecret, Instant secretExpiresAt,
            ProductionApprovalHook.ApprovalTicket approvalTicket) {
    }

    public record UpdatedClient(ClientModel client, boolean pendingApproval,
            ProductionApprovalHook.ApprovalTicket approvalTicket) {
    }

    public record SuspendResult(ClientModel client, String state, boolean enabled, int revokedSessions) {
    }

    private final KeycloakSession session;
    private final RealmModel realm;
    private final Clock clock;
    private final ProductionApprovalHook approvalHook;

    public ClientGovernanceService(KeycloakSession session, RealmModel realm, Clock clock) {
        this(session, realm, clock, ProductionApprovalHook.DEFAULT);
    }

    public ClientGovernanceService(KeycloakSession session, RealmModel realm, Clock clock,
            ProductionApprovalHook approvalHook) {
        this.session = session;
        this.realm = realm;
        this.clock = clock;
        this.approvalHook = approvalHook == null ? ProductionApprovalHook.DEFAULT : approvalHook;
    }

    public ClientValidation.ValidationResult validate(ClientRegistrationRequest request) {
        return new ClientValidation(session, realm, clock).validateForCreate(request);
    }

    public CreatedClient create(ClientRegistrationRequest request, String callerId) {
        new ClientValidation(session, realm, clock).validateForCreate(request).throwIfInvalid();
        String clientId = request.clientId.strip();
        if (realm.getClientByClientId(clientId) != null) {
            throw ClientProblem.duplicate("clientId", "clientId " + clientId + " is already used");
        }

        ClientModel client = realm.addClient(clientId);
        Instant now = clock.instant();
        applyConfiguration(client, request, true);

        String oneTimeSecret = null;
        Instant secretExpiresAt = null;
        if (!client.isPublicClient() && !request.isSaml()) {
            String authType = normalizeAuthenticatorType(request.clientAuthenticatorType);
            client.setClientAuthenticatorType(authType);
            if (ClientAttributes.AUTH_CLIENT_SECRET.equals(authType)) {
                oneTimeSecret = generateSecret();
                secretExpiresAt = now.plus(SECRET_LIFETIME);
                client.setSecret(oneTimeSecret);
                client.setAttribute(ClientAttributes.SECRET_CREATION_TIME, String.valueOf(now.getEpochSecond()));
                client.setAttribute(ClientAttributes.SECRET_EXPIRES_AT, secretExpiresAt.toString());
                client.setAttribute(ClientAttributes.SECRET_HINT,
                        oneTimeSecret.substring(oneTimeSecret.length() - 4));
                client.setAttribute(ClientAttributes.SECRET_VERSION, "1");
            }
        }

        ClientEnvironment env = ClientEnvironment.parse(request.environment).orElse(ClientEnvironment.DEVELOPMENT);
        ProductionApprovalHook.ApprovalTicket ticket = null;
        if (env == ClientEnvironment.PRODUCTION && !isDistinctApprover(callerId, request.approvedBy)) {
            client.setEnabled(false);
            ticket = approvalHook.onProductionCreate(client, request, callerId, now);
        } else {
            client.setEnabled(true);
            client.setAttribute(ClientAttributes.STATE, ClientState.ACTIVE.value());
            if (env == ClientEnvironment.PRODUCTION) {
                client.setAttribute(ClientAttributes.APPROVAL_STATUS, "approved");
                client.setAttribute(ClientAttributes.APPROVAL_DECIDED_BY, request.approvedBy.strip());
                client.setAttribute(ClientAttributes.APPROVAL_DECIDED_AT, now.toString());
            }
        }

        return new CreatedClient(client, oneTimeSecret, secretExpiresAt, ticket);
    }

    public UpdatedClient update(ClientModel client, ClientRegistrationRequest request, String callerId) {
        ClientRegistrationRequest merged = mergeWithExisting(client, request);
        new ClientValidation(session, realm, clock).validateForUpdate(merged, client).throwIfInvalid();

        Instant now = clock.instant();
        ClientEnvironment currentEnv = ClientEnvironment
                .parse(client.getAttribute(ClientAttributes.ENVIRONMENT))
                .orElse(ClientEnvironment.DEVELOPMENT);
        ClientEnvironment targetEnv = ClientEnvironment
                .parse(merged.environment)
                .orElse(currentEnv);

        boolean requiresProductionApproval = (currentEnv == ClientEnvironment.PRODUCTION
                || targetEnv == ClientEnvironment.PRODUCTION)
                && !isDistinctApprover(callerId, request.approvedBy);

        if (requiresProductionApproval) {
            ProductionApprovalHook.ApprovalTicket ticket = approvalHook.onProductionUpdate(client, merged, callerId,
                    now);
            client.setAttribute(ClientAttributes.PENDING_UPDATE, summarizePendingUpdate(merged));
            return new UpdatedClient(client, true, ticket);
        }

        applyConfiguration(client, merged, false);
        client.removeAttribute(ClientAttributes.PENDING_UPDATE);
        if (!ClientState.SUSPENDED.value().equals(client.getAttribute(ClientAttributes.STATE))) {
            client.setEnabled(true);
            client.setAttribute(ClientAttributes.STATE, ClientState.ACTIVE.value());
        }
        if (targetEnv == ClientEnvironment.PRODUCTION && request.approvedBy != null) {
            client.setAttribute(ClientAttributes.APPROVAL_STATUS, "approved");
            client.setAttribute(ClientAttributes.APPROVAL_DECIDED_BY, request.approvedBy.strip());
            client.setAttribute(ClientAttributes.APPROVAL_DECIDED_AT, now.toString());
        }
        return new UpdatedClient(client, false, null);
    }

    /**
     * Approves a pending production client creation or update; the approver must be distinct from the requester (LH-D06).
     */
    public ClientModel approveProduction(ClientModel client, String approverId, String note) {
        if (approverId == null || approverId.isBlank()) {
            throw ClientProblem.invalid("approver", "Approver identity is required");
        }
        String state = client.getAttribute(ClientAttributes.STATE);
        if (!ClientState.PENDING_PRODUCTION.value().equals(state)) {
            throw ClientProblem.conflict("Client is not awaiting production approval");
        }
        String requestedBy = client.getAttribute(ClientAttributes.APPROVAL_REQUESTED_BY);
        if (requestedBy != null && requestedBy.equalsIgnoreCase(approverId.strip())) {
            throw ClientProblem.forbidden("The requester cannot approve their own production client change (LH-D06)");
        }
        Instant now = clock.instant();
        client.setEnabled(true);
        client.setAttribute(ClientAttributes.STATE, ClientState.ACTIVE.value());
        client.setAttribute(ClientAttributes.APPROVAL_STATUS, "approved");
        client.setAttribute(ClientAttributes.APPROVAL_DECIDED_BY, approverId.strip());
        client.setAttribute(ClientAttributes.APPROVAL_DECIDED_AT, now.toString());
        if (note != null && !note.isBlank()) {
            client.setAttribute(ClientAttributes.APPROVAL_NOTE, note.strip());
        }
        client.removeAttribute(ClientAttributes.PENDING_UPDATE);
        return client;
    }

    /**
     * Suspends a client: requires a non-blank reason, disables token issuance ({@code enabled=false},
     * {@code lockhead.state=suspended}), and revokes all active user sessions for the client.
     */
    public SuspendResult suspend(ClientModel client, String reason, String callerId) {
        if (reason == null || reason.isBlank()) {
            throw ClientProblem.invalid("reason", "A reason is required to suspend a client");
        }
        Instant now = clock.instant();
        String currentState = client.getAttribute(ClientAttributes.STATE);
        if (currentState != null && !ClientState.SUSPENDED.value().equals(currentState)) {
            client.setAttribute(ClientAttributes.PREVIOUS_STATE, currentState);
        }
        client.setEnabled(false);
        client.setAttribute(ClientAttributes.STATE, ClientState.SUSPENDED.value());
        client.setAttribute(ClientAttributes.SUSPENDED_AT, now.toString());
        client.setAttribute(ClientAttributes.SUSPENDED_REASON, reason.strip());
        if (callerId != null && !callerId.isBlank()) {
            client.setAttribute(ClientAttributes.SUSPENDED_BY, callerId.strip());
        }
        int revoked = revokeClientSessions(client);
        return new SuspendResult(client, ClientState.SUSPENDED.value(), false, revoked);
    }

    /**
     * Resumes a suspended client: requires a non-blank reason and restores the client's previous state.
     */
    public SuspendResult resume(ClientModel client, String reason, String callerId) {
        if (reason == null || reason.isBlank()) {
            throw ClientProblem.invalid("reason", "A reason is required to resume a client");
        }
        String currentState = client.getAttribute(ClientAttributes.STATE);
        if (!ClientState.SUSPENDED.value().equals(currentState) && client.isEnabled()) {
            throw ClientProblem.conflict("Client is not suspended");
        }
        Instant now = clock.instant();
        String previous = client.getAttribute(ClientAttributes.PREVIOUS_STATE);
        String restoredState = (previous == null || previous.isBlank()
                || ClientState.SUSPENDED.value().equals(previous))
                        ? ClientState.ACTIVE.value()
                        : previous;
        boolean enable = !ClientState.PENDING_PRODUCTION.value().equals(restoredState);
        client.setEnabled(enable);
        client.setAttribute(ClientAttributes.STATE, restoredState);
        client.removeAttribute(ClientAttributes.PREVIOUS_STATE);
        client.removeAttribute(ClientAttributes.SUSPENDED_AT);
        client.removeAttribute(ClientAttributes.SUSPENDED_BY);
        client.removeAttribute(ClientAttributes.SUSPENDED_REASON);
        client.setAttribute(ClientAttributes.RESUMED_AT, now.toString());
        client.setAttribute(ClientAttributes.RESUMED_REASON, reason.strip());
        if (callerId != null && !callerId.isBlank()) {
            client.setAttribute(ClientAttributes.RESUMED_BY, callerId.strip());
        }
        return new SuspendResult(client, restoredState, enable, 0);
    }

    private void applyConfiguration(ClientModel client, ClientRegistrationRequest request, boolean isCreate) {
        client.setName(request.name.strip());
        if (request.description != null) {
            client.setDescription(request.description.strip());
        }
        String homeUrl = request.effectiveHomeUrl();
        if (homeUrl != null) {
            client.setRootUrl(homeUrl);
            client.setBaseUrl(homeUrl);
        }

        ClientEnvironment env = ClientEnvironment.parse(request.environment).orElse(ClientEnvironment.DEVELOPMENT);
        client.setAttribute(ClientAttributes.ENVIRONMENT, env.value());
        client.setAttribute(ClientAttributes.OWNER_BUSINESS, request.ownerBusiness.strip());
        client.setAttribute(ClientAttributes.OWNER_TECH, request.ownerTech.strip());

        String minAcr = (request.minAcr == null || request.minAcr.isBlank())
                ? "lockhead-aal2"
                : request.minAcr.strip();
        client.setAttribute(ClientAttributes.MIN_ACR, minAcr);
        client.setAttribute(ClientAttributes.DEFAULT_ACR_VALUES, minAcr);
        client.setAttribute(ClientAttributes.MINIMUM_ACR_VALUE, minAcr);

        if (request.isSaml()) {
            configureSamlClient(client, request);
        } else {
            configureOidcClient(client, request, isCreate);
        }
    }

    private void configureOidcClient(ClientModel client, ClientRegistrationRequest request, boolean isCreate) {
        client.setProtocol("openid-connect");
        boolean isPublic = Boolean.TRUE.equals(request.publicClient)
                || "spa_mobile".equalsIgnoreCase(request.appType)
                || "public".equalsIgnoreCase(request.appType);
        client.setPublicClient(isPublic);
        String appType = request.appType != null && !request.appType.isBlank()
                ? request.appType.strip()
                : (isPublic ? "spa_mobile" : "server_web");
        client.setAttribute(ClientAttributes.APP_TYPE, appType);

        // FR-SSO-08.04 secure defaults: Authorization Code + PKCE S256, no Implicit, no ROPC, rotating refresh tokens
        client.setStandardFlowEnabled(true);
        client.setImplicitFlowEnabled(false);
        client.setDirectAccessGrantsEnabled(false);
        if (isCreate) {
            client.setServiceAccountsEnabled(false);
        }
        client.setAttribute(ClientAttributes.PKCE_CODE_CHALLENGE_METHOD, "S256");
        client.setAttribute(ClientAttributes.USE_REFRESH_TOKENS, "true");
        client.setAttribute(ClientAttributes.ROTATE_REFRESH_TOKENS, "true");

        int accessLifespan = request.accessTokenLifespan != null
                ? request.accessTokenLifespan
                : DEFAULT_ACCESS_TOKEN_LIFESPAN;
        client.setAttribute(ClientAttributes.ACCESS_TOKEN_LIFESPAN, String.valueOf(accessLifespan));

        Set<String> redirects = new LinkedHashSet<>();
        if (request.redirectUris != null) {
            request.redirectUris.stream()
                    .filter(u -> u != null && !u.isBlank())
                    .map(String::strip)
                    .forEach(redirects::add);
        }
        client.setRedirectUris(redirects);

        if (request.postLogoutRedirectUris != null && !request.postLogoutRedirectUris.isEmpty()) {
            List<String> postLogout = request.postLogoutRedirectUris.stream()
                    .filter(u -> u != null && !u.isBlank())
                    .map(String::strip)
                    .toList();
            client.setAttribute(ClientAttributes.POST_LOGOUT_REDIRECT_URIS, String.join("##", postLogout));
        }

        Set<String> origins = new LinkedHashSet<>();
        if (request.webOrigins != null && !request.webOrigins.isEmpty()) {
            request.webOrigins.stream()
                    .filter(o -> o != null && !o.isBlank())
                    .map(String::strip)
                    .forEach(origins::add);
        } else {
            for (String redirect : redirects) {
                extractOrigin(redirect).ifPresent(origins::add);
            }
        }
        client.setWebOrigins(origins);

        if (request.backchannelLogoutUrl != null && !request.backchannelLogoutUrl.isBlank()) {
            client.setAttribute(ClientAttributes.BACKCHANNEL_LOGOUT_URL, request.backchannelLogoutUrl.strip());
            client.setAttribute(ClientAttributes.BACKCHANNEL_LOGOUT_SESSION_REQUIRED, "true");
        }

        ensureAudienceProtocolMapper(client);
    }

    private void configureSamlClient(ClientModel client, ClientRegistrationRequest request) {
        client.setProtocol("saml");
        client.setPublicClient(false);
        client.setStandardFlowEnabled(true);
        client.setImplicitFlowEnabled(false);
        client.setDirectAccessGrantsEnabled(false);
        client.setServiceAccountsEnabled(false);
        client.setAttribute(ClientAttributes.APP_TYPE, "saml");
        client.setAttribute(ClientAttributes.SAML_CLIENT_SIGNATURE, "true");

        ClientValidation.ParsedSamlMetadata parsed = null;
        if (request.samlMetadataXml != null && !request.samlMetadataXml.isBlank()) {
            parsed = ClientValidation.parseSamlMetadata(request.samlMetadataXml);
        }
        String cert = request.samlSigningCertificate;
        if ((cert == null || cert.isBlank()) && parsed != null) {
            cert = parsed.signingCertificate();
        }
        if (cert != null) {
            client.setAttribute(ClientAttributes.SAML_SIGNING_CERTIFICATE, cert.strip());
        }
        Set<String> acsUrls = new LinkedHashSet<>();
        if (request.redirectUris != null) {
            request.redirectUris.stream().filter(u -> u != null && !u.isBlank()).map(String::strip).forEach(acsUrls::add);
        }
        if (parsed != null && parsed.acsUrls() != null) {
            acsUrls.addAll(parsed.acsUrls());
        }
        client.setRedirectUris(acsUrls);
    }

    private void ensureAudienceProtocolMapper(ClientModel client) {
        try {
            if (client.getProtocolMapperByName("openid-connect", AUDIENCE_MAPPER_NAME) != null) {
                return;
            }
        } catch (UnsupportedOperationException ignored) {
        }
        ProtocolMapperModel mapper = new ProtocolMapperModel();
        mapper.setName(AUDIENCE_MAPPER_NAME);
        mapper.setProtocol("openid-connect");
        mapper.setProtocolMapper(AUDIENCE_MAPPER_PROVIDER);
        Map<String, String> config = new HashMap<>();
        config.put("included.client.audience", client.getClientId());
        config.put("id.token.claim", "true");
        config.put("access.token.claim", "true");
        mapper.setConfig(config);
        try {
            client.addProtocolMapper(mapper);
        } catch (UnsupportedOperationException ignored) {
        }
    }

    private int revokeClientSessions(ClientModel client) {
        if (session == null) {
            return 0;
        }
        UserSessionProvider sessions;
        try {
            sessions = session.sessions();
        } catch (UnsupportedOperationException e) {
            return 0;
        }
        if (sessions == null) {
            return 0;
        }
        int count = 0;
        List<UserSessionModel> online = collectOnlineSessions(sessions, client);
        for (UserSessionModel us : online) {
            sessions.removeUserSession(realm, us);
            count++;
        }
        List<UserSessionModel> offline = collectOfflineSessions(sessions, client);
        for (UserSessionModel us : offline) {
            sessions.removeOfflineUserSession(realm, us);
            count++;
        }
        return count;
    }

    @SuppressWarnings("deprecation")
    private List<UserSessionModel> collectOnlineSessions(UserSessionProvider sessions, ClientModel client) {
        try {
            List<UserSessionModel> list = sessions.readOnlyStreamUserSessions(realm, client, -1, -1).toList();
            if (!list.isEmpty()) {
                return list;
            }
        } catch (UnsupportedOperationException ignored) {
        }
        try {
            Stream<UserSessionModel> stream = sessions.getUserSessionsStream(realm, client);
            return stream == null ? List.of() : stream.toList();
        } catch (UnsupportedOperationException e) {
            return List.of();
        }
    }

    @SuppressWarnings("deprecation")
    private List<UserSessionModel> collectOfflineSessions(UserSessionProvider sessions, ClientModel client) {
        try {
            return sessions.readOnlyStreamOfflineUserSessions(realm, client, -1, -1).toList();
        } catch (UnsupportedOperationException e) {
            return List.of();
        }
    }

    private static ClientRegistrationRequest mergeWithExisting(ClientModel client, ClientRegistrationRequest incoming) {
        if (incoming == null) {
            throw ClientProblem.invalid("request", "Request body is required");
        }
        ClientRegistrationRequest merged = new ClientRegistrationRequest();
        merged.step = incoming.step;
        merged.clientId = incoming.clientId != null ? incoming.clientId : client.getClientId();
        merged.name = incoming.name != null ? incoming.name : client.getName();
        merged.description = incoming.description != null ? incoming.description : client.getDescription();
        merged.protocol = incoming.protocol != null ? incoming.protocol : client.getProtocol();
        merged.appType = incoming.appType != null ? incoming.appType : client.getAttribute(ClientAttributes.APP_TYPE);
        merged.publicClient = incoming.publicClient != null ? incoming.publicClient : client.isPublicClient();
        merged.environment = incoming.environment != null
                ? incoming.environment
                : client.getAttribute(ClientAttributes.ENVIRONMENT);
        merged.homeUrl = incoming.homeUrl;
        merged.rootUrl = incoming.rootUrl != null ? incoming.rootUrl
                : (incoming.homeUrl == null && incoming.baseUrl == null ? client.getRootUrl() : null);
        merged.baseUrl = incoming.baseUrl;
        merged.ownerBusiness = incoming.ownerBusiness != null
                ? incoming.ownerBusiness
                : client.getAttribute(ClientAttributes.OWNER_BUSINESS);
        merged.ownerTech = incoming.ownerTech != null
                ? incoming.ownerTech
                : client.getAttribute(ClientAttributes.OWNER_TECH);
        merged.minAcr = incoming.minAcr != null ? incoming.minAcr : client.getAttribute(ClientAttributes.MIN_ACR);
        merged.redirectUris = incoming.redirectUris != null
                ? incoming.redirectUris
                : (client.getRedirectUris() == null ? List.of() : new ArrayList<>(client.getRedirectUris()));
        merged.postLogoutRedirectUris = incoming.postLogoutRedirectUris;
        merged.webOrigins = incoming.webOrigins != null
                ? incoming.webOrigins
                : (client.getWebOrigins() == null ? List.of() : new ArrayList<>(client.getWebOrigins()));
        merged.backchannelLogoutUrl = incoming.backchannelLogoutUrl != null
                ? incoming.backchannelLogoutUrl
                : client.getAttribute(ClientAttributes.BACKCHANNEL_LOGOUT_URL);
        merged.scopes = incoming.scopes;
        merged.clientAuthenticatorType = incoming.clientAuthenticatorType != null
                ? incoming.clientAuthenticatorType
                : client.getClientAuthenticatorType();
        merged.standardFlowEnabled = incoming.standardFlowEnabled != null
                ? incoming.standardFlowEnabled
                : client.isStandardFlowEnabled();
        merged.implicitFlowEnabled = incoming.implicitFlowEnabled;
        merged.directAccessGrantsEnabled = incoming.directAccessGrantsEnabled;
        merged.pkceCodeChallengeMethod = incoming.pkceCodeChallengeMethod;
        merged.accessTokenLifespan = incoming.accessTokenLifespan;
        merged.samlMetadataXml = incoming.samlMetadataXml;
        merged.samlSignatureRequired = incoming.samlSignatureRequired != null
                ? incoming.samlSignatureRequired
                : "true".equalsIgnoreCase(client.getAttribute(ClientAttributes.SAML_CLIENT_SIGNATURE));
        merged.samlSigningCertificate = incoming.samlSigningCertificate != null
                ? incoming.samlSigningCertificate
                : client.getAttribute(ClientAttributes.SAML_SIGNING_CERTIFICATE);
        merged.reason = incoming.reason;
        merged.approvedBy = incoming.approvedBy;
        return merged;
    }

    private static String summarizePendingUpdate(ClientRegistrationRequest req) {
        return "name=" + req.name + ";redirectUris=" + (req.redirectUris == null ? "[]" : req.redirectUris)
                + ";minAcr=" + req.minAcr + ";backchannelLogoutUrl=" + req.backchannelLogoutUrl;
    }

    private static boolean isDistinctApprover(String callerId, String approvedBy) {
        if (approvedBy == null || approvedBy.isBlank()) {
            return false;
        }
        if (callerId == null || callerId.isBlank()) {
            return true;
        }
        return !callerId.strip().equalsIgnoreCase(approvedBy.strip());
    }

    private static String normalizeAuthenticatorType(String requested) {
        if (requested == null || requested.isBlank()) {
            return ClientAttributes.AUTH_PRIVATE_KEY_JWT;
        }
        String norm = requested.strip();
        if (ClientAttributes.AUTH_CLIENT_SECRET.equalsIgnoreCase(norm)
                || ClientAttributes.AUTH_CLIENT_SECRET_BASIC.equalsIgnoreCase(norm)) {
            return ClientAttributes.AUTH_CLIENT_SECRET;
        }
        if (ClientAttributes.AUTH_PRIVATE_KEY_JWT.equalsIgnoreCase(norm)
                || ClientAttributes.AUTH_CLIENT_JWT.equalsIgnoreCase(norm)) {
            return ClientAttributes.AUTH_PRIVATE_KEY_JWT;
        }
        return norm;
    }

    private static String generateSecret() {
        byte[] bytes = new byte[32];
        RANDOM.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    private static java.util.Optional<String> extractOrigin(String uriStr) {
        try {
            URI u = new URI(uriStr);
            if (u.getScheme() == null || u.getHost() == null) {
                return java.util.Optional.empty();
            }
            int port = u.getPort();
            return java.util.Optional.of(
                    u.getScheme() + "://" + u.getHost() + (port > 0 ? ":" + port : ""));
        } catch (Exception e) {
            return java.util.Optional.empty();
        }
    }
}
