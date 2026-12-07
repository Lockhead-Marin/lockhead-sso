package org.keycloak.lockhead.groups;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.keycloak.lockhead.groups.Fakes.RecordingHook;
import static org.keycloak.lockhead.groups.Fakes.first;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * TC-SSO-13 (rewritten): moving a user to the accounting unit updates {@code org_unit_code} and adds them to
 * {@code /func/passkey-required} by rule; moving them out removes the rule-derived membership.
 */
class TcSso13OrgMoveRuleTest {

    private final Fakes.World world = new Fakes.World();
    private final Fakes.MutableClock clock = new Fakes.MutableClock(java.time.Instant.parse("2027-03-01T08:00:00Z"));
    private final RecordingHook hook = new RecordingHook();
    private GroupService service;

    @BeforeEach
    void setUp() {
        service = new GroupService(world.session, world.realm, clock, hook);
    }

    private GroupService.CreateOrgUnitRequest orgUnit(String name, String code) {
        GroupService.CreateOrgUnitRequest request = new GroupService.CreateOrgUnitRequest();
        request.name = name;
        request.orgUnitCode = code;
        request.reason = "TC-SSO-13 setup: create " + code;
        return request;
    }

    private GroupService.AssignOrgUnitsRequest assign(String orgUnitCode, String reason) {
        GroupService.AssignOrgUnitsRequest request = new GroupService.AssignOrgUnitsRequest();
        request.primaryOrgUnitCode = orgUnitCode;
        request.reason = reason;
        return request;
    }

    private void createSalesAccountingAndPasskeyRule() {
        service.createOrgUnit(orgUnit("sales", "SLS"));
        service.createOrgUnit(orgUnit("accounting", "ACC"));

        GroupService.CreateFunctionalGroupRequest passkey = new GroupService.CreateFunctionalGroupRequest();
        passkey.name = GroupAttributes.PASSKEY_REQUIRED_NAME;
        passkey.appliedPolicy = GroupAttributes.ACR_PHR;
        passkey.rule = MembershipRule.ofOrgUnits("ACC");
        passkey.reason = "Accounting members must use passkey";
        service.createFunctionalGroup(passkey);
    }

    @Test
    void movingUserToAccountingUpdatesOrgUnitCodeAndAddsRuleGroup() {
        createSalesAccountingAndPasskeyRule();
        Fakes.FakeUser moved = world.user("minh.nguyen");

        service.assignUserOrgUnits(moved.id, assign("SLS", "TC-SSO-13 initial assignment to sales"));

        assertEquals("SLS", first(moved.attributes, GroupAttributes.ORG_UNIT_CODE));
        Fakes.FakeGroup passkey = world.byName(GroupAttributes.PASSKEY_REQUIRED_NAME);
        assertFalse(world.isMember(moved, passkey), "sales member is not in /func/passkey-required");

        GroupService.UserOrgAssignmentResult result =
                service.assignUserOrgUnits(moved.id, assign("ACC", "TC-SSO-13 move to accounting"));

        assertEquals("ACC", result.orgUnitCode());
        assertEquals("ACC", first(moved.attributes, GroupAttributes.ORG_UNIT_CODE));
        assertTrue(result.groups().contains(GroupAttributes.PASSKEY_REQUIRED_PATH),
                "token groups claim includes /func/passkey-required");
        assertTrue(world.isMember(moved, passkey));
        assertEquals(GroupAttributes.SOURCE_RULE,
                first(moved.attributes, GroupAttributes.funcSourceAttr(passkey.id)));

        assertTrue(hook.groupChanged.stream().anyMatch(e ->
                GroupLifecycleHook.GROUP_CHANGED.equals(e.type())
                        && "member.added.rule".equals(e.action())
                        && GroupAttributes.PASSKEY_REQUIRED_PATH.equals(e.groupPath())
                        && moved.id.equals(e.userId())));
        assertTrue(hook.userUpdated.stream().anyMatch(e ->
                GroupLifecycleHook.USER_UPDATED.equals(e.type())
                        && "ACC".equals(e.primaryOrgUnitCode())
                        && e.groups().contains(GroupAttributes.PASSKEY_REQUIRED_PATH)));
    }

    @Test
    void movingUserOutOfAccountingRemovesRuleDerivedMembership() {
        createSalesAccountingAndPasskeyRule();
        Fakes.FakeUser moved = world.user("minh.nguyen");

        service.assignUserOrgUnits(moved.id, assign("ACC", "TC-SSO-13 assignment to accounting"));
        Fakes.FakeGroup passkey = world.byName(GroupAttributes.PASSKEY_REQUIRED_NAME);
        assertTrue(world.isMember(moved, passkey));

        GroupService.UserOrgAssignmentResult result =
                service.assignUserOrgUnits(moved.id, assign("SLS", "TC-SSO-13 move back to sales"));

        assertEquals("SLS", result.orgUnitCode());
        assertEquals("SLS", first(moved.attributes, GroupAttributes.ORG_UNIT_CODE));
        assertFalse(world.isMember(moved, passkey), "rule-derived membership is removed");
        assertNull(first(moved.attributes, GroupAttributes.funcSourceAttr(passkey.id)));
        assertNull(first(moved.attributes, GroupAttributes.funcExpiryAttr(passkey.id)));
        assertFalse(result.groups().contains(GroupAttributes.PASSKEY_REQUIRED_PATH));

        assertTrue(hook.groupChanged.stream().anyMatch(e ->
                "member.removed.rule".equals(e.action())
                        && GroupAttributes.PASSKEY_REQUIRED_PATH.equals(e.groupPath())
                        && moved.id.equals(e.userId())));
        assertTrue(hook.userUpdated.stream().anyMatch(e ->
                GroupLifecycleHook.USER_UPDATED.equals(e.type()) && "SLS".equals(e.primaryOrgUnitCode())));
    }

    @Test
    void manualMembershipSurvivesRuleEvaluationWhenRuleNoLongerMatches() {
        createSalesAccountingAndPasskeyRule();
        Fakes.FakeUser moved = world.user("minh.nguyen");

        service.assignUserOrgUnits(moved.id, assign("ACC", "TC-SSO-13 assignment to accounting"));
        Fakes.FakeGroup passkey = world.byName(GroupAttributes.PASSKEY_REQUIRED_NAME);

        moved.attributes.put(GroupAttributes.funcSourceAttr(passkey.id), java.util.List.of(GroupAttributes.SOURCE_MANUAL));
        service.assignUserOrgUnits(moved.id, assign("SLS", "TC-SSO-13 move back to sales, manual member stays"));

        assertTrue(world.isMember(moved, passkey), "manually added members are not removed by rule evaluation");
    }
}
