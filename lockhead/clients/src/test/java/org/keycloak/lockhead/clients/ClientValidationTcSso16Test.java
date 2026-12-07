package org.keycloak.lockhead.clients;

import java.time.Instant;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * TC-SSO-16: strict redirect URI rules with field errors per rejected value.
 */
class ClientValidationTcSso16Test {

    private final Fakes.World world = new Fakes.World();
    private final Fakes.MutableClock clock = new Fakes.MutableClock(Instant.parse("2026-12-07T09:00:00Z"));
    private final ClientValidation validation = new ClientValidation(world.session, world.realm, clock);

    @Test
    void wildcardRedirectUriRejectedWithFieldError() {
        ClientRegistrationRequest request = validUatRequest();
        request.redirectUris = List.of("https://portal-uat.example/*");

        ClientValidation.ValidationResult result = validation.validateForCreate(request);

        assertFalse(result.valid());
        assertTrue(result.errors().containsKey("redirectUris"));
        assertTrue(result.errors().get("redirectUris").contains("Wildcard"));
    }

    @Test
    void fragmentRedirectUriRejectedWithFieldError() {
        ClientRegistrationRequest request = validUatRequest();
        request.redirectUris = List.of("https://portal-uat.example/callback#token");

        ClientValidation.ValidationResult result = validation.validateForCreate(request);

        assertFalse(result.valid());
        assertTrue(result.errors().get("redirectUris").contains("Fragment"));
    }

    @Test
    void ipLiteralRedirectUriRejectedWithFieldError() {
        ClientRegistrationRequest request = validUatRequest();
        request.redirectUris = List.of("https://10.20.30.40/callback");

        ClientValidation.ValidationResult result = validation.validateForCreate(request);

        assertFalse(result.valid());
        assertTrue(result.errors().get("redirectUris").contains("IP literal"));
    }

    @Test
    void httpRedirectUriRejectedOutsideDevelopment() {
        ClientRegistrationRequest uat = validUatRequest();
        uat.redirectUris = List.of("http://portal-uat.example/callback");
        assertTrue(validation.validateForCreate(uat).errors().get("redirectUris").contains("HTTPS"));

        ClientRegistrationRequest localhostInUat = validUatRequest();
        localhostInUat.redirectUris = List.of("http://localhost:8080/callback");
        assertTrue(validation.validateForCreate(localhostInUat).errors().get("redirectUris")
                .contains("only allowed in development"));

        ClientRegistrationRequest dev = validUatRequest();
        dev.environment = "development";
        dev.redirectUris = List.of("http://localhost:8080/callback", "http://127.0.0.1:8080/callback");
        assertTrue(validation.validateForCreate(dev).valid());
    }

    @Test
    void uatClientMayNotUseRealmProductionDomain() {
        world.realmAttributes.put(ClientAttributes.REALM_PRODUCTION_DOMAINS, "lockhead.example");
        ClientRegistrationRequest request = validUatRequest();
        request.redirectUris = List.of("https://erp.lockhead.example/callback");

        ClientValidation.ValidationResult result = validation.validateForCreate(request);

        assertFalse(result.valid());
        assertTrue(result.errors().get("redirectUris").contains("production domain"));
    }

    @Test
    void uatClientMayNotReuseProductionClientUri() {
        Fakes.FakeClient hrProd = world.client("hr-prod");
        hrProd.attribute(ClientAttributes.ENVIRONMENT, "production");
        hrProd.redirectUris.add("https://hr.example/callback");
        ClientRegistrationRequest request = validUatRequest();
        request.redirectUris = List.of("https://hr.example/callback");

        ClientValidation.ValidationResult result = validation.validateForCreate(request);

        assertFalse(result.valid());
        assertTrue(result.errors().get("redirectUris").contains("production redirect URIs"));
    }

    @Test
    void validRequestPassesAndNullRequestFailsOnRequestField() {
        assertTrue(validation.validateForCreate(validUatRequest()).valid());

        ClientValidation.ValidationResult result = validation.validateForCreate(null);

        assertFalse(result.valid());
        assertTrue(result.errors().containsKey("request"));
    }

    @Test
    void implicitAndRopcFlagsArePolicyErrors() {
        ClientRegistrationRequest request = validUatRequest();
        request.implicitFlowEnabled = true;
        request.directAccessGrantsEnabled = true;

        Map<String, String> errors = validation.validateForCreate(request).errors();

        assertTrue(errors.get("implicitFlowEnabled").contains("Implicit flow is forbidden"));
        assertTrue(errors.get("directAccessGrantsEnabled").contains("ROPC"));
    }

    @Test
    void invalidHomeUrlCountsAsFieldError() {
        ClientRegistrationRequest request = validUatRequest();
        request.homeUrl = "http://portal-uat.example";

        Map<String, String> errors = validation.validateForCreate(request).errors();

        assertTrue(errors.containsKey("homeUrl"));
        assertNull(errors.get("redirectUris"));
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
        return request;
    }
}
