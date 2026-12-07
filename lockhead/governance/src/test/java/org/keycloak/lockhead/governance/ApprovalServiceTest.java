package org.keycloak.lockhead.governance;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.keycloak.lockhead.governance.GovernanceFakes.FakeClient;
import org.keycloak.lockhead.governance.GovernanceFakes.FakeUser;
import org.keycloak.lockhead.governance.GovernanceFakes.InMemoryApprovalRequestStore;
import org.keycloak.lockhead.governance.GovernanceFakes.MutableClock;
import org.keycloak.lockhead.governance.GovernanceFakes.World;
import org.keycloak.lockhead.governance.jpa.ApprovalRequestEntity;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * TC-SSO-17 and the LH-009 approval lifecycle: pending request, self-approval forbidden, approval applies the
 * change, diff re-validation at apply time, rejection, and the 72-hour expiration.
 */
class ApprovalServiceTest {

    private static final Instant NOW = Instant.parse("2026-12-01T09:00:00Z");

    private final MutableClock clock = new MutableClock(NOW);
    private final InMemoryApprovalRequestStore store = new InMemoryApprovalRequestStore();
    private final List<String> notifications = new ArrayList<>();
    private World world;
    private FakeClient productionClient;
    private FakeUser requester;
    private FakeUser approver;

    @BeforeEach
    void setUp() {
        world = new World("prod");
        world.realmAttributes.put(EnvironmentGate.REALM_ENVIRONMENT_ATTRIBUTE, EnvironmentGate.PRODUCTION);
        productionClient = world.client("payroll-portal");
        productionClient.attribute(EnvironmentGate.ENVIRONMENT_ATTRIBUTE, EnvironmentGate.PRODUCTION);
        productionClient.name = "Payroll Portal";
        requester = world.user("minh.nguyen");
        approver = world.user("lan.vu");
    }

    private ApprovalService service() {
        return new ApprovalService(
                world.session,
                world.realm,
                store,
                ApprovalKindRegistry.createDefault(),
                clock,
                (session, realm, request, eventType) -> notifications.add(eventType));
    }

    private static Map<String, Object> renameDiff(String expectedName, String newName) {
        Map<String, Object> diff = new LinkedHashMap<>();
        diff.put("expectedName", expectedName);
        diff.put("name", newName);
        diff.put("redirectUris", List.of("https://payroll.example.test/callback"));
        return diff;
    }

    @Test
    void editingAProductionClientCreatesAPendingRequest() {
        ApprovalRequestEntity request = service().submit(
                requester.model,
                ApprovalKind.CLIENT_UPDATE,
                "payroll-portal",
                renameDiff("Payroll Portal", "Payroll Portal v2"),
                "Rename for the Q3 branding release");

        assertEquals(ApprovalStatus.PENDING.value(), request.getStatus());
        assertEquals(ApprovalKind.CLIENT_UPDATE, request.getKind());
        assertEquals("payroll-portal", request.getTarget());
        assertEquals(requester.id, request.getRequestedBy());
        assertEquals("minh.nguyen", request.getRequestedByUsername());
        assertEquals(clock.millis(), request.getRequestedAt());
        assertEquals(request.getRequestedAt() + ApprovalService.EXPIRATION_MILLIS, request.getExpiresAt());
        assertEquals(1, store.count(world.realmId, ApprovalStatus.PENDING.value(), null, null));
        assertEquals(List.of("submitted"), notifications);
    }

    @Test
    void requesterCannotApproveOwnRequest() {
        ApprovalRequestEntity request = service().submit(
                requester.model,
                ApprovalKind.CLIENT_UPDATE,
                "payroll-portal",
                renameDiff("Payroll Portal", "Payroll Portal v2"),
                "Rename for the Q3 branding release");

        GovernanceProblem problem = assertThrows(GovernanceProblem.class,
                () -> service().approve(requester.model, request.getId(), "approved by myself"));

        assertEquals(403, problem.status());
        assertEquals(GovernanceProblem.TYPE_PREFIX + "self-approval", problem.type());
        assertEquals(ApprovalStatus.PENDING.value(), store.findById(world.realmId, request.getId()).getStatus());
        assertEquals("Payroll Portal", productionClient.name);
    }

    @Test
    void sameUsernameWithAnotherIdCannotApproveEither() {
        ApprovalRequestEntity request = service().submit(
                requester.model,
                ApprovalKind.CLIENT_UPDATE,
                "payroll-portal",
                renameDiff("Payroll Portal", "Payroll Portal v2"),
                "Rename");
        FakeUser impostor = world.user("MINH.NGUYEN");

        GovernanceProblem problem = assertThrows(GovernanceProblem.class,
                () -> service().approve(impostor.model, request.getId(), "impersonating the requester"));

        assertEquals(403, problem.status());
        assertEquals(GovernanceProblem.TYPE_PREFIX + "self-approval", problem.type());
    }

    @Test
    void anotherApproverApprovesAndAppliesTheChange() {
        ApprovalRequestEntity request = service().submit(
                requester.model,
                ApprovalKind.CLIENT_UPDATE,
                "payroll-portal",
                renameDiff("Payroll Portal", "Payroll Portal v2"),
                "Rename for the Q3 branding release");

        ApprovalRequestEntity applied = service().approve(approver.model, request.getId(), "verified with business owner");

        assertEquals(ApprovalStatus.APPLIED.value(), applied.getStatus());
        assertEquals(approver.id, applied.getDecidedBy());
        assertEquals("lan.vu", applied.getDecidedByUsername());
        assertEquals("verified with business owner", applied.getDecisionNote());
        assertEquals(clock.millis(), applied.getDecidedAt());
        assertEquals(clock.millis(), applied.getAppliedAt());
        assertEquals("Payroll Portal v2", productionClient.name);
        assertEquals(1, productionClient.updateClientCalls);
        assertTrue(notifications.contains("approved"));
    }

    @Test
    void diffIsRevalidatedAtApplyTimeAndDriftKeepsTheRequestPending() {
        ApprovalRequestEntity request = service().submit(
                requester.model,
                ApprovalKind.CLIENT_UPDATE,
                "payroll-portal",
                renameDiff("Payroll Portal", "Payroll Portal v2"),
                "Rename");

        // Someone changes the client out-of-band between submit and approve, so the expectedName precondition drifts.
        productionClient.name = "Payroll Portal (hotfixed)";

        GovernanceProblem problem = assertThrows(GovernanceProblem.class,
                () -> service().approve(approver.model, request.getId(), "hoping it still applies"));

        assertEquals(409, problem.status());
        assertEquals(GovernanceProblem.TYPE_PREFIX + "revalidation-failed", problem.type());
        assertEquals("name", problem.field());
        assertEquals(ApprovalStatus.PENDING.value(), store.findById(world.realmId, request.getId()).getStatus());
        assertEquals("Payroll Portal (hotfixed)", productionClient.name);
        assertEquals(0, productionClient.updateClientCalls);
    }

    @Test
    void decidedRequestCannotBeApprovedAgain() {
        ApprovalRequestEntity request = service().submit(
                requester.model,
                ApprovalKind.CLIENT_UPDATE,
                "payroll-portal",
                renameDiff("Payroll Portal", "Payroll Portal v2"),
                "Rename");
        service().approve(approver.model, request.getId(), "approved once");

        GovernanceProblem problem = assertThrows(GovernanceProblem.class,
                () -> service().approve(approver.model, request.getId(), "approving again"));

        assertEquals(409, problem.status());
        assertEquals(GovernanceProblem.TYPE_PREFIX + "conflict", problem.type());
    }

    @Test
    void rejectionByAnotherUserEndsTheRequest() {
        ApprovalRequestEntity request = service().submit(
                requester.model,
                ApprovalKind.CLIENT_UPDATE,
                "payroll-portal",
                renameDiff("Payroll Portal", "Payroll Portal v2"),
                "Rename");

        ApprovalRequestEntity rejected = service().reject(approver.model, request.getId(), "business owner rejected");

        assertEquals(ApprovalStatus.REJECTED.value(), rejected.getStatus());
        assertEquals("business owner rejected", rejected.getDecisionNote());
        assertNull(rejected.getAppliedAt());
        assertEquals("Payroll Portal", productionClient.name);
        assertEquals(List.of("submitted", "rejected"), notifications);
        assertThrows(GovernanceProblem.class,
                () -> service().approve(approver.model, request.getId(), "too late"));
    }

    @Test
    void decisionNoteIsRequired() {
        ApprovalRequestEntity request = service().submit(
                requester.model,
                ApprovalKind.CLIENT_UPDATE,
                "payroll-portal",
                renameDiff("Payroll Portal", "Payroll Portal v2"),
                "Rename");

        GovernanceProblem blank = assertThrows(GovernanceProblem.class,
                () -> service().approve(approver.model, request.getId(), "  "));
        assertEquals(400, blank.status());
        assertEquals("note", blank.field());
    }

    @Test
    void requestExpiresAfter72HoursAndCannotBeApproved() {
        ApprovalRequestEntity request = service().submit(
                requester.model,
                ApprovalKind.CLIENT_UPDATE,
                "payroll-portal",
                renameDiff("Payroll Portal", "Payroll Portal v2"),
                "Rename");

        clock.plus(Duration.ofHours(71).plusMinutes(59));
        ApprovalRequestEntity almostDeadline = service().approve(approver.model, request.getId(), "just in time");
        assertEquals(ApprovalStatus.APPLIED.value(), almostDeadline.getStatus());

        ApprovalRequestEntity late = service().submit(
                requester.model,
                ApprovalKind.CLIENT_UPDATE,
                "payroll-portal",
                renameDiff("Payroll Portal v2", "Payroll Portal v3"),
                "Rename again");
        clock.plus(Duration.ofHours(72));

        GovernanceProblem problem = assertThrows(GovernanceProblem.class,
                () -> service().approve(approver.model, late.getId(), "a day late"));

        assertEquals(409, problem.status());
        assertEquals(GovernanceProblem.TYPE_PREFIX + "expired", problem.type());
        assertEquals(ApprovalStatus.EXPIRED.value(), store.findById(world.realmId, late.getId()).getStatus());
        assertEquals("Payroll Portal v2", productionClient.name);
    }

    @Test
    void getLazilyExpiresRequestsPastTheirDeadline() {
        ApprovalRequestEntity request = service().submit(
                requester.model,
                ApprovalKind.CLIENT_UPDATE,
                "payroll-portal",
                renameDiff("Payroll Portal", "Payroll Portal v2"),
                "Rename");

        clock.plus(Duration.ofHours(73));

        ApprovalRequestEntity fetched = service().get(request.getId());
        assertEquals(ApprovalStatus.EXPIRED.value(), fetched.getStatus());
        assertEquals(ApprovalStatus.EXPIRED.value(), store.findById(world.realmId, request.getId()).getStatus());
        assertNull(fetched.getDecidedBy());
        assertNull(fetched.getAppliedAt());
    }
}
