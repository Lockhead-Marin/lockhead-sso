package org.keycloak.lockhead.passwordpolicy;

import java.util.Objects;

import org.keycloak.Config;
import org.keycloak.models.KeycloakSession;
import org.keycloak.models.KeycloakSessionFactory;
import org.keycloak.services.resource.RealmResourceProvider;
import org.keycloak.services.resource.RealmResourceProviderFactory;

/**
 * {@link RealmResourceProviderFactory} mounting {@link LockheadPasswordPolicyResource}
 * at {@code /realms/{realm}/lockhead-password-policy}.
 */
public class LockheadPasswordPolicyResourceProviderFactory
        implements RealmResourceProviderFactory, RealmResourceProvider {

    public static final String ID = "lockhead-password-policy";

    private final PasswordCheckRateLimiter rateLimiter;

    public LockheadPasswordPolicyResourceProviderFactory() {
        this(new PasswordCheckRateLimiter());
    }

    public LockheadPasswordPolicyResourceProviderFactory(PasswordCheckRateLimiter rateLimiter) {
        this.rateLimiter = Objects.requireNonNull(rateLimiter, "rateLimiter");
    }

    @Override
    public String getId() {
        return ID;
    }

    @Override
    public RealmResourceProvider create(KeycloakSession session) {
        return new RealmResourceProvider() {
            @Override
            public Object getResource() {
                return new LockheadPasswordPolicyResource(session, rateLimiter);
            }

            @Override
            public void close() {
            }
        };
    }

    @Override
    public Object getResource() {
        throw new UnsupportedOperationException("Use create(KeycloakSession).getResource()");
    }

    @Override
    public void init(Config.Scope config) {
    }

    @Override
    public void postInit(KeycloakSessionFactory factory) {
    }

    @Override
    public void close() {
    }
}
