package org.keycloak.lockhead.groups;

import org.junit.jupiter.api.Test;

import static org.keycloak.lockhead.groups.Fakes.RecordingHook;
import static org.keycloak.lockhead.groups.Fakes.first;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * MH-26: a functional group referenced by a policy or a client cannot be deleted (409 Conflict);
 * an unreferenced group is deleted with a reason.
 */
class FunctionalGroupDeleteTest {

    private final Fakes.World world = new Fakes.World();
    private final Fakes.MutableClock clock =
            new Fakes.MutableClock(java.time.Instant.parse("2027-04-01T08:00:00Z"));
    private final RecordingHook hook = new RecordingHook();

    private GroupService service() {
        return new GroupService(world.session, world.realm, clock, hook);
    }

    private Fakes.FakeGroup createFunctionalGroup(String name, String appliedPolicy) {
        GroupService.CreateFunctionalGroupRequest request = new GroupService.CreateFunctionalGroupRequest();
        request.name = name;
        request.description = name + " description";
        request.appliedPolicy = appliedPolicy;
        request.reason = "MH-26 setup: create " + name;
        service().createFunctionalGroup(request);
        return world.byName(name);
    }

    @Test
    void deletingPolicyReferencedFunctionalGroupIsRefused() {
        Fakes.FakeGroup group = createFunctionalGroup("phr-holders", GroupAttributes.ACR_PHR);

        GroupsProblem problem = assertThrows(GroupsProblem.class,
                () -> service().deleteFunctionalGroup(group.id, "MH-26 cleanup attempt"));

        assertEquals(409, problem.status());
        assertTrue(problem.getMessage().contains("policy:" + GroupAttributes.ACR_PHR));
        assertEquals(group.id, service().getFunctionalGroup(group.id).id(), "group still exists");
    }

    @Test
    void deletingPasskeyRequiredGroupIsRefusedByBrowserPolicy() {
        Fakes.FakeGroup group = createFunctionalGroup(GroupAttributes.PASSKEY_REQUIRED_NAME, null);

        GroupsProblem problem = assertThrows(GroupsProblem.class,
                () -> service().deleteFunctionalGroup(group.id, "MH-26 cleanup attempt"));

        assertEquals(409, problem.status());
        assertTrue(problem.getMessage().contains(GroupAttributes.PASSKEY_REQUIRED_PATH),
                "the fixed browser policy path blocks deletion");
    }

    @Test
    void deletingClientReferencedFunctionalGroupIsRefused() {
        Fakes.FakeGroup group = createFunctionalGroup(GroupAttributes.CONTRACTORS_NAME, null);
        Fakes.FakeClient portal = new Fakes.FakeClient("vendor-portal");
        portal.attribute("required_groups", GroupAttributes.CONTRACTORS_PATH);
        world.clients.add(portal);

        GroupsProblem problem = assertThrows(GroupsProblem.class,
                () -> service().deleteFunctionalGroup(group.id, "MH-26 cleanup attempt"));

        assertEquals(409, problem.status());
        assertTrue(problem.getMessage().contains("client:vendor-portal"));
        assertTrue(service().getFunctionalGroup(group.id).referenced());
    }

    @Test
    void deletingRealmPolicyListedFunctionalGroupIsRefused() {
        Fakes.FakeGroup group = createFunctionalGroup("legacy-auditors", null);
        world.realmAttributes.put(GroupAttributes.REALM_POLICY_GROUPS, group.id);

        GroupsProblem problem = assertThrows(GroupsProblem.class,
                () -> service().deleteFunctionalGroup(group.id, "MH-26 cleanup attempt"));

        assertEquals(409, problem.status());
        assertTrue(problem.getMessage().contains("policy:realm"));
    }

    @Test
    void deletingUnreferencedFunctionalGroupSucceedsWithReason() {
        Fakes.FakeGroup group = createFunctionalGroup("project-x", null);
        Fakes.FakeUser member = world.user("duc.nguyen");
        GroupService.AddFunctionalMemberRequest add = new GroupService.AddFunctionalMemberRequest();
        add.userId = member.id;
        add.expiresAt = "2027-12-31T10:00:00Z";
        add.reason = "Project X kickoff";
        service().addFunctionalGroupMember(group.id, add);
        assertTrue(world.isMember(member, group));

        service().deleteFunctionalGroup(group.id, "Project X finished");

        GroupsProblem gone = assertThrows(GroupsProblem.class, () -> service().getFunctionalGroup(group.id));
        assertEquals(404, gone.status());
        assertFalse(world.groups.contains(group));
        assertFalse(world.isMember(member, group));
        assertNull(first(member.attributes, GroupAttributes.funcExpiryAttr(group.id)));
        assertNull(first(member.attributes, GroupAttributes.funcSourceAttr(group.id)));
        assertTrue(hook.groupChanged.stream().anyMatch(e ->
                "functional_group.deleted".equals(e.action()) && "/func/project-x".equals(e.groupPath())));
    }
}
