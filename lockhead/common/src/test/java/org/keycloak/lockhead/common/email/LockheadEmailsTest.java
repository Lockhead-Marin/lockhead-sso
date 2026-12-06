package org.keycloak.lockhead.common.email;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class LockheadEmailsTest {

    @Test
    void mapsTemplateIdToSubjectKeyAndBody() {
        assertEquals("lockheadNewDeviceSubject", LockheadEmails.subjectKey("lockhead-new-device"));
        assertEquals("lockhead-new-device.ftl", LockheadEmails.bodyTemplate("lockhead-new-device"));
        assertEquals("passwordResetSubject", LockheadEmails.subjectKey("password-reset"));
    }

    @Test
    void rejectsInvalidTemplateIds() {
        for (String id : new String[] { null, "", "../x", "Lockhead-x", "a--b", "a-", "a.ftl" }) {
            assertThrows(IllegalArgumentException.class, () -> LockheadEmails.bodyTemplate(id), String.valueOf(id));
        }
    }
}
