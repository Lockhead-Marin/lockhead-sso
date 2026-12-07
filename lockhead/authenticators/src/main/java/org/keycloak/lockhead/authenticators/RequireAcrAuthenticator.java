package org.keycloak.lockhead.authenticators;

import java.util.Map;

import org.keycloak.authentication.AuthenticationFlowContext;
import org.keycloak.authentication.AuthenticationFlowError;
import org.keycloak.authentication.Authenticator;
import org.keycloak.authentication.authenticators.util.AcrStore;
import org.keycloak.models.Constants;
import org.keycloak.models.KeycloakSession;
import org.keycloak.models.RealmModel;
import org.keycloak.models.UserModel;
import org.keycloak.sessions.AuthenticationSessionModel;

import org.jboss.logging.Logger;

/**
 * Raises the level of authentication requested for this login to at least the configured ACR, then succeeds without a page.
 * <p>
 * Keycloak's level conditions skip a level the client did not ask for, so without this a client sending no {@code acr_values}
 * (or {@code lockhead-pwd}) would get a password-only login. Placed in a sub-flow conditional on a group, it also makes members of
 * that group authenticate at the configured level whatever the client asked for. It never lowers a requested level.
 */
public class RequireAcrAuthenticator implements Authenticator {

    static final RequireAcrAuthenticator SINGLETON = new RequireAcrAuthenticator();

    private static final Logger logger = Logger.getLogger(RequireAcrAuthenticator.class);

    @Override
    public void authenticate(AuthenticationFlowContext context) {
        Map<String, String> config = context.getAuthenticatorConfig() == null ? Map.of() : context.getAuthenticatorConfig().getConfig();
        String acr = config.getOrDefault(RequireAcrAuthenticatorFactory.CONF_ACR, LockheadAcr.MFA);
        AuthenticationSessionModel authSession = context.getAuthenticationSession();
        Integer level = LockheadAcr.levelOf(acr, authSession.getClient(), context.getRealm());
        if (level == null) {
            // Fail closed: a misconfigured minimum must not turn into a password-only login.
            logger.errorf("ACR '%s' required by execution '%s' is not mapped to a level in realm '%s'", acr, context.getExecution().getId(),
                    context.getRealm().getName());
            context.failure(AuthenticationFlowError.INTERNAL_ERROR);
            return;
        }
        int requested = new AcrStore(context.getSession(), authSession).getRequestedLevelOfAuthentication(context.getTopLevelFlow());
        if (requested < level) {
            logger.debugf("Raising requested level of authentication from %d to %d (%s)", requested, level, acr);
            authSession.setClientNote(Constants.REQUESTED_LEVEL_OF_AUTHENTICATION, String.valueOf(level));
        }
        context.success();
    }

    @Override
    public void action(AuthenticationFlowContext context) {
        // no form
    }

    @Override
    public boolean requiresUser() {
        return false;
    }

    @Override
    public boolean configuredFor(KeycloakSession session, RealmModel realm, UserModel user) {
        return true;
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
