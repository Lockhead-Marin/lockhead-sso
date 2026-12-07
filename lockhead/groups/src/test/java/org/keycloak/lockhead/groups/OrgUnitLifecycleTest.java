package org.keycloak.lockhead.groups;

import org.junit.jupiter.api.Test;

import static org.keycloak.lockhead.groups.Fakes.RecordingHook;
import static org.keycloak.lockhead.groups.Fakes.first;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * FR-SSO-07.04: dissolving a non-empty org unit marks it inactive; deleting a non-empty unit is refused;
 * deleting an empty unit succeeds with a reason.
 */
class OrgUnitLifecycleTest {

    private final Fakes.World world = new Fakes.World();
    private final Fakes.MutableClock clock =
            new Fakes.MutableClock(java.time.Instant.parse("2027-02-01T08:00:00Z"));
    private final RecordingHook hook = new RecordingHook();

    private GroupService service() {
        return new GroupService(world.session, world.realm, clock, hook);
    }

    private GroupService.OrgUnitDetail createOrgUnit(String name, String code, String parentId) {
        GroupService.CreateOrgUnitRequest request = new GroupService.CreateOrgUnitRequest();
        request.name = name;
        request.orgUnitCode = code;
        request.parentId = parentId;
        request.reason = "FR-SSO-07.04 setup: create " + code;
        return service().createOrgUnit(request);
    }

    private GroupService.AssignOrgUnitsRequest assign(String orgUnitCode, String reason) {
        GroupService.AssignOrgUnitsRequest request = new GroupService.AssignOrgUnitsRequest();
        request.primaryOrgUnitCode = orgUnitCode;
        request.reason = reason;
        return request;
    }

    @Test
    void dissolvingNonEmptyOrgUnitMarksItInactive() {
        GroupService.OrgUnitDetail logistics = createOrgUnit("logistics", "LOG", null);
        Fakes.FakeUser driver = world.user("hoang.vu");
        service().assignUserOrgUnits(driver.id, assign("LOG", "Hire driver"));

        GroupService.OrgUnitDetail dissolved = service().dissolveOrgUnit(logistics.id(), "Unit closed after reorg");

        assertEquals(GroupAttributes.STATUS_INACTIVE, dissolved.status());
        assertEquals(GroupAttributes.STATUS_INACTIVE, service().getOrgUnit(logistics.id()).status());
        assertTrue(world.groups.contains(world.byName("logistics")), "the unit is kept, only marked inactive");
        assertTrue(hook.groupChanged.stream().anyMatch(e ->
                "org_unit.dissolved".equals(e.action()) && "/org/logistics".equals(e.groupPath())));

        GroupsProblem problem = assertThrows(GroupsProblem.class,
                () -> service().assignUserOrgUnits(world.user("another.user").id,
                        assign("LOG", "Try to join a dissolved unit")));

        assertEquals(409, problem.status());
        assertEquals("primaryOrgUnit", problem.field());
    }

    @Test
    void deletingNonEmptyOrgUnitIsRefusedUntilEmpty() {
        GroupService.OrgUnitDetail logistics = createOrgUnit("logistics", "LOG", null);
        createOrgUnit("sales", "SLS", null);
        Fakes.FakeUser driver = world.user("hoang.vu");
        service().assignUserOrgUnits(driver.id, assign("LOG", "Hire driver"));

        GroupsProblem problem = assertThrows(GroupsProblem.class,
                () -> service().deleteOrgUnit(logistics.id(), "FR-SSO-07.04 delete attempt with member"));

        assertEquals(409, problem.status());
        assertTrue(problem.getMessage().contains("members=1"));
        assertEquals("LOG", service().getOrgUnit(logistics.id()).orgUnitCode(), "unit survives");

        service().assignUserOrgUnits(driver.id, assign("SLS", "Move driver out before delete"));
        service().deleteOrgUnit(logistics.id(), "Logistics empty after moves");

        GroupsProblem gone = assertThrows(GroupsProblem.class, () -> service().getOrgUnit(logistics.id()));
        assertEquals(404, gone.status());
    }

    @Test
    void deletingOrgUnitWithChildUnitsIsRefused() {
        GroupService.OrgUnitDetail logistics = createOrgUnit("logistics", "LOG", null);
        createOrgUnit("warehouse", "LOG-WH", logistics.id());

        GroupsProblem problem = assertThrows(GroupsProblem.class,
                () -> service().deleteOrgUnit(logistics.id(), "Delete parent with child unit"));

        assertEquals(409, problem.status());
        assertTrue(problem.getMessage().contains("childUnits=1"));

        service().deleteOrgUnit(world.byName("warehouse").id, "Warehouse merged into logistics");
        service().deleteOrgUnit(logistics.id(), "Logistics outsourced");
    }

    @Test
    void deletingEmptyOrgUnitSucceedsWithReason() {
        GroupService.OrgUnitDetail archive = createOrgUnit("archive", "ARC", null);

        service().deleteOrgUnit(archive.id(), "Unit never used, removed for cleanup");

        GroupsProblem gone = assertThrows(GroupsProblem.class, () -> service().getOrgUnit(archive.id()));
        assertEquals(404, gone.status());
        assertFalse(world.groups.stream().anyMatch(g -> g.id.equals(archive.id())));
        assertTrue(hook.groupChanged.stream().anyMatch(e ->
                "org_unit.deleted".equals(e.action())
                        && "/org/archive".equals(e.groupPath())
                        && "Unit never used, removed for cleanup".equals(e.reason())));
    }

    @Test
    void movingUserOutUpdatesOrgUnitCode() {
        createOrgUnit("logistics", "LOG", null);
        createOrgUnit("sales", "SLS", null);
        Fakes.FakeUser driver = world.user("hoang.vu");
        service().assignUserOrgUnits(driver.id, assign("LOG", "Hire driver"));
        assertEquals("LOG", first(driver.attributes, GroupAttributes.ORG_UNIT_CODE));

        GroupService.UserOrgAssignmentResult result =
                service().assignUserOrgUnits(driver.id, assign("SLS", "Internal move"));

        assertEquals("SLS", result.orgUnitCode());
        assertEquals("SLS", first(driver.attributes, GroupAttributes.ORG_UNIT_CODE));
        assertFalse(world.isMember(driver, world.byName("logistics")), "old unit membership is removed");
        assertTrue(world.isMember(driver, world.byName("sales")));
    }
}
