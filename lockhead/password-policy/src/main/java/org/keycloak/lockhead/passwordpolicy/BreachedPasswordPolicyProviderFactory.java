package org.keycloak.lockhead.passwordpolicy;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

import org.keycloak.Config;
import org.keycloak.models.KeycloakSession;
import org.keycloak.models.KeycloakSessionFactory;
import org.keycloak.policy.PasswordPolicyProvider;
import org.keycloak.policy.PasswordPolicyProviderFactory;

/**
 * Factory for {@link BreachedPasswordPolicyProvider} ({@code lockhead-breached-password}).
 * Loads the packaged global and Vietnamese breached password lists from the module classpath.
 */
public class BreachedPasswordPolicyProviderFactory implements PasswordPolicyProviderFactory {

    public static final String ID = "lockhead-breached-password";
    public static final String GLOBAL_LIST_RESOURCE = "common-passwords.txt";
    public static final String VIETNAMESE_LIST_RESOURCE = "common-passwords-vi.txt";

    private static volatile Set<String> defaultBreachedSet;

    private final Set<String> customBreachedSet;

    public BreachedPasswordPolicyProviderFactory() {
        this.customBreachedSet = null;
    }

    public BreachedPasswordPolicyProviderFactory(Set<String> customBreachedSet) {
        this.customBreachedSet = customBreachedSet != null ? Set.copyOf(customBreachedSet) : null;
    }

    @Override
    public String getId() {
        return ID;
    }

    @Override
    public PasswordPolicyProvider create(KeycloakSession session) {
        return new BreachedPasswordPolicyProvider(this);
    }

    @Override
    public void init(Config.Scope config) {
        getDefaultBreachedSet();
    }

    @Override
    public void postInit(KeycloakSessionFactory factory) {
    }

    @Override
    public String getDisplayName() {
        return "Not in Breached Password List";
    }

    @Override
    public String getConfigType() {
        return null;
    }

    @Override
    public String getDefaultConfigValue() {
        return null;
    }

    @Override
    public boolean isMultiplSupported() {
        return false;
    }

    @Override
    public void close() {
    }

    /**
     * Checks whether the candidate password appears in the breached password lists
     * (case-insensitive and diacritics-insensitive for Vietnamese passwords).
     * Never logs the candidate password.
     */
    public boolean isBreached(String password) {
        if (password == null || password.isEmpty()) {
            return false;
        }
        Set<String> activeSet = customBreachedSet != null ? customBreachedSet : getDefaultBreachedSet();
        String lower = password.toLowerCase(Locale.ROOT);
        if (activeSet.contains(lower)) {
            return true;
        }
        String normalized = NotNamePasswordPolicyProvider.normalize(password);
        return !normalized.isEmpty() && activeSet.contains(normalized);
    }

    /**
     * Convenience static check against the packaged default global and Vietnamese lists.
     */
    public static boolean isBreachedPassword(String password) {
        if (password == null || password.isEmpty()) {
            return false;
        }
        Set<String> activeSet = getDefaultBreachedSet();
        String lower = password.toLowerCase(Locale.ROOT);
        if (activeSet.contains(lower)) {
            return true;
        }
        String normalized = NotNamePasswordPolicyProvider.normalize(password);
        return !normalized.isEmpty() && activeSet.contains(normalized);
    }

    public int getLoadedPasswordCount() {
        Set<String> activeSet = customBreachedSet != null ? customBreachedSet : getDefaultBreachedSet();
        return activeSet.size();
    }

    static Set<String> getDefaultBreachedSet() {
        Set<String> current = defaultBreachedSet;
        if (current == null) {
            synchronized (BreachedPasswordPolicyProviderFactory.class) {
                current = defaultBreachedSet;
                if (current == null) {
                    current = loadResources(List.of(GLOBAL_LIST_RESOURCE, VIETNAMESE_LIST_RESOURCE));
                    defaultBreachedSet = current;
                }
            }
        }
        return current;
    }

    static Set<String> loadResources(List<String> resourceNames) {
        Set<String> loaded = new HashSet<>(131072);
        ClassLoader cl = BreachedPasswordPolicyProviderFactory.class.getClassLoader();
        for (String resourceName : resourceNames) {
            try (InputStream is = cl.getResourceAsStream(resourceName)) {
                if (is == null) {
                    throw new IllegalStateException("Missing packaged password list resource: " + resourceName);
                }
                try (BufferedReader reader = new BufferedReader(new InputStreamReader(is, StandardCharsets.UTF_8))) {
                    String line;
                    while ((line = reader.readLine()) != null) {
                        String trimmed = line.strip();
                        if (!trimmed.isEmpty() && !trimmed.startsWith("#")) {
                            loaded.add(trimmed.toLowerCase(Locale.ROOT));
                        }
                    }
                }
            } catch (IOException e) {
                throw new IllegalStateException("Failed to load password list resource: " + resourceName, e);
            }
        }
        return Collections.unmodifiableSet(loaded);
    }
}
