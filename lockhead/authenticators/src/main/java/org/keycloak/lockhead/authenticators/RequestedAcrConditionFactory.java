package org.keycloak.lockhead.authenticators;

import java.util.List;

import org.keycloak.Config;
import org.keycloak.authentication.authenticators.conditional.ConditionalAuthenticator;
import org.keycloak.authentication.authenticators.conditional.ConditionalAuthenticatorFactory;
import org.keycloak.models.AuthenticationExecutionModel.Requirement;
import org.keycloak.models.KeycloakSessionFactory;
import org.keycloak.provider.ProviderConfigProperty;
import org.keycloak.provider.ProviderConfigurationBuilder;

public class RequestedAcrConditionFactory implements ConditionalAuthenticatorFactory {

    public static final String PROVIDER_ID = "lockhead-condition-requested-acr";
    public static final String CONF_ACR = "acr";
    public static final String CONF_NOT = "not";

    private static final Requirement[] REQUIREMENT_CHOICES = {Requirement.REQUIRED, Requirement.DISABLED};

    @Override
    public String getId() {
        return PROVIDER_ID;
    }

    @Override
    public String getDisplayType() {
        return "Lockhead condition - requested ACR";
    }

    @Override
    public String getHelpText() {
        return "Flow is executed only if the level requested for this login is at least the level of the ACR.";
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
                .property().name(CONF_ACR).label("ACR").type(ProviderConfigProperty.STRING_TYPE).defaultValue(LockheadAcr.PHR)
                .helpText("ACR value mapped in the ACR to LoA map, or a level number.").add()
                .property().name(CONF_NOT).label("Negate output").type(ProviderConfigProperty.BOOLEAN_TYPE).defaultValue("false")
                .helpText("True if the requested level is BELOW the level of the ACR.").add()
                .build();
    }

    @Override
    public ConditionalAuthenticator getSingleton() {
        return RequestedAcrCondition.SINGLETON;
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
