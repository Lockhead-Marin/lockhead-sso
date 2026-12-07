package org.keycloak.lockhead.passwordpolicy;

import java.text.Normalizer;

import org.keycloak.lockhead.passwordpolicy.Fakes.FakeEnv;
import org.keycloak.lockhead.passwordpolicy.Fakes.FakeUser;
import org.keycloak.models.RealmModel;
import org.keycloak.models.UserModel;
import org.keycloak.policy.PolicyError;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class NotNamePasswordPolicyProviderTest {

    private final NotNamePasswordPolicyProvider provider = new NotNamePasswordPolicyProvider(null);

    private static FakeUser user(String firstName, String lastName) {
        FakeUser user = new FakeUser("user1", firstName, lastName);
        user.email = "user1@example.org";
        return user;
    }

    @Test
    void rejectsNgocPasswordForTranBaoNgoc() {
        PolicyError error = provider.validate((RealmModel) null, user("Bảo Ngọc", "Trần").model, "Ngoc2024!!xyz");
        assertNotNull(error);
        assertEquals(NotNamePasswordPolicyProvider.ERROR_MESSAGE, error.getMessage());
    }

    @Test
    void rejectsNgocForEveryNameFieldSplit() {
        assertNotNull(provider.validate((RealmModel) null, user("Ngọc", "Trần Bảo").model, "Ngoc2024!!xyz"));
        // The assertions below cover the splits the code must reject.
        assertTrue(NotNamePasswordPolicyProvider.containsName("Ngoc2024!!xyz", user("Ngọc", "Trần Bảo").model));
        assertTrue(NotNamePasswordPolicyProvider.containsName("Ngoc2024!!xyz", user("Bảo Ngọc", "Trần").model));
        assertTrue(NotNamePasswordPolicyProvider.containsName("Ngoc2024!!xyz", user("Trần Bảo Ngọc", null).model));
        assertTrue(NotNamePasswordPolicyProvider.containsName("Ngoc2024!!xyz", user(null, "Trần Bảo Ngọc").model));
        assertTrue(NotNamePasswordPolicyProvider.containsName("Ngoc2024!!xyz", user("Trần", "Ngọc").model));
    }

    @Test
    void rejectsCaseAndDiacriticInsensitiveVariants() {
        UserModel user = user("Bảo Ngọc", "Trần").model;
        assertTrue(NotNamePasswordPolicyProvider.containsName("NGOC2024!!xyz", user));
        assertTrue(NotNamePasswordPolicyProvider.containsName("ngọc2024!!xyz", user));
        assertTrue(NotNamePasswordPolicyProvider.containsName("NGỌC2024!!xyz", user));
        assertTrue(NotNamePasswordPolicyProvider.containsName(
                Normalizer.normalize("NGỌC2024!!xyz", Normalizer.Form.NFD), user));
        assertTrue(NotNamePasswordPolicyProvider.containsName("TraN-BaO!2026ngoc", user));
        assertNotNull(provider.validate((RealmModel) null, user, "NGOC2024!!xyz"));
    }

    @Test
    void rejectsDottedD() {
        UserModel user = user("Đức Anh", "Lê").model;
        assertTrue(NotNamePasswordPolicyProvider.containsName("Duc2024!!zztop", user));
        assertTrue(NotNamePasswordPolicyProvider.containsName("Đức2024!!zztop", user));
        assertTrue(NotNamePasswordPolicyProvider.containsName("đuc#2024!zztop", user));
        assertNotNull(provider.validate((RealmModel) null, user, "ĐucAnh2024!zztop"));
    }

    @Test
    void rejectsFullNameWithAndWithoutSeparators() {
        UserModel user = user("Bảo Ngọc", "Trần").model;
        assertTrue(NotNamePasswordPolicyProvider.containsName("xtranbaongoc2024!!", user));
        assertTrue(NotNamePasswordPolicyProvider.containsName("Tran Bao Ngoc2024!!", user));
        assertTrue(NotNamePasswordPolicyProvider.containsName("TranBaoNgoc2024!!", user));
        assertTrue(NotNamePasswordPolicyProvider.containsName("ngocbao.tran@2026x!", user));
    }

    @Test
    void rejectsFullNameFromAttributes() {
        assertTrue(NotNamePasswordPolicyProvider.containsName("Ngoc2024!!xyz",
                user(null, null).attribute("full_name", "Trần Bảo Ngọc").model));
        assertTrue(NotNamePasswordPolicyProvider.containsName("Ngoc2024!!xyz",
                user(null, null).attribute("fullName", "Trần Bảo Ngọc").model));
    }

    @Test
    void acceptsUnrelatedPasswords() {
        UserModel user = user("Bảo Ngọc", "Trần").model;
        assertNull(provider.validate((RealmModel) null, user, "Zq71!vRm#Sun942"));
        assertNull(provider.validate((RealmModel) null, user, "Flamingo!River42"));
        assertNull(provider.validate((RealmModel) null, user, "9001-Moon-Silo-aloe"));
    }

    @Test
    void handlesNullAndShortNamesSafely() {
        assertNull(provider.validate((RealmModel) null, user(null, null).model, "AnyPassword!2024"));
        assertNull(provider.validate((RealmModel) null, user("", "   ").model, "AnyPassword!2024"));
        assertNull(provider.validate((RealmModel) null, user("A", "B").model, "Anna!Sunrise2099a"));
        assertNull(provider.validate((RealmModel) null, null, null));
        assertFalse(NotNamePasswordPolicyProvider.containsName(null, user("Ngọc", "Trần").model));
        assertFalse(NotNamePasswordPolicyProvider.containsName("Ngoc2024!!xyz", null));
        assertTrue(NotNamePasswordPolicyProvider.containsName("Nina2024!xyz", user("Na", null).model));
    }

    @Test
    void usernameValidationUsesStoredUserWhenFound() {
        FakeEnv env = new FakeEnv();
        env.user("ngocnb", "Bảo Ngọc", "Trần");

        NotNamePasswordPolicyProvider withSession = new NotNamePasswordPolicyProvider(env.session);
        PolicyError error = withSession.validate("ngocnb", "Ngoc2024!!xyz");
        assertNotNull(error);
        assertNull(withSession.validate("ngocnb", "Zq71!vRm#Sun942"));
    }

    @Test
    void usernameValidationFallsBackToUsernameTokens() {
        NotNamePasswordPolicyProvider noSession = new NotNamePasswordPolicyProvider(null);
        PolicyError error = noSession.validate("baongoc", "xBaongoc2024!!z");
        assertNotNull(error);
        assertNull(noSession.validate("baongoc", "Zq71!vRm#Sun942"));
        assertNull(noSession.validate(null, "Zq71!vRm#Sun942"));
        assertNull(noSession.validate("baongoc", null));
    }

    @Test
    void normalizeFoldsDiacriticsAndDottedD() {
        assertEquals("tran bao ngoc ", NotNamePasswordPolicyProvider.normalize("Trần Bảo Ngọc "));
        assertEquals("duc anh", NotNamePasswordPolicyProvider.normalize("Đức Anh"));
        assertEquals("duc anh", NotNamePasswordPolicyProvider.normalize("đức ANH"));
        assertEquals(NotNamePasswordPolicyProvider.normalize("Trần Bảo Ngọc"),
                NotNamePasswordPolicyProvider.normalize(
                        Normalizer.normalize("Trần Bảo Ngọc", Normalizer.Form.NFD)));
        assertEquals("", NotNamePasswordPolicyProvider.normalize(null));
    }
}
