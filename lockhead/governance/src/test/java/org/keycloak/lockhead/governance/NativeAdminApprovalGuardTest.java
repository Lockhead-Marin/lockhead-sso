package org.keycloak.lockhead.governance;

import java.util.Map;

import org.keycloak.events.admin.AdminEvent;
import org.keycloak.events.admin.OperationType;
import org.keycloak.events.admin.ResourceType;
import org.keycloak.lockhead.governance.GovernanceFakes.FakeClient;
import org.keycloak.lockhead.governance.GovernanceFakes.World;
import org.keycloak.models.ClientModel;
import org.keycloak.services.ErrorResponseException;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The native admin bypass guard (LH-009): direct mutations of production-gated objects are refused with a 403
 * Problem Details response and a rollback-only transaction, while mutations inside {@link ApprovalExecution} pass.
 */
class NativeAdminApprovalGuardTest {

    private World world;
    private NativeAdminApprovalGuard guard;
    private FakeClient productionClient;

    @BeforeEach
    void setUp() {
        world = new World("prod");
        world.realmAttributes.put(EnvironmentGate.REALM_ENVIRONMENT_ATTRIBUTE, EnvironmentGate.PRODUCTION);
        guard = new NativeAdminApprovalGuard(world.session, world.realm);
        productionClient = world.client("payroll-portal");
        productionClient.attribute(EnvironmentGate.ENVIRONMENT_ATTRIBUTE, EnvironmentGate.PRODUCTION);
    }

    private ClientModel.ClientUpdatedEvent updateEvent(FakeClient client) {
        return GovernanceFakes.proxy(ClientModel.ClientUpdatedEvent.class, (p, m, a) -> switch (m.getName()) {
            case "getUpdatedClient" -> client.model;
            case "getKeycloakSession" -> world.session;
            default -> throw GovernanceFakes.unsupported(m);
        });
    }

    private AdminEvent adminEvent(OperationType operation, ResourceType resourceType, String resourcePath) {
        AdminEvent event = new AdminEvent();
        event.setOperationType(operation);
        event.setResourceType(resourceType);
        event.setResourcePath(resourcePath);
        event.setRealmId(world.realmId);
        return event;
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> problemBody(ErrorResponseException exception) {
        return (Map<String, Object>) exception.getResponse().getEntity();
    }

    @Test
    void directModelUpdateOfAProductionClientIsRefused() {
        ErrorResponseException exception = assertThrows(ErrorResponseException.class,
                () -> guard.onEvent(updateEvent(productionClient)));

        assertEquals(403, exception.getResponse().getStatus());
        Map<String, Object> body = problemBody(exception);
        assertEquals(GovernanceProblem.TYPE_PREFIX + "approval-required", body.get("type"));
        assertEquals(403, body.get("status"));
        assertTrue(((String) body.get("detail")).contains("payroll-portal"));
        assertTrue(world.rollbackOnly);
    }

    @Test
    void directModelUpdateOfANonProductionClientIsAllowed() {
        FakeClient sandbox = world.client("sandbox-spa");
        sandbox.attribute(EnvironmentGate.ENVIRONMENT_ATTRIBUTE, "development");

        guard.onEvent(updateEvent(sandbox));

        assertFalse(world.rollbackOnly);
    }

    @Test
    void systemClientsAreNeverGated() {
        FakeClient console = world.client("realm-management");

        guard.onEvent(updateEvent(console));

        assertFalse(world.rollbackOnly);
    }

    @Test
    void nativeAdminClientUpdateInAProductionRealmIsRefused() {
        AdminEvent event = adminEvent(OperationType.UPDATE, ResourceType.CLIENT, "clients/payroll-portal");

        ErrorResponseException exception = assertThrows(ErrorResponseException.class,
                () -> guard.onEvent(event, false));

        assertEquals(403, exception.getResponse().getStatus());
        assertEquals(GovernanceProblem.TYPE_PREFIX + "approval-required", problemBody(exception).get("type"));
        assertTrue(world.rollbackOnly);
    }

    @Test
    void nativeAdminIdentityProviderCreateInAProductionRealmIsRefused() {
        AdminEvent event = adminEvent(OperationType.CREATE, ResourceType.IDENTITY_PROVIDER,
                "identity-provider/instances/employee-oidc");

        ErrorResponseException exception = assertThrows(ErrorResponseException.class,
                () -> guard.onEvent(event, false));

        assertEquals(403, exception.getResponse().getStatus());
        assertTrue(((String) problemBody(exception).get("detail")).contains("employee-oidc"));
        assertTrue(world.rollbackOnly);
    }

    @Test
    void nativeAdminUpdateInANonProductionRealmIsAllowed() {
        World dev = new World("dev");
        NativeAdminApprovalGuard devGuard = new NativeAdminApprovalGuard(dev.session, dev.realm);
        FakeClient client = dev.client("sandbox-spa");
        client.attribute(EnvironmentGate.ENVIRONMENT_ATTRIBUTE, "development");

        AdminEvent event = new AdminEvent();
        event.setOperationType(OperationType.UPDATE);
        event.setResourceType(ResourceType.CLIENT);
        event.setResourcePath("clients/sandbox-spa");
        event.setRealmId(dev.realmId);

        devGuard.onEvent(event, false);

        assertFalse(dev.rollbackOnly);
        assertEquals("sandbox-spa", client.clientId);
    }

    @Test
    void updatesInsideApprovalExecutionAreAllowed() {
        ApprovalExecution.runWithApproval(world.session, () -> {
            guard.onEvent(updateEvent(productionClient));
            productionClient.model.setName("Payroll Portal v2");
            guard.onEvent(adminEvent(OperationType.UPDATE, ResourceType.CLIENT, "clients/payroll-portal"), false);
            return null;
        });

        assertFalse(world.rollbackOnly);
        assertEquals("Payroll Portal v2", productionClient.name);
        assertFalse(ApprovalExecution.isApplying(world.session));
    }

    @Test
    void applyingScopeIsClearedAfterApprovalExecution() {
        ApprovalExecution.runWithApproval(world.session, () -> {
            assertTrue(ApprovalExecution.isApplying(world.session));
            return null;
        });

        assertFalse(ApprovalExecution.isApplying(world.session));
        assertFalse(world.sessionAttributes.containsKey(ApprovalExecution.SESSION_ATTR));
    }
}
