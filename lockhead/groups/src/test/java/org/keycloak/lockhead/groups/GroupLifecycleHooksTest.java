package org.keycloak.lockhead.groups;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import static org.keycloak.lockhead.groups.Fakes.RecordingHook;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * FR-SSO-07.06: every group change emits {@code group.changed}, and user org changes emit {@code user.updated}
 * through the {@link GroupLifecycleHooks} registry consumed by LH-039 ({@code lockhead/outbox}).
 */
class GroupLifecycleHooksTest {

    private static final String REALM_ID = "lockhead";

    private final Fakes.World world = new Fakes.World();
    private final Fakes.MutableClock clock =
            new Fakes.MutableClock(java.time.Instant.parse("2027-01-15T08:00:00Z"));
    private final RecordingHook registered = new RecordingHook();
    private final RecordingHook direct = new RecordingHook();

    @AfterEach
    void tearDown() {
        GroupLifecycleHooks.unregister(registered);
        GroupLifecycleHooks.clearHistory(REALM_ID);
    }

    @Test
    void registeredHooksReceiveGroupChangedAndUserUpdated() {
        GroupLifecycleHooks.register(registered);
        GroupLifecycleHooks.clearHistory(REALM_ID);
        GroupService service = new GroupService(world.session, world.realm, clock);

        GroupService.CreateOrgUnitRequest request = new GroupService.CreateOrgUnitRequest();
        request.name = "operations";
        request.orgUnitCode = "OPS";
        request.reason = "FR-SSO-07.06 setup";
        service.createOrgUnit(request);

        assertFalse(registered.groupChanged.isEmpty(), "group.changed reached the registry");
        assertTrue(registered.groupChanged.stream().allMatch(
                e -> GroupLifecycleHook.GROUP_CHANGED.equals(e.type())
                        && GroupLifecycleHook.CLOUD_EVENT_GROUP_CHANGED.equals(e.cloudEventType())));
        assertTrue(registered.groupChanged.stream().anyMatch(
                e -> "org_unit.created".equals(e.action()) && "/org/operations".equals(e.groupPath())));
        assertFalse(GroupLifecycleHooks.history(REALM_ID).isEmpty(), "history is recorded for MH-26");
        assertTrue(GroupLifecycleHooks.history(REALM_ID).stream()
                .anyMatch(e -> "org_unit.created".equals(e.action())));

        Fakes.FakeUser member = world.user("bao.nguyen");
        GroupService.AssignOrgUnitsRequest assign = new GroupService.AssignOrgUnitsRequest();
        assign.primaryOrgUnitCode = "OPS";
        assign.reason = "FR-SSO-07.06 assignment";
        service.assignUserOrgUnits(member.id, assign);

        assertFalse(registered.userUpdated.isEmpty(), "user.updated reached the registry");
        assertTrue(registered.userUpdated.stream().allMatch(
                e -> GroupLifecycleHook.USER_UPDATED.equals(e.type())
                        && GroupLifecycleHook.CLOUD_EVENT_USER_UPDATED.equals(e.cloudEventType())));
        assertTrue(registered.userUpdated.stream().anyMatch(
                e -> "OPS".equals(e.primaryOrgUnitCode()) && e.groups().contains("/org/operations")));
    }

    @Test
    void directHookReceivesEventsWithoutRegistration() {
        GroupService service = new GroupService(world.session, world.realm, clock, direct);

        GroupService.CreateFunctionalGroupRequest request = new GroupService.CreateFunctionalGroupRequest();
        request.name = "on-call";
        request.reason = "FR-SSO-07.06 functional group";
        service.createFunctionalGroup(request);

        assertTrue(direct.groupChanged.stream().anyMatch(
                e -> "functional_group.created".equals(e.action()) && "/func/on-call".equals(e.groupPath())));
        assertTrue(direct.userUpdated.isEmpty());
    }
}
