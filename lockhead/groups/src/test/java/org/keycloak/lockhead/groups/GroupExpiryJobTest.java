package org.keycloak.lockhead.groups;

import java.time.Duration;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.keycloak.lockhead.groups.Fakes.RecordingHook;
import static org.keycloak.lockhead.groups.Fakes.first;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * FR-SSO-07.03: expired functional-group memberships disappear after {@link GroupExpiryJob} runs
 * (the clock is controllable, so no real waiting).
 */
class GroupExpiryJobTest {

    private final Fakes.World world = new Fakes.World();
    private final Fakes.MutableClock clock = new Fakes.MutableClock(java.time.Instant.parse("2027-05-01T09:00:00Z"));
    private final RecordingHook hook = new RecordingHook();

    @BeforeEach
    void setUp() {
        world.realmAttributes.put(GroupsTime.REALM_ATTRIBUTE, "Asia/Ho_Chi_Minh");
    }

    private Fakes.FakeGroup auditors() {
        GroupService.CreateFunctionalGroupRequest request = new GroupService.CreateFunctionalGroupRequest();
        request.name = "auditors";
        request.description = "External audit team";
        request.reason = "FR-SSO-07.03 setup";
        new GroupService(world.session, world.realm, clock, hook).createFunctionalGroup(request);
        return world.byName("auditors");
    }

    private void addAuditor(Fakes.FakeGroup group, Fakes.FakeUser user, String expiresAt) {
        GroupService.AddFunctionalMemberRequest request = new GroupService.AddFunctionalMemberRequest();
        request.userId = user.id;
        request.expiresAt = expiresAt;
        request.reason = "Audit engagement HD-2027-11";
        new GroupService(world.session, world.realm, clock, hook).addFunctionalGroupMember(group.id, request);
    }

    @Test
    void expiredMembershipDisappearsAfterJobRuns() {
        Fakes.FakeGroup group = auditors();
        Fakes.FakeUser member = world.user("lan.pham");
        member.email = "lan.pham@example.test";
        addAuditor(group, member, "2027-06-01T10:00:00Z");
        Fakes.FakeUser permanent = world.user("khoa.dinh");
        addAuditor(group, permanent, null);

        GroupExpiryJob job = new GroupExpiryJob(clock, hook);
        assertEquals(0, job.run(world.session, world.realm).expiredRemoved(), "nothing expired yet");
        assertTrue(world.isMember(member, group));
        assertTrue(world.isMember(permanent, group));

        clock.plus(Duration.parse("P45DT2H"));

        GroupExpiryJob.Result result = job.run(world.session, world.realm);
        assertEquals(1, result.expiredRemoved());
        assertEquals(1, result.memberships().size());
        assertEquals(member.id, result.memberships().get(0).userId());
        assertEquals("/func/auditors", result.memberships().get(0).groupPath());
        assertFalse(world.isMember(member, group), "expired membership is gone");
        assertNull(first(member.attributes, GroupAttributes.funcExpiryAttr(group.id)));
        assertNull(first(member.attributes, GroupAttributes.funcSourceAttr(group.id)));
        assertTrue(world.isMember(permanent, group), "membership without expiry stays");

        assertTrue(hook.groupChanged.stream().anyMatch(e ->
                "member.expired".equals(e.action())
                        && "/func/auditors".equals(e.groupPath())
                        && member.id.equals(e.userId())));
        assertTrue(hook.userUpdated.stream().anyMatch(e ->
                GroupLifecycleHook.USER_UPDATED.equals(e.type()) && member.id.equals(e.userId())));

        assertEquals(0, job.run(world.session, world.realm).expiredRemoved(), "second run removes nothing");
    }

    @Test
    void membershipExpiringExactlyNowIsRemoved() {
        Fakes.FakeGroup group = auditors();
        Fakes.FakeUser member = world.user("tuan.vo");
        addAuditor(group, member, clock.instant().plus(Duration.ofHours(1)).toString());

        clock.plus(Duration.ofHours(1));

        assertEquals(1, new GroupExpiryJob(clock, hook).run(world.session, world.realm).expiredRemoved());
        assertFalse(world.isMember(member, group));
    }

    @Test
    void pastExpiryIsRefusedAtAddTime() {
        Fakes.FakeGroup group = auditors();
        Fakes.FakeUser member = world.user("hai.tran");

        GroupService.AddFunctionalMemberRequest request = new GroupService.AddFunctionalMemberRequest();
        request.userId = member.id;
        request.expiresAt = "2027-05-01T08:00:00Z";
        request.reason = "Expired on arrival";
        GroupsProblem problem = assertThrows(GroupsProblem.class,
                () -> new GroupService(world.session, world.realm, clock, hook)
                        .addFunctionalGroupMember(group.id, request));

        assertEquals(400, problem.status());
        assertEquals("expiresAt", problem.field());
        assertFalse(world.isMember(member, group));
    }

    @Test
    void runWithoutFuncRootRemovesNothing() {
        GroupExpiryJob.Result result = new GroupExpiryJob(clock, hook).run(world.session, world.realm);

        assertEquals(0, result.expiredRemoved());
    }
}
