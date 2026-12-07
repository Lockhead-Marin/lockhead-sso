package org.keycloak.lockhead.lifecycle;

import java.time.LocalDate;
import java.util.List;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class AccountRulesTest {

    private static final LocalDate TODAY = LocalDate.of(2027, 1, 10);

    private static CreateUserRequest request(String type) {
        CreateUserRequest request = new CreateUserRequest();
        request.accountType = type;
        request.firstName = "An";
        request.lastName = "Nguyen";
        request.email = "an@example.test";
        request.employeeId = "E1";
        request.orgUnitCode = "FIN";
        request.justification = "Contract HD-2027-001 for payroll";
        return request;
    }

    private static String field(CreateUserRequest request) {
        return assertThrows(LifecycleProblem.class, () -> AccountRules.check(request, TODAY)).field();
    }

    @Test
    void employeeNeedsNoSponsorOrExpiry() {
        AccountRules.Checked checked = AccountRules.check(request("employee"), TODAY);
        assertEquals(AccountType.EMPLOYEE, checked.type());
        assertEquals(TODAY, checked.startDate());
    }

    @Test
    void consultantIsLimitedTo90Days() {
        CreateUserRequest request = request("consultant");
        request.sponsorEmployeeId = "E100";
        request.expiresAt = TODAY.plusDays(90).toString();
        assertDoesNotThrow(() -> AccountRules.check(request, TODAY));

        request.expiresAt = TODAY.plusDays(91).toString();
        assertEquals("expires_at", field(request));
    }

    @Test
    void contractorIsLimitedTo180DaysFromTheStartDate() {
        CreateUserRequest request = request("contractor");
        request.sponsorEmployeeId = "E100";
        request.startDate = "2027-02-01";
        request.expiresAt = "2027-07-31"; // 180 days after the start
        assertDoesNotThrow(() -> AccountRules.check(request, TODAY));

        request.expiresAt = "2027-08-01";
        assertEquals("expires_at", field(request));
    }

    @Test
    void fixedTermNeedsSponsorThenExpiry() {
        CreateUserRequest request = request("contractor");
        assertEquals("sponsor_employee_id", field(request));
        request.sponsorEmployeeId = "E100";
        assertEquals("expires_at", field(request));
    }

    @Test
    void pastExpiryIsRefused() {
        CreateUserRequest request = request("employee");
        request.expiresAt = "2027-01-09";
        assertEquals("expires_at", field(request));
    }

    @Test
    void fieldsAreChecked() {
        CreateUserRequest request = request("service");
        assertEquals("account_type", field(request));

        request = request("employee");
        request.justification = "too short";
        assertEquals("justification", field(request));

        request = request("employee");
        request.groups = List.of("/org/finance");
        assertEquals("groups", field(request));

        request = request("employee");
        request.email = "not-an-email";
        assertEquals("email", field(request));

        request = request("employee");
        request.employeeId = "";
        assertEquals("employee_id", field(request));

        request = request("employee");
        request.expiresAt = "31/03/2027";
        assertEquals("expires_at", field(request));
    }
}
