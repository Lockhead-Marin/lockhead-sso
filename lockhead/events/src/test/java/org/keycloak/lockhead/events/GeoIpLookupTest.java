package org.keycloak.lockhead.events;

import java.nio.file.Path;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class GeoIpLookupTest {

    @TempDir
    Path dir;

    @Test
    void looksUpCountryAndCityFromFixture() throws Exception {
        Path db = new MmdbFixture()
                .add("203.0.113.0", 24, "VN", "Hanoi")
                .add("198.51.100.0", 24, "JP", "Tokyo")
                .write(dir.resolve("city.mmdb"));
        try (GeoIpLookup geo = GeoIpLookup.open(db.toString())) {
            assertTrue(geo.isEnabled());
            assertEquals(new GeoIpLookup.Location("VN", "Hanoi"), geo.lookup("203.0.113.7"));
            assertEquals(new GeoIpLookup.Location("JP", "Tokyo"), geo.lookup("198.51.100.200"));
            assertEquals(GeoIpLookup.Location.UNKNOWN, geo.lookup("192.0.2.1"));
            assertEquals(GeoIpLookup.Location.UNKNOWN, geo.lookup("10.1.2.3"));
            assertEquals(GeoIpLookup.Location.UNKNOWN, geo.lookup("127.0.0.1"));
            assertEquals(GeoIpLookup.Location.UNKNOWN, geo.lookup("2001:db8::1"));
            assertEquals(GeoIpLookup.Location.UNKNOWN, geo.lookup("example.com"));
            assertEquals(GeoIpLookup.Location.UNKNOWN, geo.lookup(null));
        }
    }

    @Test
    void missingDatabaseDisablesLookup() throws Exception {
        try (GeoIpLookup geo = GeoIpLookup.open(dir.resolve("missing.mmdb").toString())) {
            assertFalse(geo.isEnabled());
            assertEquals(GeoIpLookup.Location.UNKNOWN, geo.lookup("203.0.113.7"));
        }
        assertFalse(GeoIpLookup.open(null).isEnabled());
    }
}
