package org.keycloak.lockhead.clients;

import java.net.ConnectException;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * FR-SSO-08.07: probe results visible through the MH-34 list API, failing URLs showing their status codes.
 */
class BackChannelProbeListTest {

    private final Fakes.World world = new Fakes.World();
    private final Fakes.MutableClock clock = new Fakes.MutableClock(Instant.parse("2026-12-07T09:00:00Z"));

    @Test
    void probeResultsVisibleThroughListApiWithStatusCodes() throws Exception {
        Fakes.FakeClient healthy = confidentialClient("payroll-uat", "https://payroll.example/logout/backchannel");
        Fakes.FakeClient broken = confidentialClient("portal-uat", "https://portal.example/logout/backchannel");
        Fakes.FakeClient spa = world.client("mobile-uat");
        spa.attribute(ClientAttributes.ENVIRONMENT, "uat");
        world.client("account-console");
        BackChannelLogoutProbe.UrlProber prober = uri -> switch (uri.getHost()) {
            case "payroll.example" -> 200;
            case "portal.example" -> 503;
            default -> throw new IllegalStateException("unexpected probe " + uri);
        };

        BackChannelLogoutProbe.ProbeSummary summary = new BackChannelLogoutProbe(clock, prober).run(world.realm);

        assertEquals(2, summary.checked());
        assertEquals(1, summary.healthy());
        assertEquals(1, summary.failed());

        ClientCatalog catalog = new ClientCatalog(world.session, world.realm, clock);
        List<ClientCatalog.ClientSummary> rows =
                catalog.list(null).stream().collect(Collectors.toList());
        assertEquals(3, rows.size());

        Function<String, ClientCatalog.ClientSummary> byClientId =
                id -> rows.stream().filter(r -> id.equals(r.clientId())).findFirst().orElseThrow();

        ClientCatalog.ClientSummary healthyRow = byClientId.apply("payroll-uat");
        assertTrue(healthyRow.backchannelConfigured());
        assertTrue(healthyRow.backchannelHealthy());
        assertEquals(200, healthyRow.backchannelLastStatus());
        assertEquals(0, healthyRow.backchannelErrorCount());
        assertNotNull(healthyRow.backchannelLastCheckedAt());

        ClientCatalog.ClientSummary failingRow = byClientId.apply("portal-uat");
        assertFalse(failingRow.backchannelHealthy());
        assertEquals(503, failingRow.backchannelLastStatus());
        assertEquals(1, failingRow.backchannelErrorCount());
        assertEquals(clock.instant().toString(), failingRow.backchannelLastCheckedAt());

        assertFalse(byClientId.apply("mobile-uat").backchannelConfigured());

        ClientCatalog.CatalogStats stats = catalog.stats();
        assertEquals(1, stats.backChannelErrors24h());
        assertEquals(List.of("portal-uat"), stats.failingBackChannelClients());

        ClientCatalog.ClientDetail detail = catalog.detail(broken.model);
        assertEquals(503, detail.backchannelLastStatus());
        assertFalse(detail.backchannelHealthy());
        assertEquals("503", broken.attributes.get(ClientAttributes.BACKCHANNEL_LAST_STATUS));
    }

    @Test
    void networkErrorStoresZeroAndCountsOnlyInside24hWindow() throws Exception {
        Fakes.FakeClient unreachable = confidentialClient("legacy-uat", "https://legacy.example/logout/backchannel");
        BackChannelLogoutProbe.UrlProber failing = uri -> {
            throw new ConnectException("down");
        };
        BackChannelLogoutProbe probe = new BackChannelLogoutProbe(clock, failing);

        probe.probeClient(unreachable.model);
        clock.plus(Duration.ofHours(2));
        probe.probeClient(unreachable.model);
        ClientCatalog catalog = new ClientCatalog(world.session, world.realm, clock);

        ClientCatalog.ClientSummary row = catalog.list(null).get(0);

        assertEquals(0, row.backchannelLastStatus());
        assertFalse(row.backchannelHealthy());
        assertEquals(2, row.backchannelErrorCount());

        clock.plus(Duration.ofHours(25));
        ClientCatalog.ClientSummary window = catalog.toSummary(unreachable.model);
        assertEquals(0, window.backchannelErrorCount());
    }

    private Fakes.FakeClient confidentialClient(String clientId, String backchannelUrl) {
        Fakes.FakeClient client = world.client(clientId);
        client.attribute(ClientAttributes.ENVIRONMENT, "uat");
        client.attribute(ClientAttributes.BACKCHANNEL_LOGOUT_URL, backchannelUrl);
        return client;
    }
}
