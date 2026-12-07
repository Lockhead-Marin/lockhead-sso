package org.keycloak.lockhead.passwordpolicy;

import org.keycloak.models.RealmModel;
import org.keycloak.models.UserModel;
import org.keycloak.policy.PasswordPolicyProvider;
import org.keycloak.policy.PolicyError;

/**
 * Password policy provider ({@code lockhead-breached-password}) that checks candidate passwords against
 * the packaged global (~100,000) and Vietnamese common password lists.
 * <p>
 * Candidate passwords are never logged.
 */
public class BreachedPasswordPolicyProvider implements PasswordPolicyProvider {

    public static final String ERROR_MESSAGE = "invalidPasswordBlacklistedMessage";
    private static final PolicyError POLICY_ERROR = new PolicyError(ERROR_MESSAGE);

    private final BreachedPasswordPolicyProviderFactory factory;

    public BreachedPasswordPolicyProvider(BreachedPasswordPolicyProviderFactory factory) {
        this.factory = factory;
    }

    @Override
    public PolicyError validate(RealmModel realm, UserModel user, String password) {
        return validate(user != null ? user.getUsername() : null, password);
    }

    @Override
    public PolicyError validate(String username, String password) {
        if (password == null) {
            return null;
        }
        return factory.isBreached(password) ? POLICY_ERROR : null;
    }

    @Override
    public Object parseConfig(String value) {
        return null;
    }

    @Override
    public void close() {
    }
}
