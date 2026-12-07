package org.keycloak.lockhead.events.admin;

import java.util.Arrays;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

class EventsAdminParametersTest {

    @Test
    void parsesTimes() {
        assertNull(LockheadEventsAdminResourceProviderFactory.time("from", " "));
        assertEquals(1700000000000L, LockheadEventsAdminResourceProviderFactory.time("from", "1700000000000"));
        assertEquals(1700000000000L, LockheadEventsAdminResourceProviderFactory.time("from", "2023-11-14T22:13:20Z"));
        assertEquals(1765065600000L, LockheadEventsAdminResourceProviderFactory.time("to", "2025-12-07"));
        // Building the 400 Problem Details response needs a JAX-RS runtime, which unit tests lack;
        // the response itself is checked against a running server.
        assertThrows(RuntimeException.class, () -> LockheadEventsAdminResourceProviderFactory.time("to", "yesterday"));
    }

    @Test
    void splitsRepeatedAndCommaSeparatedValues() {
        assertEquals(List.of("LOGIN", "LOGIN_ERROR", "LOGOUT"),
                LockheadEventsAdminResourceProviderFactory.split(Arrays.asList("LOGIN, LOGIN_ERROR", null, "LOGOUT", "")));
        assertEquals(List.of(), LockheadEventsAdminResourceProviderFactory.split(null));
    }

    @Test
    void csvQuotesAndDefusesFormulas() {
        AuthEventRepresentation row = new AuthEventRepresentation("id-1", 0L, "USER", "LOGIN", "SUCCESS", null,
                "user", "=HYPERLINK(\"http://evil\")", null, "203.0.113.7", "VN", "Hanoi", "Mozilla \"5\"", null,
                "none", Map.of("auth_method", "openid-connect"));
        String[] lines = EventsCsv.write(List.of(row)).split("\r\n");
        assertEquals(EventsCsv.HEADER, lines[0]);
        assertEquals("\"id-1\",\"1970-01-01T00:00:00Z\",\"USER\",\"LOGIN\",\"SUCCESS\",,\"user\","
                + "\"'=HYPERLINK(\"\"http://evil\"\")\",,\"203.0.113.7\",\"VN\",\"Hanoi\",\"Mozilla \"\"5\"\"\",,"
                + "\"none\",\"auth_method=openid-connect\"", lines[1]);
    }
}
