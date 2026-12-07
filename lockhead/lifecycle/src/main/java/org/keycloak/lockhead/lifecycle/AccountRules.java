package org.keycloak.lockhead.lifecycle;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.time.temporal.ChronoUnit;
import java.util.regex.Pattern;

import static org.keycloak.lockhead.lifecycle.LifecycleAttributes.ACCOUNT_TYPE;
import static org.keycloak.lockhead.lifecycle.LifecycleAttributes.EMPLOYEE_ID;
import static org.keycloak.lockhead.lifecycle.LifecycleAttributes.EXPIRES_AT;
import static org.keycloak.lockhead.lifecycle.LifecycleAttributes.ORG_UNIT_CODE;
import static org.keycloak.lockhead.lifecycle.LifecycleAttributes.SPONSOR_EMPLOYEE_ID;

/**
 * Checks of a create request that need no database (FR-SSO-06.01, 06.07, 06.11, MH-21).
 * Problems name the user attribute when there is one, else the request field.
 */
public final class AccountRules {

    public static final String FUNCTIONAL_GROUP_PREFIX = "/func/";
    public static final int JUSTIFICATION_MIN = 20;
    public static final int JUSTIFICATION_MAX = 500;
    public static final int FULL_NAME_MIN = 2;
    public static final int FULL_NAME_MAX = 80;

    private static final Pattern EMAIL = Pattern.compile("[^@\\s]+@[^@\\s]+\\.[^@\\s]+");

    private AccountRules() {
    }

    /** The validated request; dates parsed. */
    public record Checked(AccountType type, LocalDate startDate, LocalDate expiresAt) {
    }

    public static Checked check(CreateUserRequest request, LocalDate today) {
        if (request == null) {
            throw LifecycleProblem.invalid(null, "A request body is required");
        }
        AccountType type = AccountType.of(request.accountType)
                .filter(t -> t != AccountType.SERVICE)
                .orElseThrow(() -> LifecycleProblem.invalid(ACCOUNT_TYPE,
                        "account_type must be employee, contractor, consultant or privileged"));

        String fullName = (blankToEmpty(request.firstName) + " " + blankToEmpty(request.lastName)).strip();
        if (isBlank(request.firstName) || isBlank(request.lastName)) {
            throw LifecycleProblem.invalid(isBlank(request.firstName) ? "firstName" : "lastName",
                    "First and last name are required");
        }
        if (fullName.length() < FULL_NAME_MIN || fullName.length() > FULL_NAME_MAX) {
            throw LifecycleProblem.invalid("firstName", "The full name must have 2 to 80 characters");
        }
        if (isBlank(request.email) || !EMAIL.matcher(request.email.strip()).matches()) {
            throw LifecycleProblem.invalid("email", "A valid contact email is required for the activation email");
        }
        if (isBlank(request.employeeId) || request.employeeId.strip().length() > 20) {
            throw LifecycleProblem.invalid(EMPLOYEE_ID, "employee_id is required (at most 20 characters)");
        }
        if (type != AccountType.PRIVILEGED && isBlank(request.orgUnitCode)) {
            throw LifecycleProblem.invalid(ORG_UNIT_CODE, "org_unit_code is required");
        }
        String justification = blankToEmpty(request.justification).strip();
        if (justification.length() < JUSTIFICATION_MIN || justification.length() > JUSTIFICATION_MAX) {
            throw LifecycleProblem.invalid("justification", "The justification must have 20 to 500 characters");
        }
        if (request.groups != null) {
            for (String group : request.groups) {
                if (group == null || !group.startsWith(FUNCTIONAL_GROUP_PREFIX)) {
                    throw LifecycleProblem.invalid("groups",
                            "Only functional groups (/func/...) can be chosen; org groups come from the org unit");
                }
            }
        }

        LocalDate start = isBlank(request.startDate) ? today : parse(request.startDate, "startDate");
        LocalDate expires = isBlank(request.expiresAt) ? null : parse(request.expiresAt, EXPIRES_AT);

        if (type.fixedTerm()) {
            if (isBlank(request.sponsorEmployeeId)) {
                throw LifecycleProblem.invalid(SPONSOR_EMPLOYEE_ID,
                        "A sponsor is required for " + type.value() + " accounts");
            }
            if (expires == null) {
                throw LifecycleProblem.invalid(EXPIRES_AT, "expires_at is required for " + type.value() + " accounts");
            }
            if (ChronoUnit.DAYS.between(start, expires) > type.maxDays()) {
                throw LifecycleProblem.invalid(EXPIRES_AT, "expires_at must be at most " + type.maxDays()
                        + " days after the start date for " + type.value() + " accounts");
            }
        }
        if (expires != null && (expires.isBefore(today) || expires.isBefore(start))) {
            throw LifecycleProblem.invalid(EXPIRES_AT, "expires_at must not be before today or the start date");
        }
        return new Checked(type, start, expires);
    }

    public static LocalDate parse(String value, String field) {
        try {
            return LocalDate.parse(value.strip());
        } catch (DateTimeParseException e) {
            throw LifecycleProblem.invalid(field, field + " must be an ISO date such as 2027-03-31");
        }
    }

    static boolean isBlank(String value) {
        return value == null || value.isBlank();
    }

    private static String blankToEmpty(String value) {
        return value == null ? "" : value;
    }
}
