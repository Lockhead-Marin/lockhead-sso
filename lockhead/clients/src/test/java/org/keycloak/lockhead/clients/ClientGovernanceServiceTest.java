package org.keycloak.lockhead.clients;

import java.time.Instant;
import java.util.List;

import org.keycloak.models.ProtocolMapperModel;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * TC-SSO-16 correction path and LH-010 suspend rules, exercised on the governance service.
 */
class ClientGovernanceServiceTest {

    private final Fakes.World world = new Fakes.World();
    private final Fakes.MutableClock clock = new Fakes.MutableClock(Instant.parse("2026-12-07T09:00:00Z"));
    private final ClientGovernanceService service = new ClientGovernanceService(world.session, world.realm, clock);

    @Test
    void correctedClientCreatedWithSecureDefaultsAndAudienceMapper() {
        ClientGovernanceService.CreatedClient created = service.create(validUatRequest(), "admin");

        assertNotNull(created);
        Fakes.FakeClient client = world.byClientId("portal-uat");
        assertSame(client.model, created.client());
        assertTrue(client.enabled);
        assertEquals(ClientState.ACTIVE.value(), client.attributes.get(ClientAttributes.STATE));
        assertEquals("openid-connect", client.protocol);
        assertTrue(client.standardFlowEnabled);

        assertTrue(client.implicitFlowEnabled == false);
        assertFalse(client.directAccessGrantsEnabled);
        assertFalse(client.serviceAccountsEnabled);

        assertEquals("S256", client.attributes.get(ClientAttributes.PKCE_CODE_CHALLENGE_METHOD));
        assertEquals("true", client.attributes.get(ClientAttributes.USE_REFRESH_TOKENS));
        assertEquals("true", client.attributes.get(ClientAttributes.ROTATE_REFRESH_TOKENS));
        assertEquals("lockhead-aal2", client.attributes.get(ClientAttributes.MIN_ACR));
        assertEquals("uat", client.attributes.get(ClientAttributes.ENVIRONMENT));
        assertEquals("alice", client.attributes.get(ClientAttributes.OWNER_BUSINESS));
        assertEquals("bob", client.attributes.get(ClientAttributes.OWNER_TECH));

        ProtocolMapperModel mapper = client.mapperByName(ClientGovernanceService.AUDIENCE_MAPPER_NAME);
        assertNotNull(mapper);
        assertEquals(ClientGovernanceService.AUDIENCE_MAPPER_PROVIDER, mapper.getProtocolMapper());
        assertEquals("portal-uat", mapper.getConfig().get("included.client.audience"));

        assertNotNull(created.oneTimeSecret());
        assertNull(created.approvalTicket());
    }

    @Test
    void secretReturnedOnceAndOmittedFromLaterDetailAndList() {
        ClientGovernanceService.CreatedClient created = service.create(validUatRequest(), "admin");
        String secret = created.oneTimeSecret();
        Fakes.FakeClient client = world.byClientId("portal-uat");

        assertEquals(secret, client.secret);
        assertEquals("1", client.attributes.get(ClientAttributes.SECRET_VERSION));
        assertEquals(secret.substring(secret.length() - 4), client.attributes.get(ClientAttributes.SECRET_HINT));
        assertEquals(clock.instant().plus(ClientGovernanceService.SECRET_LIFETIME).toString(),
                created.secretExpiresAt().toString());

        ClientCatalog catalog = new ClientCatalog(world.session, world.realm, clock);
        ClientCatalog.ClientDetail detail = catalog.detail(client.model);
        ClientCatalog.ClientSummary summary = catalog.toSummary(client.model);

        assertFalse(detail.toString().contains(secret));
        assertFalse(summary.toString().contains(secret));
        assertEquals(secret.substring(secret.length() - 4), detail.secretHint());
        assertEquals(created.secretExpiresAt().toString(), detail.secretExpiresAt());
        assertEquals("1", detail.secretVersion());
    }

    @Test
    void defaultConfidentialAuthenticatorIsPrivateKeyJwt() {
        ClientRegistrationRequest request = validUatRequest();
        request.clientAuthenticatorType = null;
        ClientGovernanceService.CreatedClient created = service.create(request, "admin");

        assertEquals(ClientAttributes.AUTH_PRIVATE_KEY_JWT, created.client().getClientAuthenticatorType());
        assertNull(created.oneTimeSecret());
    }

    @Test
    void duplicateClientIdRejected() {
        service.create(validUatRequest(), "admin");

        ClientProblem problem = assertThrows(ClientProblem.class,
                () -> service.create(validUatRequest(), "admin"));

        assertEquals(409, problem.status());
        assertTrue(problem.errors().containsKey("clientId"));
    }

    @Test
    void suspendRequiresReason() {
        service.create(validUatRequest(), "admin");
        Fakes.FakeClient client = world.byClientId("portal-uat");

        ClientProblem blank = assertThrows(ClientProblem.class,
                () -> service.suspend(client.model, "  ", "admin"));
        assertEquals(400, blank.status());
        assertEquals("reason", blank.field());
        ClientProblem missing = assertThrows(ClientProblem.class,
                () -> service.suspend(client.model, null, "admin"));
        assertEquals("reason", missing.field());
    }

    @Test
    void suspendDisablesClientAndRevokesActiveSessions() {
        service.create(validUatRequest(), "admin");
        Fakes.FakeClient client = world.byClientId("portal-uat");
        Fakes.FakeUserSession first = world.onlineSession(client, world.user("alice"));
        Fakes.FakeUserSession second = world.onlineSession(client, world.user("bob"));
        Fakes.FakeUserSession offline = world.offlineSession(client, world.user("alice"));

        ClientGovernanceService.SuspendResult result =
                service.suspend(client.model, "ticket 42: tokens leaked to pastebin", "admin");

        assertEquals(ClientState.SUSPENDED.value(), result.state());
        assertFalse(result.enabled());
        assertEquals(3, result.revokedSessions());
        assertFalse(client.enabled);
        assertEquals(ClientState.SUSPENDED.value(), client.attributes.get(ClientAttributes.STATE));
        assertEquals("ticket 42: tokens leaked to pastebin",
                client.attributes.get(ClientAttributes.SUSPENDED_REASON));
        assertEquals("admin", client.attributes.get(ClientAttributes.SUSPENDED_BY));
        assertEquals(clock.instant().toString(), client.attributes.get(ClientAttributes.SUSPENDED_AT));

        assertTrue(first.removed);
        assertTrue(second.removed);
        assertTrue(offline.removed);
        assertEquals(3, world.removedSessions.size());
        assertEquals(0, world.sessions.stream().filter(s -> !s.removed).count());
    }

    private ClientRegistrationRequest validUatRequest() {
        world.user("alice");
        world.user("bob");
        ClientRegistrationRequest request = new ClientRegistrationRequest();
        request.clientId = "portal-uat";
        request.name = "Portal UAT";
        request.appType = "server_web";
        request.environment = "uat";
        request.homeUrl = "https://portal-uat.example";
        request.ownerBusiness = "alice";
        request.ownerTech = "bob";
        request.redirectUris = List.of("https://portal-uat.example/callback");
        request.backchannelLogoutUrl = "https://portal-uat.example/backchannel-logout";
        request.clientAuthenticatorType = "client-secret";
        return request;
    }
}
