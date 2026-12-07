package org.keycloak.lockhead.groups.admin;

import java.time.Clock;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Supplier;

import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.DELETE;
import jakarta.ws.rs.DefaultValue;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.NotFoundException;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.PUT;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.QueryParam;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;

import org.keycloak.events.admin.OperationType;
import org.keycloak.lockhead.common.LockheadRoles;
import org.keycloak.lockhead.common.admin.LockheadAdminContext;
import org.keycloak.lockhead.groups.GroupExpiryJob;
import org.keycloak.lockhead.groups.GroupLifecycleHook;
import org.keycloak.lockhead.groups.GroupLifecycleHooks;
import org.keycloak.lockhead.groups.GroupService;
import org.keycloak.lockhead.groups.GroupsProblem;
import org.keycloak.lockhead.groups.GroupsTime;

/**
 * JAX-RS resource mounted at {@code /admin/realms/{realm}/lockhead-groups} for MH-26 (FR-SSO-07.01 to 07.06).
 * <ul>
 * <li>Read endpoints require {@code iam.admin}, {@code iam.auditor}, or {@code iam.helpdesk}.</li>
 * <li>Write endpoints require {@code iam.admin} ({@link LockheadRoles#IAM_ADMIN}).</li>
 * </ul>
 */
public class GroupsResource {

    public static final String GROUP_RESOURCE_TYPE = "LOCKHEAD_GROUP";
    public static final String USER_RESOURCE_TYPE = "LOCKHEAD_USER";

    private static final String[] VIEW_ROLES = {
            LockheadRoles.IAM_ADMIN,
            LockheadRoles.IAM_AUDITOR,
            LockheadRoles.IAM_HELPDESK
    };

    private final LockheadAdminContext context;
    private final Clock clock;
    private final GroupLifecycleHook hook;

    public GroupsResource(LockheadAdminContext context) {
        this(context, GroupsTime.serverClock(), null);
    }

    public GroupsResource(LockheadAdminContext context, Clock clock, GroupLifecycleHook hook) {
        this.context = Objects.requireNonNull(context, "context");
        this.clock = Objects.requireNonNull(clock, "clock");
        this.hook = hook;
    }

    /** Optional request body carrying an audit reason for dissolve or delete actions. */
    public static class ReasonRequest {
        public String reason;

        public ReasonRequest() {
        }

        public ReasonRequest(String reason) {
            this.reason = reason;
        }
    }

    // -------------------------------------------------------------------------
    // Org tree & org units
    // -------------------------------------------------------------------------

    @GET
    @Path("org-tree")
    @Produces(MediaType.APPLICATION_JSON)
    public List<GroupService.OrgUnitNode> getOrgTree(@QueryParam("search") String search) {
        context.requireAnyRealmRole(VIEW_ROLES);
        return problems(() -> service().getOrgTree(search));
    }

    @POST
    @Path("org-units")
    @Consumes(MediaType.APPLICATION_JSON)
    @Produces(MediaType.APPLICATION_JSON)
    public Response createOrgUnit(GroupService.CreateOrgUnitRequest request) {
        context.requireAnyRealmRole(LockheadRoles.IAM_ADMIN);
        GroupService.OrgUnitDetail created = problems(() -> service().createOrgUnit(request));
        recordGroupEvent(OperationType.CREATE, created.id(), "org_unit.created",
                request == null ? null : request.reason, Map.of("path", created.path(), "orgUnitCode", created.orgUnitCode()));
        return Response.status(Response.Status.CREATED).entity(created).build();
    }

    @GET
    @Path("org-units/{id}")
    @Produces(MediaType.APPLICATION_JSON)
    public GroupService.OrgUnitDetail getOrgUnit(@PathParam("id") String id) {
        context.requireAnyRealmRole(VIEW_ROLES);
        return problems(() -> service().getOrgUnit(id));
    }

    @PUT
    @Path("org-units/{id}")
    @Consumes(MediaType.APPLICATION_JSON)
    @Produces(MediaType.APPLICATION_JSON)
    public GroupService.OrgUnitDetail updateOrgUnit(@PathParam("id") String id,
            GroupService.UpdateOrgUnitRequest request) {
        context.requireAnyRealmRole(LockheadRoles.IAM_ADMIN);
        GroupService.OrgUnitDetail updated = problems(() -> service().updateOrgUnit(id, request));
        recordGroupEvent(OperationType.UPDATE, id, "org_unit.updated",
                request == null ? null : request.reason, Map.of("path", updated.path(), "orgUnitCode", updated.orgUnitCode()));
        return updated;
    }

    @POST
    @Path("org-units/{id}/dissolve")
    @Consumes(MediaType.APPLICATION_JSON)
    @Produces(MediaType.APPLICATION_JSON)
    public GroupService.OrgUnitDetail dissolveOrgUnit(@PathParam("id") String id, ReasonRequest request) {
        context.requireAnyRealmRole(LockheadRoles.IAM_ADMIN);
        String reason = request == null ? null : request.reason;
        GroupService.OrgUnitDetail dissolved = problems(() -> service().dissolveOrgUnit(id, reason));
        recordGroupEvent(OperationType.ACTION, id, "org_unit.dissolved", reason,
                Map.of("path", dissolved.path(), "status", dissolved.status()));
        return dissolved;
    }

    @DELETE
    @Path("org-units/{id}")
    @Consumes(MediaType.APPLICATION_JSON)
    @Produces(MediaType.APPLICATION_JSON)
    public Response deleteOrgUnit(@PathParam("id") String id, @QueryParam("reason") String queryReason,
            ReasonRequest body) {
        context.requireAnyRealmRole(LockheadRoles.IAM_ADMIN);
        String reason = resolveReason(queryReason, body);
        context.action()
                .operation(OperationType.DELETE)
                .resource(GROUP_RESOURCE_TYPE)
                .path("org-units", id)
                .reason(reason)
                .validate();
        problems(() -> {
            service().deleteOrgUnit(id, reason);
            return null;
        });
        Map<String, Object> event = new LinkedHashMap<>();
        event.put("type", GroupLifecycleHook.GROUP_CHANGED);
        event.put("action", "org_unit.deleted");
        event.put("groupId", id);
        context.action()
                .operation(OperationType.DELETE)
                .resource(GROUP_RESOURCE_TYPE)
                .path("org-units", id)
                .representation(event)
                .reason(reason)
                .record();
        return Response.noContent().build();
    }

    @GET
    @Path("org-units/{id}/members")
    @Produces(MediaType.APPLICATION_JSON)
    public List<GroupService.OrgMember> getOrgUnitMembers(@PathParam("id") String id,
            @QueryParam("first") @DefaultValue("0") int first,
            @QueryParam("max") @DefaultValue("100") int max) {
        context.requireAnyRealmRole(VIEW_ROLES);
        return problems(() -> service().getOrgUnitMembers(id, first, max));
    }

    // -------------------------------------------------------------------------
    // User org unit assignment & user group view
    // -------------------------------------------------------------------------

    @POST
    @Path("users/{userId}/org-units")
    @Consumes(MediaType.APPLICATION_JSON)
    @Produces(MediaType.APPLICATION_JSON)
    public GroupService.UserOrgAssignmentResult assignUserOrgUnits(@PathParam("userId") String userId,
            GroupService.AssignOrgUnitsRequest request) {
        context.requireAnyRealmRole(LockheadRoles.IAM_ADMIN);
        GroupService.UserOrgAssignmentResult result = problems(() -> service().assignUserOrgUnits(userId, request));
        String reason = request == null ? null : request.reason;

        Map<String, Object> userEvent = new LinkedHashMap<>();
        userEvent.put("type", GroupLifecycleHook.USER_UPDATED);
        userEvent.put("userId", result.userId());
        userEvent.put("username", result.username());
        userEvent.put("orgUnitCode", result.orgUnitCode());
        userEvent.put("groups", result.groups());
        if (reason != null && !reason.isBlank()) {
            context.action()
                    .operation(OperationType.UPDATE)
                    .resource(USER_RESOURCE_TYPE)
                    .path("users", userId, "org-units")
                    .representation(userEvent)
                    .reason(reason)
                    .record();
        } else {
            context.adminEvent()
                    .operation(OperationType.UPDATE)
                    .resource(USER_RESOURCE_TYPE)
                    .resourcePath("users", userId, "org-units")
                    .representation(userEvent)
                    .success();
        }
        return result;
    }

    @GET
    @Path("users/{userId}/groups")
    @Produces(MediaType.APPLICATION_JSON)
    public List<GroupService.UserGroupSummary> getUserGroups(@PathParam("userId") String userId) {
        context.requireAnyRealmRole(VIEW_ROLES);
        return problems(() -> service().getUserGroups(userId));
    }

    // -------------------------------------------------------------------------
    // Functional groups & membership with expiry
    // -------------------------------------------------------------------------

    @GET
    @Path("functional-groups")
    @Produces(MediaType.APPLICATION_JSON)
    public List<GroupService.FunctionalGroupSummary> listFunctionalGroups() {
        context.requireAnyRealmRole(VIEW_ROLES);
        return problems(() -> service().listFunctionalGroups());
    }

    @POST
    @Path("functional-groups")
    @Consumes(MediaType.APPLICATION_JSON)
    @Produces(MediaType.APPLICATION_JSON)
    public Response createFunctionalGroup(GroupService.CreateFunctionalGroupRequest request) {
        context.requireAnyRealmRole(LockheadRoles.IAM_ADMIN);
        GroupService.FunctionalGroupDetail created = problems(() -> service().createFunctionalGroup(request));
        recordGroupEvent(OperationType.CREATE, created.id(), "functional_group.created",
                request == null ? null : request.reason, Map.of("path", created.path()));
        return Response.status(Response.Status.CREATED).entity(created).build();
    }

    @GET
    @Path("functional-groups/{id}")
    @Produces(MediaType.APPLICATION_JSON)
    public GroupService.FunctionalGroupDetail getFunctionalGroup(@PathParam("id") String id) {
        context.requireAnyRealmRole(VIEW_ROLES);
        return problems(() -> service().getFunctionalGroup(id));
    }

    @PUT
    @Path("functional-groups/{id}")
    @Consumes(MediaType.APPLICATION_JSON)
    @Produces(MediaType.APPLICATION_JSON)
    public GroupService.FunctionalGroupDetail updateFunctionalGroup(@PathParam("id") String id,
            GroupService.UpdateFunctionalGroupRequest request) {
        context.requireAnyRealmRole(LockheadRoles.IAM_ADMIN);
        GroupService.FunctionalGroupDetail updated = problems(() -> service().updateFunctionalGroup(id, request));
        recordGroupEvent(OperationType.UPDATE, id, "functional_group.updated",
                request == null ? null : request.reason, Map.of("path", updated.path()));
        return updated;
    }

    @DELETE
    @Path("functional-groups/{id}")
    @Consumes(MediaType.APPLICATION_JSON)
    @Produces(MediaType.APPLICATION_JSON)
    public Response deleteFunctionalGroup(@PathParam("id") String id, @QueryParam("reason") String queryReason,
            ReasonRequest body) {
        context.requireAnyRealmRole(LockheadRoles.IAM_ADMIN);
        String reason = resolveReason(queryReason, body);
        problems(() -> {
            service().deleteFunctionalGroup(id, reason);
            return null;
        });
        recordGroupEvent(OperationType.DELETE, id, "functional_group.deleted", reason, Map.of("groupId", id));
        return Response.noContent().build();
    }

    @POST
    @Path("functional-groups/{id}/members")
    @Consumes(MediaType.APPLICATION_JSON)
    @Produces(MediaType.APPLICATION_JSON)
    public Response addFunctionalGroupMember(@PathParam("id") String id,
            GroupService.AddFunctionalMemberRequest request) {
        context.requireAnyRealmRole(LockheadRoles.IAM_ADMIN);
        String reason = request == null ? null : request.reason;
        context.action()
                .operation(OperationType.CREATE)
                .resource(GROUP_RESOURCE_TYPE)
                .path("functional-groups", id, "members")
                .reason(reason)
                .validate();
        GroupService.FunctionalMember member = problems(() -> service().addFunctionalGroupMember(id, request));
        Map<String, Object> event = new LinkedHashMap<>();
        event.put("type", GroupLifecycleHook.GROUP_CHANGED);
        event.put("action", "member.added");
        event.put("groupId", id);
        event.put("userId", member.userId());
        if (member.expiresAt() != null) {
            event.put("expiresAt", member.expiresAt());
        }
        context.action()
                .operation(OperationType.CREATE)
                .resource(GROUP_RESOURCE_TYPE)
                .path("functional-groups", id, "members", member.userId())
                .representation(event)
                .reason(reason)
                .record();
        return Response.status(Response.Status.CREATED).entity(member).build();
    }

    @DELETE
    @Path("functional-groups/{id}/members/{userId}")
    @Consumes(MediaType.APPLICATION_JSON)
    @Produces(MediaType.APPLICATION_JSON)
    public Response removeFunctionalGroupMember(@PathParam("id") String id, @PathParam("userId") String userId,
            @QueryParam("reason") String queryReason, ReasonRequest body) {
        context.requireAnyRealmRole(LockheadRoles.IAM_ADMIN);
        String reason = resolveReason(queryReason, body);
        problems(() -> {
            service().removeFunctionalGroupMember(id, userId, reason);
            return null;
        });
        recordGroupEvent(OperationType.DELETE, id, "member.removed", reason,
                Map.of("groupId", id, "userId", userId));
        return Response.noContent().build();
    }

    @POST
    @Path("expire-memberships")
    @Produces(MediaType.APPLICATION_JSON)
    public GroupExpiryJob.Result expireMemberships() {
        context.requireAnyRealmRole(LockheadRoles.IAM_ADMIN);
        GroupExpiryJob.Result result = new GroupExpiryJob(clock, hook).run(context.session(), context.realm());
        if (result.expiredRemoved() > 0) {
            Map<String, Object> event = new LinkedHashMap<>();
            event.put("type", GroupLifecycleHook.GROUP_CHANGED);
            event.put("action", "memberships.expired");
            event.put("expiredRemoved", result.expiredRemoved());
            context.adminEvent()
                    .operation(OperationType.ACTION)
                    .resource(GROUP_RESOURCE_TYPE)
                    .resourcePath("expire-memberships")
                    .representation(event)
                    .success();
        }
        return result;
    }

    @GET
    @Path("change-history")
    @Produces(MediaType.APPLICATION_JSON)
    public List<GroupLifecycleHook.GroupChangedEvent> getChangeHistory() {
        context.requireAnyRealmRole(VIEW_ROLES);
        return GroupLifecycleHooks.history(context.realm().getId());
    }

    // -------------------------------------------------------------------------
    // Helpers
    // -------------------------------------------------------------------------

    private GroupService service() {
        return new GroupService(context.session(), context.realm(), clock, hook);
    }

    private void recordGroupEvent(OperationType operation, String groupId, String action, String reason,
            Map<String, Object> details) {
        Map<String, Object> event = new LinkedHashMap<>(details);
        event.put("type", GroupLifecycleHook.GROUP_CHANGED);
        event.put("action", action);
        event.put("groupId", groupId);
        if (reason != null && !reason.isBlank()) {
            context.action()
                    .operation(operation)
                    .resource(GROUP_RESOURCE_TYPE)
                    .path("groups", groupId)
                    .representation(event)
                    .reason(reason)
                    .record();
        } else {
            context.adminEvent()
                    .operation(operation)
                    .resource(GROUP_RESOURCE_TYPE)
                    .resourcePath("groups", groupId)
                    .representation(event)
                    .success();
        }
    }

    private static String resolveReason(String queryReason, ReasonRequest body) {
        if (queryReason != null && !queryReason.isBlank()) {
            return queryReason.strip();
        }
        return body == null || body.reason == null ? null : body.reason.strip();
    }

    private static <T> T problems(Supplier<T> call) {
        try {
            return call.get();
        } catch (GroupsProblem problem) {
            if (problem.status() == 404) {
                throw new NotFoundException(problem.getMessage(), problem.toException().getResponse());
            }
            throw problem.toException();
        }
    }
}
