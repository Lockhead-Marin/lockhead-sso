package org.keycloak.lockhead.tests;

import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.TimeUnit;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.keycloak.events.EventType;
import org.keycloak.lockhead.tests.SampleBffApp.BffSession;
import org.keycloak.protocol.oidc.OIDCConfigAttributes;
import org.keycloak.representations.LogoutToken;
import org.keycloak.representations.idm.ClientRepresentation;
import org.keycloak.representations.idm.EventRepresentation;
import org.keycloak.testframework.annotations.InjectRealm;
import org.keycloak.testframework.annotations.KeycloakIntegrationTest;
import org.keycloak.testframework.realm.ManagedRealm;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.is;
import static org.hamcrest.Matchers.notNullValue;
import static org.hamcrest.Matchers.startsWith;

/**
 * Proves TC-SSO-04 (SRS 12.2, LH-012): after logging into sample BFF app 1 ({@code app-portal}) with
 * password plus TOTP, opening sample app 2 ({@code app-docs}) needs no new login (same SSO cookie, same
 * {@code sid}), and a logout in app 1 delivers a verified back-channel logout token to both apps.
 *
 * <p>The "browser" is a plain {@link HttpClient} with a shared cookie jar ({@link LenientCookieJar}), so no WebDriver is required.
 */
@KeycloakIntegrationTest
public class TC_SSO_04_SsoAndBackchannelLogoutTest {

    private static final String STAFF_USERNAME = "staff.001";
    private static final String STAFF_PASSWORD = SyntheticDirectoryGenerator.DEFAULT_PASSWORD;
    private static final long BACKCHANNEL_TIMEOUT_SECONDS = 20;

    @InjectRealm(config = LockheadRealmConfig.class)
    ManagedRealm realm;

    private String issuer;
    private LenientCookieJar cookieJar;
    private HttpClient browser;
    private SampleBffApp portalApp;
    private SampleBffApp docsApp;

    @BeforeEach
    public void startSampleApps() throws IOException {
        issuer = realm.getBaseUrl();
        cookieJar = new LenientCookieJar();
        browser = HttpClient.newBuilder()
                .followRedirects(HttpClient.Redirect.NEVER)
                .cookieHandler(cookieJar)
                .build();

        HttpClient serverSideClient = HttpClient.newHttpClient();
        portalApp = SampleBffApp.createPortalApp(
                        issuer,
                        SampleBffApp.httpTokenExchanger(issuer, serverSideClient),
                        JwksCacheVerifier.forJwksUri(
                                URI.create(issuer + "/protocol/openid-connect/certs"),
                                serverSideClient,
                                Clock.systemUTC()),
                        Clock.systemUTC())
                .startHttpServer();
        docsApp = SampleBffApp.createDocsApp(
                        issuer,
                        SampleBffApp.httpTokenExchanger(issuer, serverSideClient),
                        JwksCacheVerifier.forJwksUri(
                                URI.create(issuer + "/protocol/openid-connect/certs"),
                                serverSideClient,
                                Clock.systemUTC()),
                        Clock.systemUTC())
                .startHttpServer();

        rewireClientUrisToEphemeralPorts(portalApp);
        rewireClientUrisToEphemeralPorts(docsApp);
    }

    @AfterEach
    public void stopSampleApps() {
        if (portalApp != null) {
            portalApp.close();
        }
        if (docsApp != null) {
            docsApp.close();
        }
    }

    @Test
    public void secondSampleAppNeedsNoNewLoginAndLogoutReachesBothApps() throws Exception {
        String portalCookie = loginWithPasswordAndTotp(portalApp);

        // TC-SSO-04: opening app 2 reuses the Keycloak SSO cookie, no credentials are entered again
        SampleBffApp.PendingAuthRequest docsRequest = docsApp.beginAuthorization(null, null);
        HttpResponse<String> ssoRedirect = get(docsRequest.authorizationUrl());
        assertThat("app 2 must be authorized purely from the existing SSO session",
                ssoRedirect.statusCode(), is(302));
        assertThat("no login form may be shown for app 2",
                locationOf(ssoRedirect), startsWith(docsApp.callbackUri() + "?"));
        Map<String, String> codeParams = SampleBffApp.parseQuery(locationOf(ssoRedirect)
                .substring(locationOf(ssoRedirect).indexOf('?') + 1));
        assertThat(codeParams.get("state"), is(docsRequest.state()));
        assertThat(codeParams.get("code"), notNullValue());

        HttpResponse<String> docsCallback = get(locationOf(ssoRedirect));
        assertThat(docsCallback.statusCode(), is(200));
        assertThat(docsCallback.body(), containsString("\"authenticated\":true"));
        assertThat(docsCallback.body(), containsString("\"client\":\"app-docs\""));
        String docsCookie = extractSessionCookie(docsApp, docsCallback);

        // both BFF sessions belong to the same user and the same Keycloak SSO session
        BffSession portalSession = activeSession(portalApp, portalCookie);
        BffSession docsSession = activeSession(docsApp, docsCookie);
        assertThat(docsSession.subject(), is(portalSession.subject()));
        assertThat(docsSession.ssoSessionId(), is(portalSession.ssoSessionId()));
        assertThat(portalSession.acr(), notNullValue());
        assertThat(portalSession.employeeId(), is("EMP-0001"));

        // LOGIN events are recorded for both clients (FR-SSO-12.01)
        List<EventRepresentation> events = LockheadEventAssertions.findUserEvents(realm, STAFF_USERNAME, EventType.LOGIN);
        LockheadEventAssertions.assertEventRecorded(events, EventType.LOGIN, portalApp.clientId());
        LockheadEventAssertions.assertEventRecorded(events, EventType.LOGIN, docsApp.clientId());

        // logout at app 1 ends the whole SSO session through Keycloak
        HttpResponse<String> logoutRedirect = get(portalApp.logoutUri());
        assertThat(logoutRedirect.statusCode(), is(302));
        assertThat(locationOf(logoutRedirect), startsWith(issuer + "/protocol/openid-connect/logout"));

        HttpResponse<String> loggedOut = get(locationOf(logoutRedirect));
        assertThat("Keycloak must redirect back to the registered post-logout page",
                loggedOut.statusCode(), is(302));
        assertThat(locationOf(loggedOut), startsWith(portalApp.loggedOutUri()));

        // both sample apps receive and verify a back-channel logout token for the shared sid
        LogoutToken portalLogout = portalApp.pollLogoutToken(BACKCHANNEL_TIMEOUT_SECONDS, TimeUnit.SECONDS);
        LogoutToken docsLogout = docsApp.pollLogoutToken(BACKCHANNEL_TIMEOUT_SECONDS, TimeUnit.SECONDS);
        assertThat("app 1 must record the back-channel logout", portalLogout, notNullValue());
        assertThat("app 2 must record the back-channel logout (TC-SSO-04)", docsLogout, notNullValue());
        assertThat(portalLogout.getSid(), is(portalSession.ssoSessionId()));
        assertThat(docsLogout.getSid(), is(portalSession.ssoSessionId()));
        assertThat("logout tokens are single-use per app", portalApp.recordedLogoutTokens().size(), is(1));
        assertThat(docsApp.recordedLogoutTokens().size(), is(1));

        assertThat("app 1 has no server-side session left", portalApp.activeSessionCount(), is(0));
        assertThat("app 2 has no server-side session left", docsApp.activeSessionCount(), is(0));

        // after full logout, app 2 sends the browser back to login rather than issuing a session
        SampleBffApp.PendingAuthRequest afterLogout = docsApp.beginAuthorization(null, null);
        HttpResponse<String> loginAgain = get(afterLogout.authorizationUrl());
        assertThat("the SSO session is gone, so Keycloak asks for credentials again",
                loginAgain.statusCode(), is(200));
        assertThat(loginAgain.body(), containsString("kc-form-login"));
    }

    //
    // browser helpers (plain JDK HTTP client, shared cookie store)
    //

    /**
     * Drives the authorization-code login for one BFF app: password first, then the TOTP form.
     *
     * @return the {@code Cookie} header of the created BFF session.
     */
    private String loginWithPasswordAndTotp(SampleBffApp app) throws Exception {
        SampleBffApp.PendingAuthRequest request = app.beginAuthorization(null, null);

        HttpResponse<String> loginPage = get(request.authorizationUrl());
        assertThat("Keycloak must render the login page", loginPage.statusCode(), is(200));
        String loginAction = extractFormAction(loginPage.body(), "kc-form-login");

        String callbackUrl;
        HttpResponse<String> passwordResponse = postForm(loginAction, Map.of(
                "username", STAFF_USERNAME,
                "password", STAFF_PASSWORD,
                "credentialId", ""));
        if (passwordResponse.statusCode() == 302) {
            callbackUrl = locationOf(passwordResponse);
        } else {
            assertThat("the TOTP form must follow the password (staff.001 has an OTP credential)",
                    passwordResponse.body(), containsString("kc-otp-login-form"));
            String otpAction = extractFormAction(passwordResponse.body(), "kc-otp-login-form");
            HttpResponse<String> otpResponse = postForm(otpAction, Map.of(
                    "otp", LockheadTestUsers.generateTotp(STAFF_USERNAME),
                    "selectedCredentialId", ""));
            assertThat("TOTP must be accepted", otpResponse.statusCode(), is(302));
            callbackUrl = locationOf(otpResponse);
        }
        assertThat(callbackUrl, startsWith(app.callbackUri() + "?"));

        HttpResponse<String> callback = get(callbackUrl);
        assertThat("the BFF must complete the code exchange and authenticate the user",
                callback.statusCode(), is(200));
        assertThat(callback.body(), containsString("\"authenticated\":true"));
        assertThat(callback.body(), containsString("\"client\":\"" + app.clientId() + "\""));

        String cookieValue = extractSessionCookie(app, callback);
        return app.sessionCookieName() + "=" + cookieValue;
    }

    private String locationOf(HttpResponse<String> response) {
        return response.headers().firstValue("Location").orElse(null);
    }

    /**
     * Minimal cookie jar for the simulated browser: host-only cookies matched by exact host and path prefix,
     * honouring {@code Max-Age} for expiry and deletion.
     *
     * <p>{@link java.net.CookieManager} is not used because its RFC 2965 handling of Keycloak's {@code Version=1}
     * cookies stores a bogus {@code localhost.local} domain and then refuses to send them back.
     */
    private static final class LenientCookieJar extends java.net.CookieHandler {

        private final List<StoredCookie> store = new java.util.ArrayList<>();

        @Override
        public synchronized Map<String, List<String>> get(URI uri, Map<String, List<String>> requestHeaders) {
            String host = uri.getHost();
            String path = uri.getPath() == null || uri.getPath().isEmpty() ? "/" : uri.getPath();
            long now = System.currentTimeMillis();
            store.removeIf(cookie -> cookie.expiresAt > 0 && cookie.expiresAt <= now);

            StringBuilder header = new StringBuilder();
            for (StoredCookie cookie : store) {
                if (!cookie.host.equals(host) || !path.startsWith(cookie.path)) {
                    continue;
                }
                if (header.length() > 0) {
                    header.append("; ");
                }
                header.append(cookie.name).append('=').append(cookie.value);
            }
            if (header.length() == 0) {
                return Map.of();
            }
            return Map.of("Cookie", List.of(header.toString()));
        }

        @Override
        public synchronized void put(URI uri, Map<String, List<String>> responseHeaders) {
            for (Map.Entry<String, List<String>> entry : responseHeaders.entrySet()) {
                if (!entry.getKey().equalsIgnoreCase("set-cookie") || entry.getValue() == null) {
                    continue;
                }
                for (String rawCookie : entry.getValue()) {
                    store(rawCookie, uri);
                }
            }
        }

        private void store(String rawCookie, URI uri) {
            String host = uri.getHost();
            String defaultPath = uri.getPath() == null || uri.getPath().isEmpty()
                    ? "/"
                    : uri.getPath().replaceAll("/[^/]*$", "");
            String[] parts = rawCookie.split(";");
            String[] nameValue = parts[0].split("=", 2);
            if (nameValue.length != 2) {
                return;
            }
            String name = nameValue[0].trim();
            String value = nameValue[1].trim();
            String path = defaultPath.isEmpty() ? "/" : defaultPath;
            long maxAgeSeconds = -1;
            for (int i = 1; i < parts.length; i++) {
                String[] attribute = parts[i].split("=", 2);
                String attributeName = attribute[0].trim().toLowerCase(java.util.Locale.ROOT);
                if (attributeName.equals("path") && attribute.length == 2 && !attribute[1].trim().isEmpty()) {
                    path = attribute[1].trim();
                } else if (attributeName.equals("max-age") && attribute.length == 2) {
                    maxAgeSeconds = Long.parseLong(attribute[1].trim());
                }
            }
            if (maxAgeSeconds == 0) {
                store.removeIf(cookie -> cookie.host.equals(host) && cookie.name.equals(name));
                return;
            }
            long expiresAt = maxAgeSeconds > 0 ? System.currentTimeMillis() + maxAgeSeconds * 1000 : 0;
            final String cookieHost = host;
            final String cookieName = name;
            final String cookiePath = path;
            store.removeIf(cookie -> cookie.host.equals(cookieHost) && cookie.name.equals(cookieName)
                    && cookie.path.equals(cookiePath));
            store.add(new StoredCookie(host, name, value, path, expiresAt));
        }

        private record StoredCookie(String host, String name, String value, String path, long expiresAt) {
        }
    }

    private HttpResponse<String> get(String url) throws IOException, InterruptedException {
        HttpRequest request = HttpRequest.newBuilder(URI.create(url)).GET().build();
        return browser.send(request, HttpResponse.BodyHandlers.ofString());
    }

    private HttpResponse<String> postForm(String url, Map<String, String> form) throws IOException, InterruptedException {
        StringBuilder body = new StringBuilder();
        for (Map.Entry<String, String> entry : form.entrySet()) {
            if (body.length() > 0) {
                body.append('&');
            }
            body.append(URLEncoder.encode(entry.getKey(), StandardCharsets.UTF_8))
                    .append('=')
                    .append(URLEncoder.encode(entry.getValue(), StandardCharsets.UTF_8));
        }
        HttpRequest request = HttpRequest.newBuilder(URI.create(url))
                .header("Content-Type", "application/x-www-form-urlencoded")
                .POST(HttpRequest.BodyPublishers.ofString(body.toString()))
                .build();
        return browser.send(request, HttpResponse.BodyHandlers.ofString());
    }

    private String extractFormAction(String html, String formId) {
        Pattern pattern = Pattern.compile("<form[^>]*id=\"" + formId + "\"[^>]*action=\"([^\"]+)\"");
        Matcher matcher = pattern.matcher(html);
        if (!matcher.find()) {
            pattern = Pattern.compile("<form[^>]*action=\"([^\"]+)\"[^>]*id=\"" + formId + "\"");
            matcher = pattern.matcher(html);
            if (!matcher.find()) {
                throw new IllegalStateException("Form " + formId + " not found on page: "
                        + html.substring(0, Math.min(html.length(), 500)));
            }
        }
        return matcher.group(1).replace("&amp;", "&");
    }

    private String extractSessionCookie(SampleBffApp app, HttpResponse<String> callback) {
        Optional<Map.Entry<String, List<String>>> setCookieHeader = callback.headers().map().entrySet().stream()
                .filter(e -> e.getKey().equalsIgnoreCase("set-cookie"))
                .findFirst();
        if (setCookieHeader.isPresent()) {
            for (String setCookie : setCookieHeader.get().getValue()) {
                if (setCookie.startsWith(app.sessionCookieName() + "=")) {
                    return setCookie.substring(app.sessionCookieName().length() + 1, setCookie.indexOf(';'));
                }
            }
        }
        throw new AssertionError("No session cookie in callback response");
    }

    private BffSession activeSession(SampleBffApp app, String cookieHeader) {
        return app.getSession(cookieHeader.replace(app.sessionCookieName() + "=", ""))
                .orElseThrow(() -> new AssertionError("No active session for " + app.clientId()));
    }

    //
    // realm wiring
    //

    /**
     * Re-points the sample client's redirect, post-logout, and back-channel logout URIs at the
     * ephemeral port of the embedded BFF HTTP server (client policy keeps requiring exact URIs).
     */
    private void rewireClientUrisToEphemeralPorts(SampleBffApp app) {
        String base = app.baseUrl();
        String clientUuid = realm.admin().clients().findByClientId(app.clientId()).stream()
                .findFirst()
                .orElseThrow(() -> new IllegalStateException("Client not found: " + app.clientId()))
                .getId();
        ClientRepresentation rep = realm.admin().clients().get(clientUuid).toRepresentation();

        rep.setRedirectUris(List.of(base + SampleBffApp.CALLBACK_PATH));
        rep.setWebOrigins(List.of(base));
        Map<String, String> attributes = new HashMap<>(rep.getAttributes() == null ? Map.of() : rep.getAttributes());
        attributes.put(OIDCConfigAttributes.POST_LOGOUT_REDIRECT_URIS, base + SampleBffApp.LOGGED_OUT_PATH);
        attributes.put(OIDCConfigAttributes.BACKCHANNEL_LOGOUT_URL, base + SampleBffApp.BACKCHANNEL_LOGOUT_PATH);
        rep.setAttributes(attributes);

        realm.admin().clients().get(clientUuid).update(rep);
    }
}
