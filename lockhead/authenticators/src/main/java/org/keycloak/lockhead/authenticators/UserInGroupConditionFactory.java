package org.keycloak.lockhead.authenticators;

import java.util.List;

import org.keycloak.Config;
import org.keycloak.authentication.authenticators.conditional.ConditionalAuthenticator;
import org.keycloak.authentication.authenticators.conditional.ConditionalAuthenticatorFactory;
import org.keycloak.models.AuthenticationExecutionModel.Requirement;
import org.keycloak.models.KeycloakSessionFactory;
import org.keycloak.provider.ProviderConfigProperty;
import org.keycloak.provider.ProviderConfigurationBuilder;

/**
 * Condition "user in group": Keycloak has no built-in group condition (LH-005).
 */
public class UserInGroupConditionFactory implements ConditionalAuthenticatorFactory {

    public static final String PROVIDER_ID = "lockhead-condition-user-in-group";
    public static final String CONF_GROUP = "group";
    public static final String CONF_NOT = "not";

    private static final Requirement[] REQUIREMENT_CHOICES = {Requirement.REQUIRED, Requirement.DISABLED};

    @Override
    public String getId() {
        return PROVIDER_ID;
    }

    @Override
    public String getDisplayType() {
        return "Lockhead condition - user in group";
    }

    @Override
    public String getHelpText() {
        return "Flow is executed only if the user is a member of the group or of one of its sub-groups.";
    }

    @Override
    public boolean isConfigurable() {
        return true;
    }

    @Override
    public Requirement[] getRequirementChoices() {
        return REQUIREMENT_CHOICES;
    }

    @Override
    public boolean isUserSetupAllowed() {
        return false;
    }

    @Override
    public List<ProviderConfigProperty> getConfigProperties() {
        return ProviderConfigurationBuilder.create()
                .property().name(CONF_GROUP).label("Group").type(ProviderConfigProperty.GROUP_TYPE)
                .helpText("Group path, for example /func/passkey-required. Members of sub-groups also match.").add()
                .property().name(CONF_NOT).label("Negate output").type(ProviderConfigProperty.BOOLEAN_TYPE).defaultValue("false")
                .helpText("True if the user is NOT a member of the group.").add()
                .build();
    }

    @Override
    public ConditionalAuthenticator getSingleton() {
        return UserInGroupCondition.SINGLETON;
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
