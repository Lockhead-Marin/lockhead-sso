package org.keycloak.lockhead.lifecycle;

import java.text.Normalizer;
import java.util.Locale;
import java.util.function.Predicate;

/**
 * Generates usernames from a pattern (MH-21): lowercase letters, digits and dots.
 * <p>
 * Placeholders: {@code {first}}, {@code {last}}, {@code {f}} (first letter of the first name),
 * {@code {l}} (first letter of the last name) and {@code {employee_id}}.
 * Diacritics are removed (Vietnamese {@code đ} becomes {@code d}).
 * When the result is taken, a number is appended: {@code an.nguyen}, {@code an.nguyen2}, ...
 * The default pattern is {@value #DEFAULT_PATTERN}; a realm overrides it with the realm attribute
 * {@value #REALM_ATTRIBUTE}.
 */
public final class UsernameGenerator {

    public static final String DEFAULT_PATTERN = "{first}.{last}";
    public static final String REALM_ATTRIBUTE = "lockhead.usernamePattern";
    public static final String PRIVILEGED_PREFIX = "adm-";

    private static final int MAX_ATTEMPTS = 1000;

    private UsernameGenerator() {
    }

    public static String generate(String pattern, String firstName, String lastName, String employeeId,
            Predicate<String> taken) {
        String base = apply(pattern == null || pattern.isBlank() ? DEFAULT_PATTERN : pattern, firstName, lastName,
                employeeId);
        if (base.isEmpty()) {
            throw new IllegalArgumentException("The username pattern produced an empty username");
        }
        return firstFree(base, taken);
    }

    /** {@code adm-} followed by the owner's username (FR-SSO-06.11). */
    public static String privileged(String ownerUsername, Predicate<String> taken) {
        return firstFree(PRIVILEGED_PREFIX + ownerUsername, taken);
    }

    static String apply(String pattern, String firstName, String lastName, String employeeId) {
        String first = clean(firstName);
        String last = clean(lastName);
        String result = pattern.toLowerCase(Locale.ROOT)
                .replace("{first}", first)
                .replace("{last}", last)
                .replace("{f}", first.isEmpty() ? "" : first.substring(0, 1))
                .replace("{l}", last.isEmpty() ? "" : last.substring(0, 1))
                .replace("{employee_id}", clean(employeeId));
        return result.replaceAll("[^a-z0-9.-]", "").replaceAll("\\.{2,}", ".").replaceAll("^\\.|\\.$", "");
    }

    /** Lowercase ASCII letters and digits only. */
    static String clean(String value) {
        if (value == null) {
            return "";
        }
        String folded = value.replace('đ', 'd').replace('Đ', 'D');
        folded = Normalizer.normalize(folded, Normalizer.Form.NFD).replaceAll("\\p{M}", "");
        return folded.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]", "");
    }

    private static String firstFree(String base, Predicate<String> taken) {
        if (!taken.test(base)) {
            return base;
        }
        for (int i = 2; i < MAX_ATTEMPTS; i++) {
            String candidate = base + i;
            if (!taken.test(candidate)) {
                return candidate;
            }
        }
        throw new IllegalStateException("No free username for " + base);
    }
}
