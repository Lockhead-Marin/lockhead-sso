package org.keycloak.lockhead.clients;

import java.util.Locale;
import java.util.Optional;

/**
 * Deployment environment of a connected application: {@code development}, {@code uat}, or {@code production}.
 */
public enum ClientEnvironment {

    DEVELOPMENT("development"),
    UAT("uat"),
    PRODUCTION("production");

    private final String value;

    ClientEnvironment(String value) {
        this.value = value;
    }

    public String value() {
        return value;
    }

    public static Optional<ClientEnvironment> parse(String raw) {
        if (raw == null || raw.isBlank()) {
            return Optional.empty();
        }
        String normalized = raw.strip().toLowerCase(Locale.ROOT);
        for (ClientEnvironment env : values()) {
            if (env.value.equals(normalized)) {
                return Optional.of(env);
            }
        }
        return Optional.empty();
    }
}
