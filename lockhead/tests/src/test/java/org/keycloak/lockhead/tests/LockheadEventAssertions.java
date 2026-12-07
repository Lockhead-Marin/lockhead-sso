package org.keycloak.lockhead.tests;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

import org.keycloak.events.EventType;
import org.keycloak.representations.idm.AdminEventRepresentation;
import org.keycloak.representations.idm.EventRepresentation;
import org.keycloak.testframework.realm.ManagedRealm;

import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.empty;
import static org.hamcrest.Matchers.is;
import static org.hamcrest.Matchers.not;

/**
 * Reusable helpers for inspecting Keycloak user events, admin events, and {@code LOCKHEAD_AUTH_EVENT} records
 * in Lockhead integration tests (LH-012, FR-SSO-12.01, FR-SSO-12.02).
 */
public final class LockheadEventAssertions {

    /** Detail keys that must never be persisted in event logs (FR-SSO-12.02, SEC-SSO-08). */
    public static final Set<String> FORBIDDEN_DETAIL_KEYS = Set.of(
            "password",
            "new_password",
            "password-confirm",
            "otp",
            "totp",
            "access_token",
            "refresh_token",
            "id_token",
            "client_secret",
            "secret",
            "recovery_code",
            "recovery_codes");

    private LockheadEventAssertions() {
    }

    /**
     * Queries user events for a specific username and event type from a {@link ManagedRealm}.
     */
    public static List<EventRepresentation> findUserEvents(ManagedRealm realm, String username, EventType... types) {
        Objects.requireNonNull(realm, "realm");
        Objects.requireNonNull(username, "username");
        var users = realm.admin().users().search(username, true);
        if (users.isEmpty()) {
            return List.of();
        }
        String userId = users.get(0).getId();
        List<String> typeNames = types == null || types.length == 0
                ? null
                : List.of(types).stream().map(EventType::name).toList();
        return realm.admin().getEvents(typeNames, null, userId, null, null, null, null, null);
    }

    /**
     * Filters a collection of {@link EventRepresentation}s by event type and optional client ID.
     */
    public static List<EventRepresentation> filterEvents(
            Collection<EventRepresentation> events,
            EventType type,
            String clientId) {
        Objects.requireNonNull(events, "events");
        return events.stream()
                .filter(e -> type == null || type.name().equals(e.getType()))
                .filter(e -> clientId == null || clientId.equals(e.getClientId()))
                .toList();
    }

    /**
     * Projects Keycloak {@link EventRepresentation}s into {@link AuthEventRecord} rows matching the
     * {@code LOCKHEAD_AUTH_EVENT} schema in {@code data-model.md}.
     */
    public static List<AuthEventRecord> toAuthEventRecords(Collection<EventRepresentation> events) {
        Objects.requireNonNull(events, "events");
        return events.stream()
                .map(AuthEventRecord::fromUserEvent)
                .toList();
    }

    /**
     * Projects Keycloak {@link AdminEventRepresentation}s into {@link AuthEventRecord} rows matching the
     * {@code LOCKHEAD_AUTH_EVENT} schema in {@code data-model.md}.
     */
    public static List<AuthEventRecord> toAdminAuthEventRecords(Collection<AdminEventRepresentation> adminEvents) {
        Objects.requireNonNull(adminEvents, "adminEvents");
        return adminEvents.stream()
                .map(AuthEventRecord::fromAdminEvent)
                .toList();
    }

    /**
     * Asserts that at least one event of {@code expectedType} exists for {@code clientId}.
     */
    public static EventRepresentation assertEventRecorded(
            Collection<EventRepresentation> events,
            EventType expectedType,
            String clientId) {
        List<EventRepresentation> matches = filterEvents(events, expectedType, clientId);
        assertThat("Expected event " + expectedType + " for client " + clientId, matches, not(empty()));
        return matches.get(matches.size() - 1);
    }

    /**
     * Asserts that no forbidden secret keys or raw secret values appear in any event's details map
     * (FR-SSO-12.02, SEC-SSO-08).
     */
    public static void assertNoSecretsInEvents(
            Collection<EventRepresentation> events,
            Collection<String> knownSecretValues) {
        Objects.requireNonNull(events, "events");
        List<String> secrets = knownSecretValues == null
                ? List.of()
                : knownSecretValues.stream().filter(s -> s != null && !s.isBlank()).toList();

        List<String> violations = new ArrayList<>();
        for (EventRepresentation event : events) {
            Map<String, String> details = event.getDetails();
            if (details == null) {
                continue;
            }
            for (Map.Entry<String, String> entry : details.entrySet()) {
                String keyLower = entry.getKey().toLowerCase(Locale.ROOT);
                String val = entry.getValue() == null ? "" : entry.getValue();
                if (FORBIDDEN_DETAIL_KEYS.contains(keyLower)) {
                    violations.add("Forbidden detail key '" + entry.getKey() + "' in event " + event.getType());
                }
                for (String secret : secrets) {
                    if (val.contains(secret)) {
                        violations.add("Leaked secret value in detail '" + entry.getKey() + "' of event " + event.getType());
                    }
                }
            }
        }
        assertThat("Secret leak detected in recorded events: " + violations, violations, is(empty()));
    }

    /**
     * Normalised representation of a {@code LOCKHEAD_AUTH_EVENT} row (SRS §7.3, {@code data-model.md}).
     */
    public record AuthEventRecord(
            String id,
            long timestamp,
            String kind,
            String userId,
            String clientId,
            String sessionId,
            String ipAddress,
            String result,
            String error,
            Map<String, String> details,
            String risk) {

        public static AuthEventRecord fromUserEvent(EventRepresentation event) {
            Map<String, String> filteredDetails = event.getDetails() == null
                    ? Map.of()
                    : event.getDetails().entrySet().stream()
                            .filter(e -> !FORBIDDEN_DETAIL_KEYS.contains(e.getKey().toLowerCase(Locale.ROOT)))
                            .collect(Collectors.toUnmodifiableMap(Map.Entry::getKey, Map.Entry::getValue));
            String result = event.getError() == null ? "SUCCESS" : "FAILURE";
            String risk = event.getDetails() != null ? event.getDetails().getOrDefault("risk", "none") : "none";
            return new AuthEventRecord(
                    event.getId(),
                    event.getTime(),
                    event.getType(),
                    event.getUserId(),
                    event.getClientId(),
                    event.getSessionId(),
                    event.getIpAddress(),
                    result,
                    event.getError(),
                    filteredDetails,
                    risk);
        }

        public static AuthEventRecord fromAdminEvent(AdminEventRepresentation adminEvent) {
            String kind = "ADMIN_" + adminEvent.getOperationType()
                    + (adminEvent.getResourceType() != null ? "_" + adminEvent.getResourceType() : "");
            String userId = adminEvent.getAuthDetails() != null ? adminEvent.getAuthDetails().getUserId() : null;
            String clientId = adminEvent.getAuthDetails() != null ? adminEvent.getAuthDetails().getClientId() : null;
            String ip = adminEvent.getAuthDetails() != null ? adminEvent.getAuthDetails().getIpAddress() : null;
            String result = adminEvent.getError() == null ? "SUCCESS" : "FAILURE";
            return new AuthEventRecord(
                    adminEvent.getId(),
                    adminEvent.getTime(),
                    kind,
                    userId,
                    clientId,
                    null,
                    ip,
                    result,
                    adminEvent.getError(),
                    adminEvent.getDetails() == null ? Map.of() : Map.copyOf(adminEvent.getDetails()),
                    "none");
        }
    }
}
