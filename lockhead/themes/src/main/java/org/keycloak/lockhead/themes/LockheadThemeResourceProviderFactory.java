package org.keycloak.lockhead.themes;

import org.keycloak.theme.ClasspathThemeResourceProviderFactory;

/**
 * Registers the {@code lockhead-themes} theme resource provider for server discovery.
 */
public final class LockheadThemeResourceProviderFactory extends ClasspathThemeResourceProviderFactory {

    public static final String PROVIDER_ID = "lockhead-themes";

    public LockheadThemeResourceProviderFactory() {
        super(PROVIDER_ID, LockheadThemeResourceProviderFactory.class.getClassLoader());
    }
}
