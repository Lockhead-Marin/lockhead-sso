package org.keycloak.lockhead.lifecycle;

import java.time.Instant;
import java.util.List;
import java.util.Map;

import org.keycloak.lockhead.lifecycle.Fakes.MutableClock;
import org.keycloak.lockhead.lifecycle.Fakes.World;
import org.keycloak.models.credential.OTPCredentialModel;
import org.keycloak.models.credential.PasswordCredentialModel;
import org.keycloak.models.credential.WebAuthnCredentialModel;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class UserListingTest {

    private final World world = new World();
    private final MutableClock clock = new MutableClock(Instant.parse("2027-03-20T03:00:00Z"));
    private UserListing listing;

    @BeforeEach
    void setUp() {
        Fakes.FakeGroup fin = world.group("finance", null, "FIN");
        world.group("payroll", fin, "FIN-PAY");
        world.user("active.passkey").credential(PasswordCredentialModel.TYPE)
                .credential(WebAuthnCredentialModel.TYPE_PASSWORDLESS)
                .attribute(LifecycleAttributes.ORG_UNIT_CODE, "FIN").attribute(LifecycleAttributes.SOURCE, "manual");
        world.user("active.totp").credential(PasswordCredentialModel.TYPE).credential(OTPCredentialModel.TYPE)
                .attribute(LifecycleAttributes.ORG_UNIT_CODE, "FIN-PAY")
                .attribute(LifecycleAttributes.EXPIRES_AT, "2027-03-31");
        world.user("pending").attribute(LifecycleAttributes.ORG_UNIT_CODE, "IT");
        world.user("disabled").enabled = false;
        world.user("leaving").credential(PasswordCredentialModel.TYPE)
                .attribute(LifecycleAttributes.DEACTIVATION_AT, "2027-03-31T11:00:00Z");
        listing = new UserListing(world.session, world.realm, clock);
    }

    private static UserListing.Filter filter(String orgUnit, UserStatus status, UserStatus.Mfa mfa) {
        return new UserListing.Filter(null, orgUnit, null, status, mfa);
    }

    @Test
    void aggregatesStatusAndMfa() {
        List<UserListing.Row> rows = listing.rows(filter(null, null, null));

        assertEquals(List.of("active.passkey", "active.totp", "disabled", "leaving", "pending"),
                rows.stream().map(UserListing.Row::username).toList());
        assertEquals(List.of("active", "active", "disabled", "pending-deactivation", "pending-activation"),
                rows.stream().map(UserListing.Row::status).toList());
        assertEquals(List.of("passkey", "totp", "none", "none", "none"),
                rows.stream().map(UserListing.Row::mfa).toList());
        assertTrue(rows.get(1).warnings().contains("expires-soon"));
        assertTrue(rows.get(3).warnings().contains("no-mfa") == false);
    }

    @Test
    void filtersByOrgUnitIncludingSubUnitsStatusAndMfa() {
        assertEquals(2, listing.rows(filter("FIN", null, null)).size());
        assertEquals(1, listing.rows(filter(null, UserStatus.PENDING_ACTIVATION, null)).size());
        assertEquals(1, listing.rows(filter(null, null, UserStatus.Mfa.TOTP)).size());
    }

    @Test
    void statsCountEveryStatus() {
        Map<String, Integer> stats = listing.stats();
        assertEquals(5, stats.get("total"));
        assertEquals(2, stats.get("active"));
        assertEquals(1, stats.get("disabled"));
        assertEquals(0, stats.get("archived"));
    }

    @Test
    void pages() {
        UserListing.Page page = listing.page(filter(null, null, null), 2, 2);
        assertEquals(5, page.total());
        assertEquals(List.of("disabled", "leaving"), page.users().stream().map(UserListing.Row::username).toList());
    }

    @Test
    void csvQuotesAndNeutralisesFormulas() {
        assertEquals("\"'=cmd()\"", UserListing.cell("=cmd()"));
        assertEquals("\"a,b\"", UserListing.cell("a,b"));
        assertEquals("plain", UserListing.cell("plain"));
        String csv = UserListing.csv(listing.rows(filter("FIN-PAY", null, null)));
        assertTrue(csv.startsWith("username,"));
        assertTrue(csv.contains("active.totp,"));
        assertTrue(!csv.contains("password"));
    }
}
