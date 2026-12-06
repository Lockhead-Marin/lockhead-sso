package org.keycloak.lockhead.common.admin;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AdminActionTest {

    @Test
    void reasonMustNotBeBlank() {
        assertFalse(AdminAction.isValidReason(null));
        assertFalse(AdminAction.isValidReason(""));
        assertFalse(AdminAction.isValidReason(" \t"));
        assertTrue(AdminAction.isValidReason("ticket 42"));
    }

    @Test
    void resourceTypeIsRequiredBeforeAnythingIsRecorded() {
        assertThrows(IllegalStateException.class, () -> AdminAction.of(null).reason("ticket 42").validate());
    }
}
