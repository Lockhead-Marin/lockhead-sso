package org.keycloak.lockhead.governance;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;

import org.keycloak.common.util.Time;

/**
 * Clock backed by Keycloak's {@link Time#currentTimeMillis()} so tests and time offsets work consistently.
 */
public final class GovernanceTime {

    private static final Clock SERVER_CLOCK = new Clock() {
        @Override
        public ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return this;
        }

        @Override
        public Instant instant() {
            return Instant.ofEpochMilli(Time.currentTimeMillis());
        }
    };

    private GovernanceTime() {
    }

    public static Clock serverClock() {
        return SERVER_CLOCK;
    }
}
