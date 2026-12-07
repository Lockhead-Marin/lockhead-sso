package org.keycloak.lockhead.clients;

import java.util.Locale;
import java.util.Optional;

/**
 * Governance lifecycle state of a Lockhead connected application.
 */
public enum ClientState {

    ACTIVE("active"),
    TESTING("testing"),
    SUSPENDED("suspended"),
    PENDING_PRODUCTION("pending_production");

    private final String value;

    ClientState(String value) {
        this.value = value;
    }

    public String value() {
        return value;
    }

    public static Optional<ClientState> parse(String raw) {
        if (raw == null || raw.isBlank()) {
            return Optional.empty();
        }
        String normalized = raw.strip().toLowerCase(Locale.ROOT);
        for (ClientState state : values()) {
            if (state.value.equals(normalized)) {
                return Optional.of(state);
            }
        }
        return Optional.empty();
    }
}
