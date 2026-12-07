package org.keycloak.lockhead.events.admin;

import java.io.IOException;
import java.util.Map;

import org.keycloak.lockhead.events.jpa.AuthEventEntity;
import org.keycloak.util.JsonSerialization;

/**
 * JSON form of a {@code LOCKHEAD_AUTH_EVENT} row. {@code error} is null for callers that may not see failure
 * reasons (MH-33: only admins see detailed failure reasons).
 */
public record AuthEventRepresentation(String id, long time, String category, String type, String result,
        String error, String userId, String clientId, String sessionId, String ipAddress, String geoCountry,
        String geoCity, String userAgent, String deviceFingerprint, String risk, Map<String, String> details) {

    public static AuthEventRepresentation of(AuthEventEntity e, boolean showError) {
        return new AuthEventRepresentation(e.getId(), e.getTime(), e.getCategory(), e.getType(), e.getResult(),
                showError ? e.getError() : null, e.getUserId(), e.getClientId(), e.getSessionId(), e.getIpAddress(),
                e.getGeoCountry(), e.getGeoCity(), e.getUserAgent(), e.getDeviceFingerprint(), e.getRisk(),
                details(e.getDetailsJson()));
    }

    @SuppressWarnings("unchecked")
    private static Map<String, String> details(String json) {
        if (json == null || json.isBlank()) {
            return Map.of();
        }
        try {
            return JsonSerialization.readValue(json, Map.class);
        } catch (IOException e) {
            return Map.of();
        }
    }
}
