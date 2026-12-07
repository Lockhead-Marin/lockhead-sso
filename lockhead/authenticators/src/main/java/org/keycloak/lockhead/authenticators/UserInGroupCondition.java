package org.keycloak.lockhead.authenticators;

import java.util.Map;

import org.keycloak.authentication.AuthenticationFlowContext;
import org.keycloak.authentication.authenticators.conditional.ConditionalAuthenticator;
import org.keycloak.models.GroupModel;
import org.keycloak.models.KeycloakSession;
import org.keycloak.models.RealmModel;
import org.keycloak.models.UserModel;
import org.keycloak.models.utils.KeycloakModelUtils;
import org.keycloak.models.utils.RoleUtils;

import org.jboss.logging.Logger;

/**
 * True if the user is a member of the configured group or of one of its sub-groups.
 * A missing group never matches, so a deleted group cannot silently widen a "not" branch: with {@code not}, it is true.
 */
public class UserInGroupCondition implements ConditionalAuthenticator {

    static final UserInGroupCondition SINGLETON = new UserInGroupCondition();

    private static final Logger logger = Logger.getLogger(UserInGroupCondition.class);

    @Override
    public boolean matchCondition(AuthenticationFlowContext context) {
        Map<String, String> config = context.getAuthenticatorConfig() == null ? Map.of() : context.getAuthenticatorConfig().getConfig();
        boolean negate = Boolean.parseBoolean(config.get(UserInGroupConditionFactory.CONF_NOT));
        return isMember(context.getSession(), context.getRealm(), context.getUser(), config.get(UserInGroupConditionFactory.CONF_GROUP)) != negate;
    }

    static boolean isMember(KeycloakSession session, RealmModel realm, UserModel user, String groupPath) {
        if (user == null || groupPath == null || groupPath.isBlank()) {
            return false;
        }
        GroupModel group = KeycloakModelUtils.findGroupByPath(session, realm, groupPath.trim());
        if (group == null) {
            logger.warnf("Group '%s' configured in a Lockhead group condition does not exist in realm '%s'", groupPath, realm.getName());
            return false;
        }
        return RoleUtils.isMember(user.getGroupsStream(), group);
    }

    @Override
    public void action(AuthenticationFlowContext context) {
        // not used by conditions
    }

    @Override
    public boolean requiresUser() {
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
