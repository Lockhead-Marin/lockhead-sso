package org.keycloak.lockhead.passwordpolicy;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;

import org.keycloak.models.KeycloakSession;
import org.keycloak.models.RealmModel;
import org.keycloak.models.UserModel;
import org.keycloak.policy.PasswordPolicyProvider;
import org.keycloak.policy.PolicyError;

/**
 * Password policy provider ({@code lockhead-not-name}) that rejects passwords containing the user's
 * first, last, or full name (case-insensitive and diacritics-insensitive, including Vietnamese {@code đ}/{@code Đ}).
 */
public class NotNamePasswordPolicyProvider implements PasswordPolicyProvider {

    public static final String ERROR_MESSAGE = "invalidPasswordNotContainsNameMessage";
    public static final int MIN_TOKEN_LENGTH = 2;

    private static final Pattern COMBINING_MARKS = Pattern.compile("\\p{M}+");
    private static final Pattern NON_ALPHANUMERIC = Pattern.compile("[^\\p{L}\\p{N}]+");
    private static final Pattern WHITESPACE = Pattern.compile("\\s+");
    private static final PolicyError POLICY_ERROR = new PolicyError(ERROR_MESSAGE);

    private final KeycloakSession session;

    public NotNamePasswordPolicyProvider(KeycloakSession session) {
        this.session = session;
    }

    @Override
    public PolicyError validate(RealmModel realm, UserModel user, String password) {
        if (password == null || user == null) {
            return null;
        }
        return containsName(password, user) ? POLICY_ERROR : null;
    }

    @Override
    public PolicyError validate(String username, String password) {
        if (password == null || username == null) {
            return null;
        }
        if (session != null && session.getContext() != null) {
            RealmModel realm = session.getContext().getRealm();
            if (realm != null && session.users() != null) {
                UserModel user = session.users().getUserByUsername(realm, username);
                if (user != null) {
                    return validate(realm, user, password);
                }
            }
        }
        return containsName(password, username, null) ? POLICY_ERROR : null;
    }

    @Override
    public Object parseConfig(String value) {
        return null;
    }

    @Override
    public void close() {
    }

    /**
     * Checks whether {@code password} contains any normalized name token or full-name combination of {@code user}.
     */
    public static boolean containsName(String password, UserModel user) {
        if (password == null || user == null) {
            return false;
        }
        String firstName = user.getFirstName();
        String lastName = user.getLastName();
        String fullNameAttr = user.getFirstAttribute("full_name");
        String camelFullNameAttr = user.getFirstAttribute("fullName");
        return containsName(password, firstName, lastName, fullNameAttr, camelFullNameAttr);
    }

    /**
     * Checks whether {@code password} contains any normalized name token or full-name combination.
     */
    public static boolean containsName(String password, String firstName, String lastName, String... extraNames) {
        if (password == null || password.isEmpty()) {
            return false;
        }
        Set<String> tokens = extractNameTokens(firstName, lastName, extraNames);
        if (tokens.isEmpty()) {
            return false;
        }
        String normalizedPassword = normalize(password);
        String compactPassword = NON_ALPHANUMERIC.matcher(normalizedPassword).replaceAll("");
        for (String token : tokens) {
            if (normalizedPassword.contains(token)) {
                return true;
            }
            if (token.length() >= 4 && !token.contains(" ") && compactPassword.contains(token)) {
                return true;
            }
        }
        return false;
    }

    /**
     * Extracts normalized name tokens (minimum length {@link #MIN_TOKEN_LENGTH}) and full-name forms.
     */
    public static Set<String> extractNameTokens(String firstName, String lastName, String... extraNames) {
        Set<String> tokens = new LinkedHashSet<>();
        List<String> rawParts = new ArrayList<>();
        if (firstName != null && !firstName.isBlank()) {
            rawParts.add(firstName);
        }
        if (lastName != null && !lastName.isBlank()) {
            rawParts.add(lastName);
        }
        if (extraNames != null) {
            for (String extra : extraNames) {
                if (extra != null && !extra.isBlank()) {
                    rawParts.add(extra);
                }
            }
        }

        for (String part : rawParts) {
            addNormalizedPartTokens(tokens, part);
        }

        String normFirst = normalize(firstName).trim();
        String normLast = normalize(lastName).trim();
        if (!normFirst.isEmpty() && !normLast.isEmpty()) {
            addNormalizedPartTokens(tokens, normLast + " " + normFirst);
            addNormalizedPartTokens(tokens, normFirst + " " + normLast);
        }

        return tokens;
    }

    private static void addNormalizedPartTokens(Set<String> tokens, String raw) {
        String normalized = WHITESPACE.matcher(normalize(raw).trim()).replaceAll(" ");
        if (normalized.isEmpty()) {
            return;
        }
        if (normalized.length() >= MIN_TOKEN_LENGTH) {
            tokens.add(normalized);
        }
        String compact = NON_ALPHANUMERIC.matcher(normalized).replaceAll("");
        if (compact.length() >= MIN_TOKEN_LENGTH) {
            tokens.add(compact);
        }
        for (String word : NON_ALPHANUMERIC.split(normalized)) {
            if (word.length() >= MIN_TOKEN_LENGTH) {
                tokens.add(word);
            }
        }
    }

    /**
     * Normalizes text by replacing Vietnamese {@code đ}/{@code Đ} with {@code d}, decomposing Unicode (NFD),
     * stripping combining diacritical marks, and lowercasing with {@link Locale#ROOT}.
     */
    public static String normalize(String text) {
        if (text == null || text.isEmpty()) {
            return "";
        }
        String replaced = text.replace('đ', 'd').replace('Đ', 'd');
        String decomposed = Normalizer.normalize(replaced, Normalizer.Form.NFD);
        String stripped = COMBINING_MARKS.matcher(decomposed).replaceAll("");
        return stripped.toLowerCase(Locale.ROOT);
    }
}
