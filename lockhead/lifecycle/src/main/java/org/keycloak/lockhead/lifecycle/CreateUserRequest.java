package org.keycloak.lockhead.lifecycle;

import java.util.ArrayList;
import java.util.List;

/**
 * Body of {@code POST /admin/realms/{realm}/lockhead-lifecycle/users} (MH-21).
 * Dates are ISO dates ({@code 2027-03-31}) in the realm time zone.
 */
public class CreateUserRequest {

    /** {@code employee}, {@code contractor}, {@code consultant} or {@code privileged}. */
    public String accountType;
    public String firstName;
    public String lastName;
    /** Contact email, used for the activation email. */
    public String email;
    public String phone;
    /** Required; for a privileged account, the owner's {@code employee_id}. */
    public String employeeId;
    /** Code of the org unit; the account joins the {@code /org/...} group with this {@code org_unit_code}. */
    public String orgUnitCode;
    public String jobTitle;
    /** Required for contractors and consultants: an enabled employee of the org unit or a unit above it. */
    public String sponsorEmployeeId;
    /** Defaults to today. */
    public String startDate;
    /** Required for contractors and consultants. */
    public String expiresAt;
    /** Functional group paths ({@code /func/...}); org groups come from {@link #orgUnitCode}. */
    public List<String> groups = new ArrayList<>();
    /** Contract or request number and purpose, 20 to 500 characters. */
    public String justification;
}
