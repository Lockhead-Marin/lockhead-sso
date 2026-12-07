package org.keycloak.lockhead.tests;

import java.io.Closeable;
import java.io.IOException;
import java.io.OutputStream;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.URI;
import java.net.URLDecoder;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Clock;
import java.util.ArrayList;
import java.util.Base64;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;

import org.keycloak.common.VerificationException;
import org.keycloak.representations.AccessTokenResponse;
import org.keycloak.representations.IDToken;
import org.keycloak.representations.LogoutToken;
import org.keycloak.util.JsonSerialization;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

/**
 * Minimal in-process OIDC Backend-For-Frontend (BFF) sample application implementing SRS §3.4 (LH-012).
 *
 * <p>Provides two standard presets ({@link #createPortalApp} for {@code app-portal} and {@link #createDocsApp} for
 * {@code app-docs}) that replace legacy CRM as the "first and second app" in Lockhead acceptance scenarios:
 * <ul>
 *   <li>Authorization Code flow with PKCE ({@code S256}), {@code state}, and {@code nonce}.</li>
 *   <li>Server-side code exchange and token storage; browsers only receive an {@code HttpOnly; Secure; SameSite=Lax}
 *       session cookie and never see access, refresh, or ID tokens in URLs or bodies.</li>
 *   <li>Step-up authentication helper ({@code /step-up}) redirecting with {@code acr_values=lockhead-phr&max_age=1800}.</li>
 *   <li>Back-channel logout endpoint ({@code /backchannel-logout}) verifying the signed logout token via
 *       {@link JwksCacheVerifier}, invalidating matching server-side sessions, and recording received logout tokens.</li>
 *   <li>10-minute JWKS caching with automatic single reload on unknown {@code kid} (FR-SSO-13.02).</li>
 * </ul>
 */
public final class SampleBffApp implements Closeable {

    public static final String ROOT_PATH = "/";
    public static final String CALLBACK_PATH = "/callback";
    public static final String STEP_UP_PATH = "/step-up";
    public static final String LOGOUT_PATH = "/logout";
    public static final String LOGGED_OUT_PATH = "/logged-out";
    public static final String BACKCHANNEL_LOGOUT_PATH = "/backchannel-logout";

    /** Step-up ACR for sensitive functions (SRS §3.4); the {@code LockheadAcr} constant itself belongs to LH-005. */
    public static final String STEP_UP_ACR = "lockhead-phr";
    public static final int STEP_UP_MAX_AGE_SECONDS = 1800;

    private static final SecureRandom RANDOM = new SecureRandom();

    private final String clientId;
    private final String clientSecret;
    private final String issuer;
    private final String contextPath;
    private final TokenExchanger tokenExchanger;
    private final JwksCacheVerifier jwksVerifier;
    private final Clock clock;

    private HttpServer httpServer;
    private String baseUrl;

    private final Map<String, PendingAuthRequest> pendingAuthByState = new ConcurrentHashMap<>();
    private final Map<String, BffSession> sessionsById = new ConcurrentHashMap<>();
    private final Map<String, String> userSubByEmployeeId = new ConcurrentHashMap<>();
    private final Set<String> processedLogoutJtis = ConcurrentHashMap.newKeySet();
    private final List<LogoutToken> recordedLogoutTokens = Collections.synchronizedList(new ArrayList<>());
    private final BlockingQueue<LogoutToken> logoutTokenQueue = new LinkedBlockingQueue<>();

    public SampleBffApp(
            String clientId,
            String clientSecret,
            String issuer,
            String baseUrl,
            TokenExchanger tokenExchanger,
            JwksCacheVerifier jwksVerifier,
            Clock clock) {
        this.clientId = Objects.requireNonNull(clientId, "clientId");
        this.clientSecret = Objects.requireNonNull(clientSecret, "clientSecret");
        this.issuer = stripTrailingSlash(Objects.requireNonNull(issuer, "issuer"));
        this.baseUrl = stripTrailingSlash(Objects.requireNonNull(baseUrl, "baseUrl"));
        this.contextPath = extractContextPath(this.baseUrl);
        this.tokenExchanger = Objects.requireNonNull(tokenExchanger, "tokenExchanger");
        this.jwksVerifier = Objects.requireNonNull(jwksVerifier, "jwksVerifier");
        this.clock = Objects.requireNonNull(clock, "clock");
    }

    /**
     * Creates the first sample BFF app ({@code app-portal}).
     */
    public static SampleBffApp createPortalApp(
            String issuer,
            TokenExchanger tokenExchanger,
            JwksCacheVerifier jwksVerifier,
            Clock clock) {
        return new SampleBffApp(
                LockheadRealmConfig.APP_PORTAL_CLIENT_ID,
                LockheadRealmConfig.APP_PORTAL_SECRET,
                issuer,
                LockheadRealmConfig.APP_PORTAL_DEFAULT_BASE_URL,
                tokenExchanger,
                jwksVerifier,
                clock);
    }

    /**
     * Creates the second sample BFF app ({@code app-docs}).
     */
    public static SampleBffApp createDocsApp(
            String issuer,
            TokenExchanger tokenExchanger,
            JwksCacheVerifier jwksVerifier,
            Clock clock) {
        return new SampleBffApp(
                LockheadRealmConfig.APP_DOCS_CLIENT_ID,
                LockheadRealmConfig.APP_DOCS_SECRET,
                issuer,
                LockheadRealmConfig.APP_DOCS_DEFAULT_BASE_URL,
                tokenExchanger,
                jwksVerifier,
                clock);
    }

    /**
     * Creates a live HTTP {@link TokenExchanger} that posts authorization codes to Keycloak's token endpoint.
     */
    public static TokenExchanger httpTokenExchanger(String issuer, HttpClient httpClient) {
        URI tokenUri = URI.create(stripTrailingSlash(issuer) + "/protocol/openid-connect/token");
        return new HttpTokenExchanger(tokenUri, httpClient);
    }

    /**
     * Starts an embedded {@link HttpServer} bound to {@code 127.0.0.1} on an ephemeral port and updates {@link #baseUrl()}
     * to {@code http://localhost:<port><contextPath>} (which satisfies {@code lockhead-baseline} client policy).
     */
    public SampleBffApp startHttpServer() throws IOException {
        if (httpServer != null) {
            return this;
        }
        httpServer = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
        String prefix = contextPath.isEmpty() ? "/" : contextPath;
        httpServer.createContext(prefix, this::handleHttpExchange);
        httpServer.start();
        int port = httpServer.getAddress().getPort();
        this.baseUrl = "http://localhost:" + port + contextPath;
        return this;
    }

    public String clientId() {
        return clientId;
    }

    public String clientSecret() {
        return clientSecret;
    }

    public String issuer() {
        return issuer;
    }

    public String baseUrl() {
        return baseUrl;
    }

    public String callbackUri() {
        return baseUrl + CALLBACK_PATH;
    }

    public String stepUpUri() {
        return baseUrl + STEP_UP_PATH;
    }

    public String logoutUri() {
        return baseUrl + LOGOUT_PATH;
    }

    public String loggedOutUri() {
        return baseUrl + LOGGED_OUT_PATH;
    }

    public String backchannelLogoutUri() {
        return baseUrl + BACKCHANNEL_LOGOUT_PATH;
    }

    public String sessionCookieName() {
        return "LOCKHEAD_BFF_SESSION_" + clientId.replace('-', '_').toUpperCase();
    }

    public JwksCacheVerifier jwksVerifier() {
        return jwksVerifier;
    }

    /**
     * Computes an RFC 7636 PKCE {@code S256} code challenge from a {@code code_verifier}.
     */
    public static String computePkceS256Challenge(String codeVerifier) {
        Objects.requireNonNull(codeVerifier, "codeVerifier");
        try {
            MessageDigest sha256 = MessageDigest.getInstance("SHA-256");
            byte[] digest = sha256.digest(codeVerifier.getBytes(StandardCharsets.US_ASCII));
            return Base64.getUrlEncoder().withoutPadding().encodeToString(digest);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 unavailable", e);
        }
    }

    /**
     * Starts an authorization request (creating server-side {@code state}, {@code nonce}, and {@code code_verifier})
     * and returns the pending request details including the full redirect URL.
     */
    public PendingAuthRequest beginAuthorization(String requiredAcr, Integer maxAgeSeconds) {
        String state = randomUrlSafeToken(24);
        String nonce = randomUrlSafeToken(24);
        String codeVerifier = randomUrlSafeToken(48);
        String codeChallenge = computePkceS256Challenge(codeVerifier);

        StringBuilder url = new StringBuilder(issuer)
                .append("/protocol/openid-connect/auth")
                .append("?response_type=code")
                .append("&client_id=").append(urlEncode(clientId))
                .append("&redirect_uri=").append(urlEncode(callbackUri()))
                .append("&scope=openid")
                .append("&state=").append(urlEncode(state))
                .append("&nonce=").append(urlEncode(nonce))
                .append("&code_challenge=").append(urlEncode(codeChallenge))
                .append("&code_challenge_method=S256");
        if (requiredAcr != null && !requiredAcr.isBlank()) {
            url.append("&acr_values=").append(urlEncode(requiredAcr));
        }
        if (maxAgeSeconds != null) {
            url.append("&max_age=").append(maxAgeSeconds);
        }

        PendingAuthRequest pending = new PendingAuthRequest(
                state,
                nonce,
                codeVerifier,
                codeChallenge,
                requiredAcr,
                maxAgeSeconds,
                url.toString(),
                clock.instant().getEpochSecond());
        pendingAuthByState.put(state, pending);
        return pending;
    }

    /**
     * Builds a step-up authentication redirect URL with {@code acr_values=lockhead-phr&max_age=1800} (SRS §3.4).
     */
    public PendingAuthRequest beginStepUpAuthorization() {
        return beginAuthorization(STEP_UP_ACR, STEP_UP_MAX_AGE_SECONDS);
    }

    /**
     * Dispatches an HTTP request to the BFF (used both by the embedded {@link HttpServer} and by in-memory tests).
     */
    public BffResponse handle(BffRequest request) {
        Objects.requireNonNull(request, "request");
        String relativePath = normalizePath(request.path());
        return switch (relativePath) {
            case ROOT_PATH -> handleHome(request);
            case STEP_UP_PATH -> handleStepUp(request);
            case CALLBACK_PATH -> handleCallback(request);
            case LOGOUT_PATH -> handleLogout(request);
            case LOGGED_OUT_PATH -> BffResponse.ok("{\"status\":\"logged_out\",\"client\":\"" + clientId + "\"}", Map.of());
            case BACKCHANNEL_LOGOUT_PATH -> handleBackchannelLogout(request);
            default -> new BffResponse(404, Map.of("Content-Type", "application/json"), "{\"error\":\"not_found\"}");
        };
    }

    private BffResponse handleHome(BffRequest request) {
        Optional<BffSession> session = resolveSession(request);
        if (session.isEmpty()) {
            PendingAuthRequest pending = beginAuthorization(null, null);
            return BffResponse.redirect(pending.authorizationUrl(), Map.of());
        }
        BffSession active = session.get();
        String safeBody = String.format(
                "{\"authenticated\":true,\"client\":\"%s\",\"sub\":\"%s\",\"username\":\"%s\",\"employee_id\":\"%s\",\"sid\":\"%s\",\"acr\":\"%s\"}",
                clientId,
                nullToEmpty(active.subject()),
                nullToEmpty(active.username()),
                nullToEmpty(active.employeeId()),
                nullToEmpty(active.ssoSessionId()),
                nullToEmpty(active.acr()));
        return BffResponse.ok(safeBody, Map.of());
    }

    private BffResponse handleStepUp(BffRequest request) {
        Optional<BffSession> session = resolveSession(request);
        if (session.isPresent() && STEP_UP_ACR.equals(session.get().acr())) {
            String body = String.format(
                    "{\"step_up_satisfied\":true,\"client\":\"%s\",\"sub\":\"%s\",\"acr\":\"%s\"}",
                    clientId, session.get().subject(), session.get().acr());
            return BffResponse.ok(body, Map.of());
        }
        PendingAuthRequest stepUp = beginStepUpAuthorization();
        return BffResponse.redirect(stepUp.authorizationUrl(), Map.of());
    }

    private BffResponse handleCallback(BffRequest request) {
        Map<String, String> query = parseQuery(request.query());
        if (query.containsKey("error")) {
            return new BffResponse(400, Map.of("Content-Type", "application/json"),
                    "{\"error\":\"" + query.get("error") + "\"}");
        }
        String code = query.get("code");
        String state = query.get("state");
        if (code == null || code.isBlank() || state == null || state.isBlank()) {
            return new BffResponse(400, Map.of("Content-Type", "application/json"),
                    "{\"error\":\"missing_code_or_state\"}");
        }

        PendingAuthRequest pending = pendingAuthByState.remove(state);
        if (pending == null) {
            return new BffResponse(400, Map.of("Content-Type", "application/json"),
                    "{\"error\":\"invalid_or_replayed_state\"}");
        }

        AccessTokenResponse tokenResponse;
        try {
            tokenResponse = tokenExchanger.exchangeCode(new CodeExchangeRequest(
                    clientId,
                    clientSecret,
                    code,
                    callbackUri(),
                    pending.codeVerifier()));
        } catch (Exception e) {
            return new BffResponse(400, Map.of("Content-Type", "application/json"),
                    "{\"error\":\"token_exchange_failed\",\"detail\":\"" + sanitizeJson(e.getMessage()) + "\"}");
        }

        if (tokenResponse == null || tokenResponse.getIdToken() == null || tokenResponse.getToken() == null) {
            return new BffResponse(400, Map.of("Content-Type", "application/json"),
                    "{\"error\":\"incomplete_token_response\"}");
        }

        IDToken idToken;
        try {
            idToken = jwksVerifier.verifyIdToken(
                    tokenResponse.getIdToken(),
                    issuer,
                    clientId,
                    pending.nonce(),
                    pending.requiredAcr());
            jwksVerifier.verifyAccessToken(tokenResponse.getToken(), issuer);
        } catch (VerificationException e) {
            return new BffResponse(401, Map.of("Content-Type", "application/json"),
                    "{\"error\":\"invalid_token\",\"detail\":\"" + sanitizeJson(e.getMessage()) + "\"}");
        }

        String employeeId = Optional.ofNullable(idToken.getOtherClaims().get("employee_id"))
                .map(Object::toString)
                .orElse(null);
        if (employeeId != null) {
            userSubByEmployeeId.putIfAbsent(employeeId, idToken.getSubject());
        }

        // Reuse existing BFF session ID on step-up if present, otherwise mint a new BFF session ID
        String bffSessionId = resolveSessionCookieValue(request)
                .filter(sessionsById::containsKey)
                .orElseGet(() -> UUID.randomUUID().toString());

        BffSession bffSession = new BffSession(
                bffSessionId,
                idToken.getSubject(),
                idToken.getPreferredUsername(),
                employeeId,
                idToken.getSessionId(),
                idToken.getAcr(),
                tokenResponse.getToken(),
                tokenResponse.getRefreshToken(),
                tokenResponse.getIdToken(),
                clock.instant().getEpochSecond());
        sessionsById.put(bffSessionId, bffSession);

        String setCookie = String.format(
                "%s=%s; Path=/; HttpOnly; Secure; SameSite=Lax",
                sessionCookieName(), bffSessionId);
        String safeBody = String.format(
                "{\"authenticated\":true,\"client\":\"%s\",\"sub\":\"%s\",\"username\":\"%s\",\"employee_id\":\"%s\",\"sid\":\"%s\",\"acr\":\"%s\"}",
                clientId,
                nullToEmpty(bffSession.subject()),
                nullToEmpty(bffSession.username()),
                nullToEmpty(bffSession.employeeId()),
                nullToEmpty(bffSession.ssoSessionId()),
                nullToEmpty(bffSession.acr()));
        return BffResponse.ok(safeBody, Map.of("Set-Cookie", setCookie));
    }

    private BffResponse handleLogout(BffRequest request) {
        Optional<String> bffSessionId = resolveSessionCookieValue(request);
        BffSession removed = bffSessionId.map(sessionsById::remove).orElse(null);

        String clearCookie = String.format(
                "%s=; Path=/; Max-Age=0; HttpOnly; Secure; SameSite=Lax",
                sessionCookieName());
        String logoutState = randomUrlSafeToken(16);
        StringBuilder rpLogoutUrl = new StringBuilder(issuer)
                .append("/protocol/openid-connect/logout")
                .append("?post_logout_redirect_uri=").append(urlEncode(loggedOutUri()))
                .append("&state=").append(urlEncode(logoutState));
        if (removed != null && removed.idToken() != null) {
            rpLogoutUrl.append("&id_token_hint=").append(urlEncode(removed.idToken()));
        } else {
            rpLogoutUrl.append("&client_id=").append(urlEncode(clientId));
        }

        return BffResponse.redirect(rpLogoutUrl.toString(), Map.of("Set-Cookie", clearCookie));
    }

    private BffResponse handleBackchannelLogout(BffRequest request) {
        if (!"POST".equalsIgnoreCase(request.method())) {
            return new BffResponse(405, Map.of("Content-Type", "application/json"), "{\"error\":\"method_not_allowed\"}");
        }
        Map<String, String> form = parseQuery(request.body());
        String rawLogoutToken = form.get("logout_token");
        if (rawLogoutToken == null || rawLogoutToken.isBlank()) {
            return new BffResponse(400, Map.of("Content-Type", "application/json", "Cache-Control", "no-store"),
                    "{\"error\":\"missing_logout_token\"}");
        }

        LogoutToken logoutToken;
        try {
            logoutToken = jwksVerifier.verifyLogoutToken(rawLogoutToken, issuer, clientId);
        } catch (VerificationException e) {
            return new BffResponse(400, Map.of("Content-Type", "application/json", "Cache-Control", "no-store"),
                    "{\"error\":\"invalid_logout_token\",\"detail\":\"" + sanitizeJson(e.getMessage()) + "\"}");
        }

        if (!processedLogoutJtis.add(logoutToken.getId())) {
            return new BffResponse(400, Map.of("Content-Type", "application/json", "Cache-Control", "no-store"),
                    "{\"error\":\"replayed_logout_token\"}");
        }

        String targetSid = logoutToken.getSid();
        String targetSub = logoutToken.getSubject();
        sessionsById.entrySet().removeIf(entry -> {
            BffSession session = entry.getValue();
            boolean sidMatch = targetSid != null && targetSid.equals(session.ssoSessionId());
            boolean subMatch = targetSid == null && targetSub != null && targetSub.equals(session.subject());
            return sidMatch || subMatch;
        });

        recordedLogoutTokens.add(logoutToken);
        logoutTokenQueue.offer(logoutToken);

        return new BffResponse(
                200,
                Map.of("Content-Type", "application/json", "Cache-Control", "no-store"),
                "{\"status\":\"logged_out\"}");
    }

    private void handleHttpExchange(HttpExchange exchange) throws IOException {
        try (exchange) {
            String body = new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
            Map<String, String> headers = new LinkedHashMap<>();
            exchange.getRequestHeaders().forEach((k, v) -> {
                if (v != null && !v.isEmpty()) {
                    headers.put(k, String.join("; ", v));
                }
            });
            BffRequest bffRequest = new BffRequest(
                    exchange.getRequestMethod(),
                    exchange.getRequestURI().getPath(),
                    exchange.getRequestURI().getRawQuery(),
                    headers,
                    body);
            BffResponse response = handle(bffRequest);
            response.headers().forEach((k, v) -> exchange.getResponseHeaders().set(k, v));
            byte[] responseBytes = response.body() == null
                    ? new byte[0]
                    : response.body().getBytes(StandardCharsets.UTF_8);
            exchange.sendResponseHeaders(response.status(), responseBytes.length == 0 ? -1 : responseBytes.length);
            if (responseBytes.length > 0) {
                try (OutputStream out = exchange.getResponseBody()) {
                    out.write(responseBytes);
                }
            }
        }
    }

    /**
     * Returns all verified back-channel {@link LogoutToken}s received by this BFF instance.
     */
    public List<LogoutToken> recordedLogoutTokens() {
        synchronized (recordedLogoutTokens) {
            return List.copyOf(recordedLogoutTokens);
        }
    }

    /**
     * Polls for the next verified back-channel {@link LogoutToken}.
     */
    public LogoutToken pollLogoutToken(long timeout, TimeUnit unit) throws InterruptedException {
        return logoutTokenQueue.poll(timeout, unit);
    }

    /**
     * Looks up a server-side BFF session by its session cookie ID.
     */
    public Optional<BffSession> getSession(String bffSessionId) {
        return Optional.ofNullable(sessionsById.get(bffSessionId));
    }

    /**
     * Returns the current number of active server-side BFF sessions.
     */
    public int activeSessionCount() {
        return sessionsById.size();
    }

    /**
     * Returns the subject mapped for a given {@code employee_id} on first login (SRS §3.4 step 4).
     */
    public Optional<String> mappedSubjectForEmployeeId(String employeeId) {
        return Optional.ofNullable(userSubByEmployeeId.get(employeeId));
    }

    public Optional<BffSession> resolveSession(BffRequest request) {
        return resolveSessionCookieValue(request).map(sessionsById::get);
    }

    public Optional<String> resolveSessionCookieValue(BffRequest request) {
        String cookieHeader = request.header("Cookie");
        if (cookieHeader == null || cookieHeader.isBlank()) {
            return Optional.empty();
        }
        String targetName = sessionCookieName();
        for (String part : cookieHeader.split(";")) {
            String trimmed = part.trim();
            int eq = trimmed.indexOf('=');
            if (eq > 0) {
                String name = trimmed.substring(0, eq).trim();
                String value = trimmed.substring(eq + 1).trim();
                if (targetName.equals(name) && !value.isEmpty()) {
                    return Optional.of(value);
                }
            }
        }
        return Optional.empty();
    }

    /**
     * Extracts the session cookie value from a {@code Set-Cookie} response header.
     */
    public Optional<String> extractSessionCookieFromResponse(BffResponse response) {
        String setCookie = response.header("Set-Cookie");
        if (setCookie == null) {
            return Optional.empty();
        }
        String prefix = sessionCookieName() + "=";
        if (!setCookie.startsWith(prefix)) {
            return Optional.empty();
        }
        int semi = setCookie.indexOf(';');
        String value = semi >= 0 ? setCookie.substring(prefix.length(), semi) : setCookie.substring(prefix.length());
        return value.isEmpty() ? Optional.empty() : Optional.of(value);
    }

    @Override
    public void close() {
        if (httpServer != null) {
            httpServer.stop(0);
            httpServer = null;
        }
    }

    private String normalizePath(String rawPath) {
        if (rawPath == null || rawPath.isBlank()) {
            return ROOT_PATH;
        }
        String path = rawPath;
        if (!contextPath.isEmpty() && path.startsWith(contextPath)) {
            path = path.substring(contextPath.length());
        }
        return path.isEmpty() ? ROOT_PATH : path;
    }

    private static String extractContextPath(String url) {
        URI uri = URI.create(url);
        String path = uri.getPath();
        if (path == null || path.isEmpty() || "/".equals(path)) {
            return "";
        }
        return stripTrailingSlash(path);
    }

    private static String stripTrailingSlash(String value) {
        return value.endsWith("/") && value.length() > 1 ? value.substring(0, value.length() - 1) : value;
    }

    private static String randomUrlSafeToken(int byteCount) {
        byte[] bytes = new byte[byteCount];
        RANDOM.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    private static String urlEncode(String value) {
        return URLEncoder.encode(value, StandardCharsets.UTF_8);
    }

    public static Map<String, String> parseQuery(String rawQuery) {
        if (rawQuery == null || rawQuery.isBlank()) {
            return Map.of();
        }
        String query = rawQuery.startsWith("?") ? rawQuery.substring(1) : rawQuery;
        Map<String, String> params = new LinkedHashMap<>();
        for (String pair : query.split("&")) {
            if (pair.isEmpty()) {
                continue;
            }
            int eq = pair.indexOf('=');
            if (eq >= 0) {
                String key = URLDecoder.decode(pair.substring(0, eq), StandardCharsets.UTF_8);
                String val = URLDecoder.decode(pair.substring(eq + 1), StandardCharsets.UTF_8);
                params.put(key, val);
            } else {
                params.put(URLDecoder.decode(pair, StandardCharsets.UTF_8), "");
            }
        }
        return params;
    }

    private static String nullToEmpty(String value) {
        return value == null ? "" : value;
    }

    private static String sanitizeJson(String value) {
        return value == null ? "" : value.replace("\\", "\\\\").replace("\"", "'");
    }

    /**
     * Pluggable server-side OAuth 2.0 authorization-code exchange strategy.
     */
    @FunctionalInterface
    public interface TokenExchanger {
        AccessTokenResponse exchangeCode(CodeExchangeRequest request) throws IOException;
    }

    public record CodeExchangeRequest(
            String clientId,
            String clientSecret,
            String code,
            String redirectUri,
            String codeVerifier) {
    }

    public record PendingAuthRequest(
            String state,
            String nonce,
            String codeVerifier,
            String codeChallenge,
            String requiredAcr,
            Integer maxAgeSeconds,
            String authorizationUrl,
            long createdAtEpochSeconds) {
    }

    /**
     * Server-side BFF session holding tokens strictly on the server (never serialized to the browser).
     */
    public record BffSession(
            String sessionId,
            String subject,
            String username,
            String employeeId,
            String ssoSessionId,
            String acr,
            String accessToken,
            String refreshToken,
            String idToken,
            long authenticatedAtEpochSeconds) {
    }

    public record BffRequest(
            String method,
            String path,
            String query,
            Map<String, String> headers,
            String body) {

        public static BffRequest get(String path, String query, String cookieHeader) {
            Map<String, String> headers = cookieHeader == null || cookieHeader.isBlank()
                    ? Map.of()
                    : Map.of("Cookie", cookieHeader);
            return new BffRequest("GET", path, query, headers, "");
        }

        public static BffRequest postForm(String path, String formBody, String cookieHeader) {
            Map<String, String> headers = new LinkedHashMap<>();
            headers.put("Content-Type", "application/x-www-form-urlencoded");
            if (cookieHeader != null && !cookieHeader.isBlank()) {
                headers.put("Cookie", cookieHeader);
            }
            return new BffRequest("POST", path, null, Map.copyOf(headers), formBody == null ? "" : formBody);
        }

        public String header(String name) {
            if (headers == null) {
                return null;
            }
            for (Map.Entry<String, String> entry : headers.entrySet()) {
                if (entry.getKey().equalsIgnoreCase(name)) {
                    return entry.getValue();
                }
            }
            return null;
        }
    }

    public record BffResponse(
            int status,
            Map<String, String> headers,
            String body) {

        public static BffResponse ok(String jsonBody, Map<String, String> extraHeaders) {
            Map<String, String> merged = new LinkedHashMap<>();
            merged.put("Content-Type", "application/json");
            merged.put("Cache-Control", "no-store");
            if (extraHeaders != null) {
                merged.putAll(extraHeaders);
            }
            return new BffResponse(200, Map.copyOf(merged), jsonBody);
        }

        public static BffResponse redirect(String location, Map<String, String> extraHeaders) {
            Map<String, String> merged = new LinkedHashMap<>();
            merged.put("Location", location);
            merged.put("Cache-Control", "no-store");
            if (extraHeaders != null) {
                merged.putAll(extraHeaders);
            }
            return new BffResponse(302, Map.copyOf(merged), "");
        }

        public String header(String name) {
            if (headers == null) {
                return null;
            }
            for (Map.Entry<String, String> entry : headers.entrySet()) {
                if (entry.getKey().equalsIgnoreCase(name)) {
                    return entry.getValue();
                }
            }
            return null;
        }
    }

    private static final class HttpTokenExchanger implements TokenExchanger {

        private final URI tokenUri;
        private final HttpClient httpClient;

        private HttpTokenExchanger(URI tokenUri, HttpClient httpClient) {
            this.tokenUri = Objects.requireNonNull(tokenUri, "tokenUri");
            this.httpClient = Objects.requireNonNull(httpClient, "httpClient");
        }

        @Override
        public AccessTokenResponse exchangeCode(CodeExchangeRequest req) throws IOException {
            String form = "grant_type=authorization_code"
                    + "&client_id=" + urlEncode(req.clientId())
                    + "&client_secret=" + urlEncode(req.clientSecret())
                    + "&code=" + urlEncode(req.code())
                    + "&redirect_uri=" + urlEncode(req.redirectUri())
                    + "&code_verifier=" + urlEncode(req.codeVerifier());
            HttpRequest httpRequest = HttpRequest.newBuilder(tokenUri)
                    .header("Content-Type", "application/x-www-form-urlencoded")
                    .POST(HttpRequest.BodyPublishers.ofString(form))
                    .build();
            try {
                HttpResponse<String> response = httpClient.send(httpRequest, HttpResponse.BodyHandlers.ofString());
                if (response.statusCode() != 200) {
                    throw new IOException("Token endpoint returned HTTP " + response.statusCode() + ": " + response.body());
                }
                return JsonSerialization.readValue(response.body(), AccessTokenResponse.class);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                throw new IOException("Interrupted during token exchange", e);
            }
        }
    }
}
