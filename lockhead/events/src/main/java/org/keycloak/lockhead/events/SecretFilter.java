package org.keycloak.lockhead.events;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Removes secrets from event details before they are stored (FR-SSO-12.02, SEC-SSO-08):
 * passwords, OTP and recovery codes, tokens, authorization and device codes, client secrets.
 * <p>
 * Keys are dropped by name; identifiers such as {@code token_id}, {@code code_id} or {@code refresh_token_type}
 * are kept. Values are also scrubbed, so a JWT or a {@code code=} or {@code token=} query parameter in, for example,
 * a redirect URI never reaches the table under an innocent key.
 */
public final class SecretFilter {

    public static final String REDACTED = "[redacted]";

    /** A detail key containing one of these is always dropped. */
    private static final List<String> SECRET_KEY_PARTS = List.of("password", "passwd", "secret", "otp", "recovery",
            "credential_value", "assertion", "cookie", "authorization");

    /** A detail key containing one of these is dropped unless it ends with a safe suffix. */
    private static final List<String> MAYBE_SECRET_KEY_PARTS = List.of("token", "code");

    /** Suffixes naming metadata, not the secret itself. */
    private static final List<String> SAFE_SUFFIXES = List.of("_id", "_type", "_sub", "_expiration_time", "_method",
            "_challenge_method");

    private static final Pattern JWT = Pattern.compile("eyJ[A-Za-z0-9_-]{5,}\\.[A-Za-z0-9_-]{5,}\\.[A-Za-z0-9_-]*");

    private static final Pattern SECRET_PARAMETER = Pattern.compile(
            "(?i)([?&#;](?:code|access_token|id_token|refresh_token|token|session_code|client_secret|password|otp|key)=)[^&#\\s]*");

    private SecretFilter() {
    }

    /** Returns a copy of the details without secret keys and with secret-looking values redacted. */
    public static Map<String, String> filter(Map<String, String> details) {
        Map<String, String> filtered = new LinkedHashMap<>();
        if (details == null) {
            return filtered;
        }
        details.forEach((key, value) -> {
            if (key != null && value != null && !isSecretKey(key)) {
                filtered.put(key, scrubValue(value));
            }
        });
        return filtered;
    }

    static boolean isSecretKey(String key) {
        String k = key.toLowerCase(Locale.ROOT).replace('-', '_').replace('.', '_');
        if (SECRET_KEY_PARTS.stream().anyMatch(k::contains)) {
            return true;
        }
        if (MAYBE_SECRET_KEY_PARTS.stream().anyMatch(k::contains)) {
            return SAFE_SUFFIXES.stream().noneMatch(k::endsWith);
        }
        return false;
    }

    static String scrubValue(String value) {
        String scrubbed = JWT.matcher(value).replaceAll(REDACTED);
        return SECRET_PARAMETER.matcher(scrubbed).replaceAll("$1" + Matcher.quoteReplacement(REDACTED));
    }
}
