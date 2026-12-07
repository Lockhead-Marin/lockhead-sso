package org.keycloak.lockhead.events;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.Map;

import org.keycloak.events.Event;
import org.keycloak.events.admin.AdminEvent;
import org.keycloak.events.admin.AuthDetails;
import org.keycloak.lockhead.events.jpa.AuthEventEntity;
import org.keycloak.util.JsonSerialization;

/**
 * Turns Keycloak user and admin events into {@link AuthEventEntity} rows: secrets filtered, location added.
 * Admin event representations are never stored, only resource type and path.
 */
public class AuthEventMapper {

    static final int USER_AGENT_LENGTH = 512;
    static final int SHORT_LENGTH = 255;

    private final GeoIpLookup geoIp;

    public AuthEventMapper(GeoIpLookup geoIp) {
        this.geoIp = geoIp;
    }

    /** What the HTTP request adds to an event; both values may be null. */
    public record RequestInfo(String userAgent, String deviceCookie) {
        public static final RequestInfo NONE = new RequestInfo(null, null);
    }

    public AuthEventEntity fromUserEvent(Event event, RequestInfo request) {
        AuthEventEntity entity = base(event.getId(), event.getRealmId(), event.getTime(), event.getIpAddress(), request);
        entity.setCategory(AuthEventEntity.CATEGORY_USER);
        entity.setType(event.getType().name());
        entity.setUserId(truncate(event.getUserId(), SHORT_LENGTH));
        entity.setClientId(truncate(event.getClientId(), SHORT_LENGTH));
        entity.setSessionId(truncate(event.getSessionId(), SHORT_LENGTH));
        result(entity, event.getError());
        entity.setDetailsJson(json(SecretFilter.filter(event.getDetails())));
        return entity;
    }

    public AuthEventEntity fromAdminEvent(AdminEvent event, RequestInfo request) {
        AuthDetails auth = event.getAuthDetails();
        AuthEventEntity entity = base(event.getId(), event.getRealmId(), event.getTime(),
                auth == null ? null : auth.getIpAddress(), request);
        entity.setCategory(AuthEventEntity.CATEGORY_ADMIN);
        entity.setType("ADMIN_" + event.getOperationType().name());
        if (auth != null) {
            entity.setUserId(truncate(auth.getUserId(), SHORT_LENGTH));
            entity.setClientId(truncate(auth.getClientId(), SHORT_LENGTH));
        }
        result(entity, event.getError());
        Map<String, String> details = new LinkedHashMap<>();
        if (event.getResourceTypeAsString() != null) {
            details.put("resource_type", event.getResourceTypeAsString());
        }
        if (event.getResourcePath() != null) {
            details.put("resource_path", event.getResourcePath());
        }
        if (auth != null && auth.getRealmId() != null && !auth.getRealmId().equals(event.getRealmId())) {
            details.put("auth_realm_id", auth.getRealmId());
        }
        details.putAll(SecretFilter.filter(event.getDetails()));
        entity.setDetailsJson(json(SecretFilter.filter(details)));
        return entity;
    }

    private AuthEventEntity base(String id, String realmId, long time, String ip, RequestInfo request) {
        AuthEventEntity entity = new AuthEventEntity();
        entity.setId(id);
        entity.setRealmId(realmId);
        entity.setTime(time);
        entity.setIpAddress(truncate(ip, SHORT_LENGTH));
        GeoIpLookup.Location location = geoIp.lookup(ip);
        entity.setGeoCountry(location.country());
        entity.setGeoCity(truncate(location.city(), SHORT_LENGTH));
        RequestInfo info = request == null ? RequestInfo.NONE : request;
        entity.setUserAgent(truncate(info.userAgent(), USER_AGENT_LENGTH));
        entity.setDeviceFingerprint(fingerprint(info.userAgent(), info.deviceCookie()));
        entity.setRisk(AuthEventEntity.RISK_NONE);
        return entity;
    }

    private static void result(AuthEventEntity entity, String error) {
        entity.setResult(error == null ? AuthEventEntity.RESULT_SUCCESS : AuthEventEntity.RESULT_FAILURE);
        entity.setError(truncate(error, SHORT_LENGTH));
    }

    /**
     * SHA-256 (hex) of the user agent and the device cookie; null when neither is known.
     * The cookie value itself is never stored.
     */
    public static String fingerprint(String userAgent, String deviceCookie) {
        if (userAgent == null && deviceCookie == null) {
            return null;
        }
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            digest.update(nullToEmpty(userAgent).getBytes(StandardCharsets.UTF_8));
            digest.update((byte) 0);
            digest.update(nullToEmpty(deviceCookie).getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest.digest());
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    private static String nullToEmpty(String value) {
        return value == null ? "" : value;
    }

    static String truncate(String value, int length) {
        return value == null || value.length() <= length ? value : value.substring(0, length);
    }

    private static String json(Map<String, String> details) {
        if (details.isEmpty()) {
            return null;
        }
        try {
            return JsonSerialization.writeValueAsString(details);
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }
}
