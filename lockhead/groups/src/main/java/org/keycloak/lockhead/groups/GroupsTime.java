package org.keycloak.lockhead.groups;

import java.time.Clock;
import java.time.DateTimeException;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.time.format.DateTimeParseException;

import org.keycloak.common.util.Time;
import org.keycloak.models.RealmModel;

/**
 * Clock and expiry timestamp helpers for functional group memberships (FR-SSO-07.03).
 */
public final class GroupsTime {

    public static final String REALM_ATTRIBUTE = "lockhead.timeZone";
    public static final LocalTime END_OF_DAY = LocalTime.of(23, 59);

    private GroupsTime() {
    }

    /** Server clock following Keycloak's {@link Time} offset so integration tests can advance time. */
    public static Clock serverClock() {
        return new Clock() {
            @Override
            public ZoneId getZone() {
                return ZoneOffset.UTC;
            }

            @Override
            public Clock withZone(ZoneId zone) {
                return Clock.fixed(instant(), zone);
            }

            @Override
            public Instant instant() {
                return Instant.ofEpochMilli(Time.currentTimeMillis());
            }
        };
    }

    public static ZoneId zone(RealmModel realm) {
        String value = realm == null ? null : realm.getAttribute(REALM_ATTRIBUTE);
        if (value != null && !value.isBlank()) {
            try {
                return ZoneId.of(value.strip());
            } catch (DateTimeException ignored) {
                // fall back to system default zone
            }
        }
        return ZoneId.systemDefault();
    }

    /**
     * Parses an expiry timestamp that may be an ISO-8601 instant ({@code 2027-06-01T10:00:00Z}) or an ISO date
     * ({@code 2027-06-01}, interpreted as 23:59 in the realm time zone).
     */
    public static Instant parseExpiry(String raw, RealmModel realm) {
        if (raw == null || raw.isBlank()) {
            throw GroupsProblem.invalid("expiresAt", "expiresAt must be an ISO-8601 instant or date");
        }
        String stripped = raw.strip();
        try {
            return Instant.parse(stripped);
        } catch (DateTimeParseException ignored) {
            try {
                LocalDate date = LocalDate.parse(stripped);
                return date.atTime(END_OF_DAY).atZone(zone(realm)).toInstant();
            } catch (DateTimeParseException e) {
                throw GroupsProblem.invalid("expiresAt", "expiresAt must be an ISO-8601 instant or YYYY-MM-DD date");
            }
        }
    }

    /** Parses a stored expiry instant, returning {@code null} if absent or malformed. */
    public static Instant parseStoredInstant(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        try {
            return Instant.parse(raw.strip());
        } catch (DateTimeParseException e) {
            return null;
        }
    }
}
