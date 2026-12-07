package org.keycloak.lockhead.lifecycle;

import java.time.Clock;
import java.time.DateTimeException;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.ZoneOffset;

import org.keycloak.common.util.Time;
import org.keycloak.models.RealmModel;

/**
 * Clock and realm time zone for the lifecycle.
 * Keycloak realms have no time zone, so Lockhead reads the realm attribute {@value #REALM_ATTRIBUTE}
 * (an IANA id such as {@code Asia/Ho_Chi_Minh}); without it the server's default zone is used.
 */
public final class LifecycleTime {

    public static final String REALM_ATTRIBUTE = "lockhead.timeZone";

    /** Expired accounts are disabled at this local time on {@code expires_at}. */
    public static final LocalTime EXPIRY_TIME = LocalTime.of(23, 59);

    private LifecycleTime() {
    }

    /** Server clock, following Keycloak's {@link Time} offset so that test suites can move time. */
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
                // fall back to the server zone
            }
        }
        return ZoneId.systemDefault();
    }

    public static LocalDate today(Clock clock, ZoneId zone) {
        return LocalDate.ofInstant(clock.instant(), zone);
    }

    /** The instant at which an account expiring on {@code expiresAt} is disabled. */
    public static Instant expiryInstant(LocalDate expiresAt, ZoneId zone) {
        return expiresAt.atTime(EXPIRY_TIME).atZone(zone).toInstant();
    }
}
