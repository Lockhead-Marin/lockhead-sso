package org.keycloak.lockhead.governance.admin;

import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.DefaultValue;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.QueryParam;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;

import org.keycloak.events.admin.OperationType;
import org.keycloak.lockhead.common.LockheadRoles;
import org.keycloak.lockhead.common.admin.LockheadAdminContext;
import org.keycloak.lockhead.governance.ApprovalService;
import org.keycloak.lockhead.governance.GovernanceProblem;
import org.keycloak.lockhead.governance.jpa.ApprovalRequestEntity;

/**
 * {@code /admin/realms/{realm}/lockhead-governance/approvals} (LH-009, MH-29, MH-31, tokens-api-events.md):
 * <ul>
 * <li>{@code POST approvals}: submit a two-person approval request ({@code iam.admin}, {@code iam.approver});</li>
 * <li>{@code GET approvals}, {@code GET approvals/count}, {@code GET approvals/{id}}: list pending/decided requests
 * and inspect the proposed diff ({@code iam.approver}, {@code iam.admin}, {@code iam.auditor});</li>
 * <li>{@code POST approvals/{id}/approve}: approve with mandatory note, re-validate and apply
 * ({@code iam.approver}, {@code approver != requester});</li>
 * <li>{@code POST approvals/{id}/reject}: reject with mandatory note ({@code iam.approver},
 * {@code approver != requester}).</li>
 * </ul>
 * Refusals are RFC 9457 Problem Details ({@code application/problem+json}).
 */
public class GovernanceResource {

    public static final String RESOURCE_TYPE = "LOCKHEAD_APPROVAL";
    public static final int MAX_PAGE = 100;

    private static final String[] READ_ROLES = {
            LockheadRoles.IAM_APPROVER,
            LockheadRoles.IAM_ADMIN,
            LockheadRoles.IAM_AUDITOR
    };

    private static final String[] SUBMIT_ROLES = {
            LockheadRoles.IAM_ADMIN,
            LockheadRoles.IAM_APPROVER
    };

    private final LockheadAdminContext context;
    private final ApprovalService service;

    public GovernanceResource(LockheadAdminContext context) {
        this(context, null);
    }

    public GovernanceResource(LockheadAdminContext context, ApprovalService service) {
        this.context = context;
        this.service = service;
    }

    /** Body of {@code POST approvals}. */
    public static class CreateApprovalRequest {
        public String kind;
        public String target;
        public Map<String, Object> diff;
        public String reason;
        public String note;

        public String effectiveReason() {
            if (reason != null && !reason.isBlank()) {
                return reason.strip();
            }
            if (note != null && !note.isBlank()) {
                return note.strip();
            }
            return null;
        }
    }

    /** Body of {@code POST approvals/{id}/approve} and {@code POST approvals/{id}/reject}. */
    public static class DecisionRequest {
        public String note;
        public String reason;

        public String effectiveNote() {
            if (note != null && !note.isBlank()) {
                return note.strip();
            }
            if (reason != null && !reason.isBlank()) {
                return reason.strip();
            }
            return null;
        }
    }

    @POST
    @Path("approvals")
    @Consumes(MediaType.APPLICATION_JSON)
    @Produces(MediaType.APPLICATION_JSON)
    public Response create(CreateApprovalRequest request) {
        context.requireAnyRealmRole(SUBMIT_ROLES);
        return problems(() -> {
            if (request == null) {
                throw GovernanceProblem.invalid("body", "Request body is required");
            }
            String reason = request.effectiveReason();
            ApprovalRequestEntity entity = service().submit(
                    context.caller(),
                    request.kind,
                    request.target,
                    request.diff,
                    reason);
            ApprovalRequestRepresentation rep = ApprovalRequestRepresentation.of(entity);
            if (reason != null) {
                context.action()
                        .operation(OperationType.CREATE)
                        .resource(RESOURCE_TYPE)
                        .path("approvals", entity.getId())
                        .representation(rep)
                        .reason(reason)
                        .record();
            } else if (context.adminEvent() != null) {
                context.adminEvent()
                        .operation(OperationType.CREATE)
                        .resource(RESOURCE_TYPE)
                        .resourcePath("approvals", entity.getId())
                        .representation(rep)
                        .success();
            }
            return Response.status(Response.Status.CREATED).entity(rep).build();
        });
    }

    @GET
    @Path("approvals")
    @Produces(MediaType.APPLICATION_JSON)
    public List<ApprovalRequestRepresentation> list(
            @QueryParam("status") String status,
            @QueryParam("kind") String kind,
            @QueryParam("target") String target,
            @QueryParam("first") @DefaultValue("0") int first,
            @QueryParam("max") @DefaultValue("" + MAX_PAGE) int max) {
        context.requireAnyRealmRole(READ_ROLES);
        return problems(() -> {
            if (first < 0 || max < 0 || max > MAX_PAGE) {
                throw GovernanceProblem.invalid("max",
                        "first must be at least 0 and max between 0 and " + MAX_PAGE);
            }
            return service().list(status, kind, target, first, max).stream()
                    .map(ApprovalRequestRepresentation::of)
                    .toList();
        });
    }

    @GET
    @Path("approvals/count")
    @Produces(MediaType.APPLICATION_JSON)
    public long count(
            @QueryParam("status") String status,
            @QueryParam("kind") String kind,
            @QueryParam("target") String target) {
        context.requireAnyRealmRole(READ_ROLES);
        return problems(() -> service().count(status, kind, target));
    }

    @GET
    @Path("approvals/{id}")
    @Produces(MediaType.APPLICATION_JSON)
    public ApprovalRequestRepresentation get(@PathParam("id") String id) {
        context.requireAnyRealmRole(READ_ROLES);
        return problems(() -> ApprovalRequestRepresentation.of(service().get(id)));
    }

    @POST
    @Path("approvals/{id}/approve")
    @Consumes(MediaType.APPLICATION_JSON)
    @Produces(MediaType.APPLICATION_JSON)
    public ApprovalRequestRepresentation approve(@PathParam("id") String id, DecisionRequest request) {
        context.requireAnyRealmRole(LockheadRoles.IAM_APPROVER);
        return problems(() -> {
            String note = ApprovalService.requireDecisionNote(request == null ? null : request.effectiveNote());
            context.action()
                    .operation(OperationType.ACTION)
                    .resource(RESOURCE_TYPE)
                    .path("approvals", id, "approve")
                    .reason(note)
                    .validate();
            ApprovalRequestEntity entity = service().approve(context.caller(), id, note);
            ApprovalRequestRepresentation rep = ApprovalRequestRepresentation.of(entity);
            context.action()
                    .operation(OperationType.ACTION)
                    .resource(RESOURCE_TYPE)
                    .path("approvals", id, "approve")
                    .representation(rep)
                    .reason(note)
                    .record();
            return rep;
        });
    }

    @POST
    @Path("approvals/{id}/reject")
    @Consumes(MediaType.APPLICATION_JSON)
    @Produces(MediaType.APPLICATION_JSON)
    public ApprovalRequestRepresentation reject(@PathParam("id") String id, DecisionRequest request) {
        context.requireAnyRealmRole(LockheadRoles.IAM_APPROVER);
        return problems(() -> {
            String note = ApprovalService.requireDecisionNote(request == null ? null : request.effectiveNote());
            context.action()
                    .operation(OperationType.ACTION)
                    .resource(RESOURCE_TYPE)
                    .path("approvals", id, "reject")
                    .reason(note)
                    .validate();
            ApprovalRequestEntity entity = service().reject(context.caller(), id, note);
            ApprovalRequestRepresentation rep = ApprovalRequestRepresentation.of(entity);
            context.action()
                    .operation(OperationType.ACTION)
                    .resource(RESOURCE_TYPE)
                    .path("approvals", id, "reject")
                    .representation(rep)
                    .reason(note)
                    .record();
            return rep;
        });
    }

    private ApprovalService service() {
        return service != null ? service : ApprovalService.forRealm(context.session(), context.realm());
    }

    private static <T> T problems(Supplier<T> call) {
        try {
            return call.get();
        } catch (GovernanceProblem problem) {
            throw problem.toException();
        }
    }
}
