package org.keycloak.lockhead.passwordpolicy;

import java.util.Set;

import org.keycloak.policy.PolicyError;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class BreachedPasswordPolicyProviderTest {

    private final BreachedPasswordPolicyProviderFactory factory = new BreachedPasswordPolicyProviderFactory();
    private final BreachedPasswordPolicyProvider provider = new BreachedPasswordPolicyProvider(factory);

    @Test
    void rejectsKnownCommonPasswordsFromTheGlobalList() {
        for (String breached : new String[] { "123456", "password", "qwerty", "letmein" }) {
            assertTrue(factory.isBreached(breached));
            PolicyError error = provider.validate("someone", breached);
            assertNotNull(error);
            assertEquals(BreachedPasswordPolicyProvider.ERROR_MESSAGE, error.getMessage());
        }
    }

    @Test
    void rejectsKnownCommonPasswordsFromTheVietnameseList() {
        for (String breached : new String[] { "matkhau123", "anhyeuem", "khongbiet", "matkhau@2024" }) {
            assertTrue(factory.isBreached(breached));
            assertNotNull(provider.validate("someone", breached));
        }
    }

    @Test
    void rejectsVietnamesePasswordsRegardlessOfCaseAndDiacritics() {
        assertTrue(factory.isBreached("MATKHAU123"));
        assertTrue(factory.isBreached("MậtKhẩu@123"));
        assertTrue(factory.isBreached("AnhYeuEm123"));
        assertTrue(BreachedPasswordPolicyProviderFactory.isBreachedPassword("PASSWORD"));
    }

    @Test
    void acceptsPasswordsOutsideTheLists() {
        assertFalse(factory.isBreached("Zq71!vRm#Sun942"));
        assertFalse(factory.isBreached("Flamingo!River42"));
        assertFalse(BreachedPasswordPolicyProviderFactory.isBreachedPassword("9001-Moon-Silo-aloe"));
        assertNull(provider.validate("someone", "Zq71!vRm#Sun942"));
    }

    @Test
    void handlesNullAndEmptySafely() {
        assertFalse(factory.isBreached(null));
        assertFalse(factory.isBreached(""));
        assertNull(provider.validate("someone", null));
        assertNull(provider.validate("someone", ""));
    }

    @Test
    void customListReplacesThePackagedLists() {
        BreachedPasswordPolicyProviderFactory custom = new BreachedPasswordPolicyProviderFactory(
                Set.of("internal-default"));
        assertTrue(custom.isBreached("Internal-Default"));
        assertFalse(custom.isBreached("password"));
        assertEquals(1, custom.getLoadedPasswordCount());
    }

    @Test
    void loadsThePackagedLists() {
        assertTrue(factory.getLoadedPasswordCount() > 99_000);
        assertEquals("lockhead-breached-password", factory.getId());
        assertEquals("lockhead-breached-password", BreachedPasswordPolicyProviderFactory.ID);
    }
}
