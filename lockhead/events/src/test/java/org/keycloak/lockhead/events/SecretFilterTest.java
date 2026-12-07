package org.keycloak.lockhead.events;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.keycloak.events.Event;
import org.keycloak.events.EventType;
import org.keycloak.events.admin.AdminEvent;
import org.keycloak.events.admin.AuthDetails;
import org.keycloak.events.admin.OperationType;
import org.keycloak.lockhead.events.jpa.AuthEventEntity;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** FR-SSO-12.02, SEC-SSO-08: no secret value reaches LOCKHEAD_AUTH_EVENT. */
class SecretFilterTest {

    private static final String JWT = "eyJhbGciOiJSUzI1NiJ9.eyJzdWIiOiJ1c2VyIn0.c2lnbmF0dXJlLXZhbHVl";

    /** Secret values that must never be stored, under the keys a careless caller might use. */
    private static final Map<String, String> SECRETS = Map.ofEntries(
            Map.entry("password", "S3cret-password!"),
            Map.entry("password-new", "N3w-password!"),
            Map.entry("password_confirm", "N3w-password!"),
            Map.entry("otp", "493817"),
            Map.entry("totp", "120934"),
            Map.entry("otp_code", "551203"),
            Map.entry("recovery_codes", "AAAA-BBBB-CCCC"),
            Map.entry("recovery-code", "DDDD-EEEE-FFFF"),
            Map.entry("code", "auth-code-6b1f0a"),
            Map.entry("authorization_code", "auth-code-77aa01"),
            Map.entry("user_code", "WDJB-MJHT"),
            Map.entry("device_code", "device-code-0011"),
            Map.entry("access_token", "opaque-access-token-1"),
            Map.entry("refresh_token", "opaque-refresh-token-2"),
            Map.entry("id_token", "opaque-id-token-3"),
            Map.entry("token", "opaque-token-4"),
            Map.entry("client_secret", "client-secret-5"),
            Map.entry("credential_value", "credential-value-6"),
            Map.entry("client_assertion", "assertion-value-7"));

    /** Keycloak detail keys that are identifiers or metadata, not secrets. */
    private static final Map<String, String> KEPT = Map.of(
            "auth_method", "openid-connect",
            "redirect_uri", "https://app.example/cb",
            "code_id", "3a1f6c1e-0000-4000-8000-000000000001",
            "token_id", "onrtac:5b6c",
            "refresh_token_id", "4b8c",
            "refresh_token_type", "Refresh",
            "username", "le.thuha",
            "credential_type", "password",
            "grant_type", "password");

    @Test
    void dropsSecretKeysAndKeepsIdentifiers() {
        Map<String, String> details = new LinkedHashMap<>(SECRETS);
        details.putAll(KEPT);
        Map<String, String> filtered = SecretFilter.filter(details);
        assertEquals(KEPT, filtered);
    }

    @Test
    void redactsSecretsInsideValues() {
        Map<String, String> filtered = SecretFilter.filter(Map.of(
                "redirect_uri", "https://app.example/cb?state=abc&code=auth-code-6b1f0a&session_state=x",
                "reason", "header was Bearer " + JWT,
                "fragment", "https://app.example/cb#access_token=opaque-access-token-1&token_type=Bearer"));
        assertEquals("https://app.example/cb?state=abc&code=[redacted]&session_state=x", filtered.get("redirect_uri"));
        assertEquals("header was Bearer [redacted]", filtered.get("reason"));
        assertEquals("https://app.example/cb#access_token=[redacted]&token_type=Bearer", filtered.get("fragment"));
    }

    @Test
    void storedUserAndAdminEventsContainNoSecretValues() {
        AuthEventMapper mapper = new AuthEventMapper(GeoIpLookup.disabled());

        Event event = new Event();
        event.setId("e1");
        event.setTime(1L);
        event.setType(EventType.UPDATE_PASSWORD);
        event.setRealmId("realm");
        event.setUserId("user");
        event.setClientId("account-console");
        event.setIpAddress("203.0.113.7");
        Map<String, String> details = new LinkedHashMap<>(SECRETS);
        details.put("redirect_uri", "https://app.example/cb?code=auth-code-6b1f0a&id_token=" + JWT);
        details.put("note", JWT);
        event.setDetails(details);

        AdminEvent admin = new AdminEvent();
        admin.setId("a1");
        admin.setTime(2L);
        admin.setRealmId("realm");
        admin.setOperationType(OperationType.ACTION);
        admin.setResourceTypeAsString("USER");
        admin.setResourcePath("users/user/reset-password");
        admin.setRepresentation("{\"type\":\"password\",\"value\":\"S3cret-password!\"}");
        AuthDetails auth = new AuthDetails();
        auth.setRealmId("realm");
        auth.setUserId("admin");
        auth.setIpAddress("203.0.113.8");
        admin.setAuthDetails(auth);
        admin.setDetails(new LinkedHashMap<>(SECRETS));

        for (AuthEventEntity stored : List.of(
                mapper.fromUserEvent(event, new AuthEventMapper.RequestInfo("Mozilla/5.0", "device-cookie-secret")),
                mapper.fromAdminEvent(admin, AuthEventMapper.RequestInfo.NONE))) {
            String row = String.join("|", String.valueOf(stored.getDetailsJson()), stored.getType(),
                    String.valueOf(stored.getUserAgent()), String.valueOf(stored.getDeviceFingerprint()),
                    String.valueOf(stored.getError()));
            for (String secret : SECRETS.values()) {
                assertFalse(row.contains(secret), () -> "stored row contains " + secret + ": " + row);
            }
            assertFalse(row.contains(JWT), row);
            assertFalse(row.contains("device-cookie-secret"), row);
        }
    }

    @Test
    void userEventKeepsIpUserAgentClientAndResult() {
        AuthEventMapper mapper = new AuthEventMapper(GeoIpLookup.disabled());
        Event event = new Event();
        event.setId("e2");
        event.setTime(3L);
        event.setType(EventType.LOGIN_ERROR);
        event.setRealmId("realm");
        event.setClientId("portal");
        event.setIpAddress("203.0.113.9");
        event.setError("invalid_user_credentials");
        AuthEventEntity stored = mapper.fromUserEvent(event, new AuthEventMapper.RequestInfo("Mozilla/5.0", null));
        assertEquals("USER", stored.getCategory());
        assertEquals("LOGIN_ERROR", stored.getType());
        assertEquals("FAILURE", stored.getResult());
        assertEquals("invalid_user_credentials", stored.getError());
        assertEquals("portal", stored.getClientId());
        assertEquals("203.0.113.9", stored.getIpAddress());
        assertEquals("Mozilla/5.0", stored.getUserAgent());
        assertEquals(64, stored.getDeviceFingerprint().length());
        assertEquals("none", stored.getRisk());
        assertNull(stored.getDetailsJson());
        assertTrue(AuthEventMapper.fingerprint("a", "b").equals(AuthEventMapper.fingerprint("a", "b")));
        assertFalse(AuthEventMapper.fingerprint("a", "b").equals(AuthEventMapper.fingerprint("a", "c")));
    }
}
