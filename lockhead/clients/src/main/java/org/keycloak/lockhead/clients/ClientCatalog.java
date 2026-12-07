package org.keycloak.lockhead.clients;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import org.keycloak.models.ClientModel;
import org.keycloak.models.KeycloakSession;
import org.keycloak.models.RealmModel;

/**
 * Connected application catalog query, filtering, detail view, and summary statistics for MH-34
 * (FR-SSO-08.01, 08.07, LH-D07).
 * <p>
 * Client secrets are never included in catalog rows or detail responses.
 */
public class ClientCatalog {

    public static final int DEFAULT_MAX = 20;
    public static final Duration BACKCHANNEL_ERROR_WINDOW = Duration.ofHours(24);
    public static final Duration SECRET_EXPIRY_WARNING_WINDOW = Duration.ofDays(30);

    public record Filter(String search, String environment, String type, String state) {
    }

    /** Summary row for MH-34 table; never exposes client secrets (LH-D07). */
    public record ClientSummary(
            String id,
            String clientId,
            String name,
            String protocol,
            String appType,
            boolean publicClient,
            String environment,
            String minAcr,
            String ownerBusiness,
            String ownerTech,
            boolean backchannelConfigured,
            String backchannelLogoutUrl,
            Integer backchannelLastStatus,
            int backchannelErrorCount,
            String backchannelLastCheckedAt,
            boolean backchannelHealthy,
            long activeSessions,
            String state,
            boolean enabled,
            String secretExpiresAt,
            String secretHint) {
    }

    /** Detailed view for MH-34 side panel and {@code GET /{id}}; never exposes client secrets (LH-D07). */
    public record ClientDetail(
            String id,
            String clientId,
            String name,
            String description,
            String protocol,
            String appType,
            boolean publicClient,
            String clientAuthenticatorType,
            String environment,
            String minAcr,
            String homeUrl,
            String ownerBusiness,
            String ownerTech,
            List<String> redirectUris,
            List<String> postLogoutRedirectUris,
            List<String> webOrigins,
            String backchannelLogoutUrl,
            Integer backchannelLastStatus,
            int backchannelErrorCount,
            String backchannelLastCheckedAt,
            boolean backchannelHealthy,
            boolean standardFlowEnabled,
            boolean implicitFlowEnabled,
            boolean directAccessGrantsEnabled,
            String pkceCodeChallengeMethod,
            boolean rotateRefreshTokens,
            boolean hasAudienceMapper,
            long activeSessions,
            String state,
            boolean enabled,
            String secretVersion,
            String secretHint,
            String secretExpiresAt,
            String approvalRequestId,
            String approvalKind,
            String approvalStatus,
            String approvalRequestedBy) {
    }

    /** The 4 stat cards of MH-34 plus failing back-channel client IDs. */
    public record CatalogStats(
            int totalApps,
            Map<String, Integer> appsByEnvironment,
            int loginsToday,
            Map<String, Integer> loginsTodayByApp,
            int backChannelErrors24h,
            List<String> failingBackChannelClients,
            int secretsExpiring30d) {
    }

    public record CatalogPage(int total, int first, int max, List<ClientSummary> clients, CatalogStats stats) {
    }

    private final KeycloakSession session;
    private final RealmModel realm;
    private final Clock clock;

    public ClientCatalog(KeycloakSession session, RealmModel realm, Clock clock) {
        this.session = session;
        this.realm = realm;
        this.clock = clock;
    }

    public CatalogPage page(Filter filter, int first, int max) {
        List<ClientSummary> rows = list(filter);
        int from = Math.max(0, Math.min(first, rows.size()));
        int to = Math.min(rows.size(), from + Math.max(0, max));
        return new CatalogPage(rows.size(), first, max, rows.subList(from, to), stats());
    }

    public List<ClientSummary> list(Filter filter) {
        Filter f = filter == null ? new Filter(null, null, null, null) : filter;
        return managedClients()
                .stream()
                .filter(c -> matchesSearch(c, f.search()))
                .filter(c -> matchesAttr(f.environment(), effectiveEnvironment(c)))
                .filter(c -> matchesType(c, f.type()))
                .filter(c -> matchesAttr(f.state(), effectiveState(c)))
                .map(this::toSummary)
                .sorted(Comparator.comparing(ClientSummary::clientId))
                .toList();
    }

    public ClientDetail detail(ClientModel client) {
        String backchannelUrl = blankToNull(client.getAttribute(ClientAttributes.BACKCHANNEL_LOGOUT_URL));
        Integer lastStatus = parseIntOrNull(client.getAttribute(ClientAttributes.BACKCHANNEL_LAST_STATUS));
        int errorCount = BackChannelLogoutProbe.errorCount24h(client, clock.instant());
        boolean healthy = backchannelUrl != null && lastStatus != null
                && BackChannelLogoutProbe.isHealthyStatus(lastStatus);

        List<String> redirects = client.getRedirectUris() == null
                ? List.of()
                : client.getRedirectUris().stream().sorted().toList();
        List<String> origins = client.getWebOrigins() == null
                ? List.of()
                : client.getWebOrigins().stream().sorted().toList();
        String postLogoutRaw = client.getAttribute(ClientAttributes.POST_LOGOUT_REDIRECT_URIS);
        List<String> postLogout = (postLogoutRaw == null || postLogoutRaw.isBlank())
                ? List.of()
                : List.of(postLogoutRaw.split("##"));

        boolean hasAudienceMapper = hasAudienceMapper(client);

        return new ClientDetail(
                client.getId(),
                client.getClientId(),
                client.getName(),
                client.getDescription(),
                client.getProtocol() == null ? "openid-connect" : client.getProtocol(),
                effectiveAppType(client),
                client.isPublicClient(),
                client.getClientAuthenticatorType(),
                effectiveEnvironment(client),
                client.getAttribute(ClientAttributes.MIN_ACR),
                client.getRootUrl() != null ? client.getRootUrl() : client.getBaseUrl(),
                client.getAttribute(ClientAttributes.OWNER_BUSINESS),
                client.getAttribute(ClientAttributes.OWNER_TECH),
                redirects,
                postLogout,
                origins,
                backchannelUrl,
                lastStatus,
                errorCount,
                client.getAttribute(ClientAttributes.BACKCHANNEL_LAST_CHECKED_AT),
                healthy,
                client.isStandardFlowEnabled(),
                client.isImplicitFlowEnabled(),
                client.isDirectAccessGrantsEnabled(),
                client.getAttribute(ClientAttributes.PKCE_CODE_CHALLENGE_METHOD),
                "true".equalsIgnoreCase(client.getAttribute(ClientAttributes.ROTATE_REFRESH_TOKENS)),
                hasAudienceMapper,
                activeSessions(client),
                effectiveState(client),
                client.isEnabled(),
                client.getAttribute(ClientAttributes.SECRET_VERSION),
                client.getAttribute(ClientAttributes.SECRET_HINT),
                client.getAttribute(ClientAttributes.SECRET_EXPIRES_AT),
                client.getAttribute(ClientAttributes.APPROVAL_REQUEST_ID),
                client.getAttribute(ClientAttributes.APPROVAL_KIND),
                client.getAttribute(ClientAttributes.APPROVAL_STATUS),
                client.getAttribute(ClientAttributes.APPROVAL_REQUESTED_BY));
    }

    public CatalogStats stats() {
        List<ClientModel> clients = managedClients();
        Map<String, Integer> byEnv = new LinkedHashMap<>();
        byEnv.put(ClientEnvironment.DEVELOPMENT.value(), 0);
        byEnv.put(ClientEnvironment.UAT.value(), 0);
        byEnv.put(ClientEnvironment.PRODUCTION.value(), 0);

        Instant now = clock.instant();
        LocalDate today = LocalDate.ofInstant(now, ZoneOffset.UTC);
        int loginsToday = 0;
        Map<String, Integer> loginsByApp = new LinkedHashMap<>();
        int backChannelErrors24h = 0;
        List<String> failingClients = new ArrayList<>();
        int secretsExpiring30d = 0;

        for (ClientModel client : clients) {
            String env = effectiveEnvironment(client);
            byEnv.merge(env, 1, Integer::sum);

            int appLogins = loginsForToday(client, today);
            loginsToday += appLogins;
            loginsByApp.put(client.getClientId(), appLogins);

            if (hasBackChannelErrorInLast24h(client, now)) {
                backChannelErrors24h++;
                failingClients.add(client.getClientId());
            }

            if (isSecretExpiringWithin30Days(client, now)) {
                secretsExpiring30d++;
            }
        }

        return new CatalogStats(
                clients.size(),
                byEnv,
                loginsToday,
                loginsByApp,
                backChannelErrors24h,
                List.copyOf(failingClients),
                secretsExpiring30d);
    }

    public ClientSummary toSummary(ClientModel client) {
        String backchannelUrl = blankToNull(client.getAttribute(ClientAttributes.BACKCHANNEL_LOGOUT_URL));
        Integer lastStatus = parseIntOrNull(client.getAttribute(ClientAttributes.BACKCHANNEL_LAST_STATUS));
        int errorCount = BackChannelLogoutProbe.errorCount24h(client, clock.instant());
        boolean healthy = backchannelUrl != null && lastStatus != null
                && BackChannelLogoutProbe.isHealthyStatus(lastStatus);

        return new ClientSummary(
                client.getId(),
                client.getClientId(),
                client.getName(),
                client.getProtocol() == null ? "openid-connect" : client.getProtocol(),
                effectiveAppType(client),
                client.isPublicClient(),
                effectiveEnvironment(client),
                client.getAttribute(ClientAttributes.MIN_ACR),
                client.getAttribute(ClientAttributes.OWNER_BUSINESS),
                client.getAttribute(ClientAttributes.OWNER_TECH),
                backchannelUrl != null,
                backchannelUrl,
                lastStatus,
                errorCount,
                client.getAttribute(ClientAttributes.BACKCHANNEL_LAST_CHECKED_AT),
                healthy,
                activeSessions(client),
                effectiveState(client),
                client.isEnabled(),
                client.getAttribute(ClientAttributes.SECRET_EXPIRES_AT),
                client.getAttribute(ClientAttributes.SECRET_HINT));
    }

    private List<ClientModel> managedClients() {
        return realm.getClientsStream()
                .filter(c -> !ClientAttributes.SYSTEM_CLIENTS.contains(c.getClientId()))
                .toList();
    }

    private long activeSessions(ClientModel client) {
        if (session == null) {
            return 0L;
        }
        try {
            if (session.sessions() == null) {
                return 0L;
            }
            return session.sessions().getActiveUserSessions(realm, client);
        } catch (UnsupportedOperationException e) {
            return 0L;
        }
    }

    private int loginsForToday(ClientModel client, LocalDate today) {
        String recordedDate = client.getAttribute(ClientAttributes.LOGINS_TODAY_DATE);
        Integer recordedCount = parseIntOrNull(client.getAttribute(ClientAttributes.LOGINS_TODAY));
        if (recordedCount != null && (recordedDate == null || today.toString().equals(recordedDate))) {
            return Math.max(0, recordedCount);
        }
        return (int) activeSessions(client);
    }

    private static boolean hasBackChannelErrorInLast24h(ClientModel client, Instant now) {
        Integer lastStatus = parseIntOrNull(client.getAttribute(ClientAttributes.BACKCHANNEL_LAST_STATUS));
        String lastErrorAt = client.getAttribute(ClientAttributes.BACKCHANNEL_LAST_ERROR_AT);
        if (lastErrorAt != null && !lastErrorAt.isBlank()) {
            try {
                Instant errTime = Instant.parse(lastErrorAt.strip());
                if (!errTime.isBefore(now.minus(BACKCHANNEL_ERROR_WINDOW))) {
                    return true;
                }
            } catch (DateTimeParseException ignored) {
            }
        }
        return lastStatus != null && !BackChannelLogoutProbe.isHealthyStatus(lastStatus);
    }

    private static boolean isSecretExpiringWithin30Days(ClientModel client, Instant now) {
        String expiresAtStr = client.getAttribute(ClientAttributes.SECRET_EXPIRES_AT);
        if (expiresAtStr == null || expiresAtStr.isBlank()) {
            return false;
        }
        try {
            Instant expiresAt = Instant.parse(expiresAtStr.strip());
            return !expiresAt.isAfter(now.plus(SECRET_EXPIRY_WARNING_WINDOW));
        } catch (DateTimeParseException e) {
            return false;
        }
    }

    private static boolean hasAudienceMapper(ClientModel client) {
        try {
            if (client.getProtocolMapperByName("openid-connect", ClientGovernanceService.AUDIENCE_MAPPER_NAME) != null) {
                return true;
            }
            return client.getProtocolMappersStream()
                    .anyMatch(m -> ClientGovernanceService.AUDIENCE_MAPPER_PROVIDER.equals(m.getProtocolMapper()));
        } catch (UnsupportedOperationException e) {
            return false;
        }
    }

    private static boolean matchesSearch(ClientModel client, String search) {
        if (search == null || search.isBlank()) {
            return true;
        }
        String q = search.strip().toLowerCase(Locale.ROOT);
        String cid = client.getClientId() == null ? "" : client.getClientId().toLowerCase(Locale.ROOT);
        String name = client.getName() == null ? "" : client.getName().toLowerCase(Locale.ROOT);
        return cid.contains(q) || name.contains(q);
    }

    private static boolean matchesAttr(String filterVal, String actual) {
        if (filterVal == null || filterVal.isBlank()) {
            return true;
        }
        return filterVal.strip().equalsIgnoreCase(actual == null ? "" : actual);
    }

    private static boolean matchesType(ClientModel client, String typeFilter) {
        if (typeFilter == null || typeFilter.isBlank()) {
            return true;
        }
        String f = typeFilter.strip().toLowerCase(Locale.ROOT);
        String appType = effectiveAppType(client).toLowerCase(Locale.ROOT);
        if (f.equals(appType)) {
            return true;
        }
        if ("saml".equals(f)) {
            return "saml".equalsIgnoreCase(client.getProtocol());
        }
        return false;
    }

    private static String effectiveEnvironment(ClientModel client) {
        String env = client.getAttribute(ClientAttributes.ENVIRONMENT);
        return (env == null || env.isBlank()) ? ClientEnvironment.DEVELOPMENT.value() : env.strip();
    }

    private static String effectiveState(ClientModel client) {
        String state = client.getAttribute(ClientAttributes.STATE);
        if (state != null && !state.isBlank()) {
            return state.strip();
        }
        return client.isEnabled() ? ClientState.ACTIVE.value() : ClientState.SUSPENDED.value();
    }

    private static String effectiveAppType(ClientModel client) {
        String appType = client.getAttribute(ClientAttributes.APP_TYPE);
        if (appType != null && !appType.isBlank()) {
            return appType.strip();
        }
        if ("saml".equalsIgnoreCase(client.getProtocol())) {
            return "saml";
        }
        return client.isPublicClient() ? "spa_mobile" : "server_web";
    }

    private static Integer parseIntOrNull(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        try {
            return Integer.valueOf(raw.strip());
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private static String blankToNull(String val) {
        return val == null || val.isBlank() ? null : val.strip();
    }
}
