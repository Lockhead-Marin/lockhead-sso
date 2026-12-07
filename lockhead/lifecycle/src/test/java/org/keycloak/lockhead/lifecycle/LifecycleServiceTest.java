package org.keycloak.lockhead.lifecycle;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

import org.keycloak.lockhead.lifecycle.Fakes.FakeGroup;
import org.keycloak.lockhead.lifecycle.Fakes.FakeUser;
import org.keycloak.lockhead.lifecycle.Fakes.MutableClock;
import org.keycloak.lockhead.lifecycle.Fakes.World;
import org.keycloak.models.UserModel;
import org.keycloak.models.credential.OTPCredentialModel;
import org.keycloak.models.credential.PasswordCredentialModel;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class LifecycleServiceTest {

    private final World world = new World();
    private final MutableClock clock = new MutableClock(Instant.parse("2027-01-10T03:00:00Z"));
    private final List<String> activationSentTo = new ArrayList<>();
    private FakeGroup finance;
    private FakeGroup payroll;
    private FakeGroup it;

    @BeforeEach
    void setUp() {
        world.realmAttributes.put(LifecycleTime.REALM_ATTRIBUTE, "Asia/Ho_Chi_Minh");
        FakeGroup org = world.group("org", null, null);
        finance = world.group("finance", org, "FIN");
        payroll = world.group("payroll", finance, "FIN-PAY");
        it = world.group("it", org, "IT");
        FakeUser sponsor = world.user("binh.tran");
        sponsor.email = "binh.tran@example.test";
        sponsor.attribute(LifecycleAttributes.EMPLOYEE_ID, "E100")
                .attribute(LifecycleAttributes.ACCOUNT_TYPE, "employee")
                .attribute(LifecycleAttributes.ORG_UNIT_CODE, "FIN")
                .attribute(LifecycleAttributes.PHONE, "+84 90 000 0001");
    }

    private LifecycleService service() {
        return new LifecycleService(world.session, world.realm, clock, world.creator(),
                (session, realm, user, recipient) -> activationSentTo.add(recipient.getUsername()));
    }

    private static CreateUserRequest contractor() {
        CreateUserRequest request = new CreateUserRequest();
        request.accountType = "contractor";
        request.firstName = "Lê";
        request.lastName = "Đức Anh";
        request.email = "anh.le@vendor.test";
        request.employeeId = "C200";
        request.orgUnitCode = "FIN-PAY";
        request.sponsorEmployeeId = "E100";
        request.expiresAt = "2027-07-09";
        request.justification = "Contract HD-2027-001, payroll migration";
        return request;
    }

    @Test
    void tcSso10ContractorWithoutSponsorIsRefused() {
        CreateUserRequest request = contractor();
        request.sponsorEmployeeId = null;

        LifecycleProblem problem = assertThrows(LifecycleProblem.class, () -> service().create(request));

        assertEquals(400, problem.status());
        assertEquals(LifecycleAttributes.SPONSOR_EMPLOYEE_ID, problem.field());
        assertEquals(1, world.users.size(), "nothing created");
        assertTrue(activationSentTo.isEmpty());
    }

    @Test
    void tcSso10ContractorWithSponsorIsCreatedPendingActivationAndEmailed() {
        LifecycleService.Created created = service().create(contractor());

        FakeUser user = world.byUsername("le.ducanh");
        assertEquals(user.id, created.user().getId());
        assertTrue(created.activationEmailSent());
        assertEquals(List.of("le.ducanh"), activationSentTo);
        assertEquals("manual", Fakes.first(user.attributes, LifecycleAttributes.SOURCE));
        assertEquals("contractor", Fakes.first(user.attributes, LifecycleAttributes.ACCOUNT_TYPE));
        assertEquals("2027-07-09", Fakes.first(user.attributes, LifecycleAttributes.EXPIRES_AT));
        assertEquals("E100", Fakes.first(user.attributes, LifecycleAttributes.SPONSOR_EMPLOYEE_ID));
        assertTrue(user.enabled);
        assertTrue(user.requiredActions.containsAll(LifecycleService.ACTIVATION_ACTIONS));
        assertEquals(List.of(payroll.model), List.copyOf(user.groups));
        assertEquals(UserStatus.PENDING_ACTIVATION,
                UserStatus.of(user.model, UserStatus.credentialTypes(user.model), null, clock.instant()));
    }

    @Test
    void contractorExpiryAbove180DaysIsRefused() {
        CreateUserRequest request = contractor();
        request.expiresAt = "2027-07-10"; // 181 days after 2027-01-10

        LifecycleProblem problem = assertThrows(LifecycleProblem.class, () -> service().create(request));

        assertEquals(LifecycleAttributes.EXPIRES_AT, problem.field());
    }

    @Test
    void duplicateEmailNamesTheField() {
        CreateUserRequest request = contractor();
        request.email = "Binh.Tran@example.test";

        LifecycleProblem problem = assertThrows(LifecycleProblem.class, () -> service().create(request));

        assertEquals(409, problem.status());
        assertEquals("email", problem.field());
        assertEquals("email", problem.body().get("field"));
        assertEquals("urn:lockhead:problem:duplicate", problem.body().get("type"));
    }

    @Test
    void duplicateEmployeeIdNamesTheField() {
        CreateUserRequest request = contractor();
        request.employeeId = "E100";

        LifecycleProblem problem = assertThrows(LifecycleProblem.class, () -> service().create(request));

        assertEquals(409, problem.status());
        assertEquals(LifecycleAttributes.EMPLOYEE_ID, problem.field());
    }

    @Test
    void duplicatePhoneNamesTheField() {
        CreateUserRequest request = contractor();
        request.phone = "+84 90 000 0001";

        LifecycleProblem problem = assertThrows(LifecycleProblem.class, () -> service().create(request));

        assertEquals(LifecycleAttributes.PHONE, problem.field());
    }

    @Test
    void sponsorMustBelongToTheUnitOrAbove() {
        CreateUserRequest request = contractor();
        request.orgUnitCode = "IT";

        LifecycleProblem problem = assertThrows(LifecycleProblem.class, () -> service().create(request));

        assertEquals(LifecycleAttributes.SPONSOR_EMPLOYEE_ID, problem.field());
    }

    @Test
    void disabledSponsorIsRefused() {
        world.byUsername("binh.tran").enabled = false;

        LifecycleProblem problem = assertThrows(LifecycleProblem.class, () -> service().create(contractor()));

        assertEquals(LifecycleAttributes.SPONSOR_EMPLOYEE_ID, problem.field());
    }

    @Test
    void unknownOrgUnitIsRefused() {
        CreateUserRequest request = contractor();
        request.orgUnitCode = "NOPE";

        LifecycleProblem problem = assertThrows(LifecycleProblem.class, () -> service().create(request));

        assertEquals(LifecycleAttributes.ORG_UNIT_CODE, problem.field());
    }

    @Test
    void usernamePatternComesFromTheRealmAndCollisionsGetANumber() {
        world.realmAttributes.put(UsernameGenerator.REALM_ATTRIBUTE, "{f}{last}");
        world.user("lducanh");

        service().create(contractor());

        assertEquals("C200", Fakes.first(world.byUsername("lducanh2").attributes, LifecycleAttributes.EMPLOYEE_ID));
    }

    @Test
    void privilegedAccountIsLinkedToTheOwnersEmployeeIdAndMailedToTheOwner() {
        CreateUserRequest request = new CreateUserRequest();
        request.accountType = "privileged";
        request.firstName = "Bình";
        request.lastName = "Trần";
        request.email = "ignored@example.test";
        request.employeeId = "E100";
        request.justification = "Administrator account, ticket IAM-42";

        service().create(request);

        FakeUser admin = world.byUsername("adm-binh.tran");
        assertNull(admin.email, "privileged accounts are never used for email");
        assertEquals("E100", Fakes.first(admin.attributes, LifecycleAttributes.EMPLOYEE_ID));
        assertEquals("FIN", Fakes.first(admin.attributes, LifecycleAttributes.ORG_UNIT_CODE));
        assertEquals(List.of("binh.tran"), activationSentTo);

        LifecycleProblem second = assertThrows(LifecycleProblem.class, () -> service().create(request));
        assertEquals(409, second.status());
        assertEquals(LifecycleAttributes.EMPLOYEE_ID, second.field());
    }

    @Test
    void privilegedAccountNeedsAnExistingEmployee() {
        CreateUserRequest request = new CreateUserRequest();
        request.accountType = "privileged";
        request.firstName = "No";
        request.lastName = "Body";
        request.email = "x@example.test";
        request.employeeId = "E999";
        request.justification = "Administrator account, ticket IAM-43";

        LifecycleProblem problem = assertThrows(LifecycleProblem.class, () -> service().create(request));

        assertEquals(LifecycleAttributes.EMPLOYEE_ID, problem.field());
    }

    @Test
    void rehireEnablesClearsStateAndForcesReEnrolment() {
        FakeUser user = world.user("an.nguyen");
        user.email = "an.nguyen@example.test";
        user.enabled = false;
        user.attribute(LifecycleAttributes.EMPLOYEE_ID, "E300")
                .attribute(LifecycleAttributes.ACCOUNT_TYPE, "employee")
                .attribute(LifecycleAttributes.DISABLED_AT, "2026-09-01T00:00:00Z")
                .attribute(LifecycleAttributes.ARCHIVED_AT, "2026-12-01T00:00:00Z")
                .credential(PasswordCredentialModel.TYPE)
                .credential(OTPCredentialModel.TYPE);

        assertTrue(service().reactivate(user.model, null, null));

        assertTrue(user.enabled);
        assertNull(Fakes.first(user.attributes, LifecycleAttributes.ARCHIVED_AT));
        assertNull(Fakes.first(user.attributes, LifecycleAttributes.DISABLED_AT));
        assertTrue(user.credentials.isEmpty());
        assertTrue(user.requiredActions.contains(UserModel.RequiredAction.UPDATE_PASSWORD.name()));
        assertTrue(user.requiredActions.contains(UserModel.RequiredAction.CONFIGURE_TOTP.name()));
        assertEquals(List.of("an.nguyen"), activationSentTo);
    }

    @Test
    void rehiringAContractorNeedsANewExpiry() {
        FakeUser user = world.user("c.old");
        user.enabled = false;
        user.attribute(LifecycleAttributes.ACCOUNT_TYPE, "contractor")
                .attribute(LifecycleAttributes.SPONSOR_EMPLOYEE_ID, "E100")
                .attribute(LifecycleAttributes.EXPIRES_AT, "2026-12-31");

        LifecycleProblem problem = assertThrows(LifecycleProblem.class,
                () -> service().reactivate(user.model, null, null));
        assertEquals(LifecycleAttributes.EXPIRES_AT, problem.field());
        assertFalse(user.enabled);

        service().reactivate(user.model, "2027-03-31", null);
        assertTrue(user.enabled);
    }

    @Test
    void activeAccountsCannotBeReactivated() {
        FakeUser user = world.byUsername("binh.tran");

        LifecycleProblem problem = assertThrows(LifecycleProblem.class,
                () -> service().reactivate(user.model, null, null));

        assertEquals(409, problem.status());
    }
}
