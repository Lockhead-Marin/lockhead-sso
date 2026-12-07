package org.keycloak.lockhead.lifecycle;

import java.util.Set;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class UsernameGeneratorTest {

    @Test
    void removesVietnameseDiacritics() {
        assertEquals("duc.nguyenvan",
                UsernameGenerator.generate(null, "Đức", "Nguyễn Văn", "E1", u -> false));
    }

    @Test
    void appliesPlaceholders() {
        assertEquals("anguyen.e100", UsernameGenerator.generate("{f}{last}.{employee_id}", "An", "Nguyen", "E-100",
                u -> false));
    }

    @Test
    void appendsANumberWhenTaken() {
        Set<String> taken = Set.of("an.nguyen", "an.nguyen2");
        assertEquals("an.nguyen3", UsernameGenerator.generate(null, "An", "Nguyen", "E1", taken::contains));
    }

    @Test
    void privilegedAccountsArePrefixed() {
        assertEquals("adm-an.nguyen", UsernameGenerator.privileged("an.nguyen", u -> false));
    }
}
