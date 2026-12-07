package org.keycloak.lockhead.authenticators;

import java.util.Map;

import org.keycloak.authentication.AuthenticationFlowContext;
import org.keycloak.authentication.authenticators.conditional.ConditionalAuthenticator;
import org.keycloak.authentication.authenticators.util.AcrStore;
import org.keycloak.models.KeycloakSession;
import org.keycloak.models.RealmModel;
import org.keycloak.models.UserModel;

import org.jboss.logging.Logger;

/**
 * True if the level of authentication requested for this login (by the client, or raised by {@link RequireAcrAuthenticator})
 * is at least the level of the configured ACR.
 * Keycloak's level condition has no "not" option, which the flow needs to keep weaker methods out of a phishing-resistant login.
 */
public class RequestedAcrCondition implements ConditionalAuthenticator {

    static final RequestedAcrCondition SINGLETON = new RequestedAcrCondition();

    private static final Logger logger = Logger.getLogger(RequestedAcrCondition.class);

    @Override
    public boolean matchCondition(AuthenticationFlowContext context) {
        Map<String, String> config = context.getAuthenticatorConfig() == null ? Map.of() : context.getAuthenticatorConfig().getConfig();
        boolean negate = Boolean.parseBoolean(config.get(RequestedAcrConditionFactory.CONF_NOT));
        Integer level = LockheadAcr.levelOf(config.get(RequestedAcrConditionFactory.CONF_ACR), context.getAuthenticationSession().getClient(),
                context.getRealm());
        if (level == null) {
            logger.warnf("ACR '%s' of a Lockhead requested-ACR condition is not mapped to a level in realm '%s'",
                    config.get(RequestedAcrConditionFactory.CONF_ACR), context.getRealm().getName());
            // Fail closed: an unknown level counts as requested, so the stronger branch runs.
            return !negate;
        }
        int requested = new AcrStore(context.getSession(), context.getAuthenticationSession()).getRequestedLevelOfAuthentication(context.getTopLevelFlow());
        return (requested >= level) != negate;
    }

    @Override
    public void action(AuthenticationFlowContext context) {
        // not used by conditions
    }

    @Override
    public boolean requiresUser() {
        return false;
    }

    @Override
    public void setRequiredActions(KeycloakSession session, RealmModel realm, UserModel user) {
        // none
    }

    @Override
    public void close() {
        // stateless
    }
}
