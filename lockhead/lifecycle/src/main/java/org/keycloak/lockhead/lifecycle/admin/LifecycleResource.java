package org.keycloak.lockhead.lifecycle.admin;

import java.time.Clock;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.DefaultValue;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.NotFoundException;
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
import org.keycloak.lockhead.lifecycle.ActivationEmail;
import org.keycloak.lockhead.lifecycle.CreateUserRequest;
import org.keycloak.lockhead.lifecycle.LifecycleProblem;
import org.keycloak.lockhead.lifecycle.LifecycleService;
import org.keycloak.lockhead.lifecycle.LifecycleTime;
import org.keycloak.lockhead.lifecycle.ProfileUserCreator;
import org.keycloak.lockhead.lifecycle.UserListing;
import org.keycloak.lockhead.lifecycle.UserStatus;
import org.keycloak.models.UserModel;

/**
 * {@code /admin/realms/{realm}/lockhead-lifecycle}:
 * <ul>
 * <li>{@code POST users}: create a manual account (MH-21), {@code iam.admin};</li>
 * <li>{@code POST users/{id}/reactivate}: rehire, {@code iam.admin};</li>
 * <li>{@code GET users}, {@code GET users/stats}: user list and stat cards (MH-20), {@code iam.admin},
 * {@code iam.helpdesk}, {@code iam.auditor};</li>
 * <li>{@code GET users/export}: CSV of the filtered list, {@code iam.admin}, {@code iam.auditor}; logged.</li>
 * </ul>
 * Refusals are Problem Details ({@code application/problem+json}) naming the field.
 */
public class LifecycleResource {

    public static final String RESOURCE_TYPE = "LOCKHEAD_USER";
    /** Representation {@code type} of the admin event recorded on rehire; the outbox (LH-039) forwards it. */
    public static final String USER_REACTIVATED = "user.reactivated";
    public static final String USER_CREATED = "user.created";

    private static final String[] VIEW_ROLES = { LockheadRoles.IAM_ADMIN, LockheadRoles.IAM_HELPDESK,
            LockheadRoles.IAM_AUDITOR };

    private final LockheadAdminContext context;
    private final Clock clock = LifecycleTime.serverClock();

    public LifecycleResource(LockheadAdminContext context) {
        this.context = context;
    }

    /** Body of {@code POST users/{id}/reactivate}. */
    public static class ReactivateRequest {
        public String reason;
        /** Required for contractors and consultants. */
        public String expiresAt;
        /** Optional new sponsor. */
        public String sponsorEmployeeId;
    }

    @POST
    @Path("users")
    @Consumes(MediaType.APPLICATION_JSON)
    @Produces(MediaType.APPLICATION_JSON)
    public Response create(CreateUserRequest request) {
        context.requireAnyRealmRole(LockheadRoles.IAM_ADMIN);
        LifecycleService.Created created = problems(() -> service().create(request));
        UserModel user = created.user();
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("id", user.getId());
        body.put("username", user.getUsername());
        body.put("status", UserStatus.PENDING_ACTIVATION.value());
        body.put("activationEmailSent", created.activationEmailSent());

        Map<String, Object> event = new LinkedHashMap<>(body);
        event.put("type", USER_CREATED);
        context.action().operation(OperationType.CREATE).resource(RESOURCE_TYPE).path("users", user.getId())
                .representation(event).reason(request.justification).record();
        return Response.status(Response.Status.CREATED).entity(body).build();
    }

    @POST
    @Path("users/{id}/reactivate")
    @Consumes(MediaType.APPLICATION_JSON)
    @Produces(MediaType.APPLICATION_JSON)
    public Map<String, Object> reactivate(@PathParam("id") String id, ReactivateRequest request) {
        context.requireAnyRealmRole(LockheadRoles.IAM_ADMIN);
        String reason = request == null ? null : request.reason;
        context.action().resource(RESOURCE_TYPE).path("users", id, "reactivate").reason(reason).validate();
        UserModel user = user(id);
        boolean sent = problems(() -> {
            if (user.getId().equals(context.caller().getId())) {
                throw LifecycleProblem.conflict("Administrators cannot reactivate their own account");
            }
            return service().reactivate(user, request.expiresAt, request.sponsorEmployeeId);
        });

        Map<String, Object> body = new LinkedHashMap<>();
        body.put("id", user.getId());
        body.put("username", user.getUsername());
        body.put("status", UserStatus.PENDING_ACTIVATION.value());
        body.put("activationEmailSent", sent);
        Map<String, Object> event = new LinkedHashMap<>(body);
        event.put("type", USER_REACTIVATED);
        context.action().resource(RESOURCE_TYPE).path("users", id, "reactivate").representation(event)
                .reason(reason).record();
        return body;
    }

    @GET
    @Path("users")
    @Produces(MediaType.APPLICATION_JSON)
    public UserListing.Page list(@QueryParam("search") String search, @QueryParam("orgUnit") String orgUnit,
            @QueryParam("source") String source, @QueryParam("status") String status, @QueryParam("mfa") String mfa,
            @QueryParam("first") @DefaultValue("0") int first,
            @QueryParam("max") @DefaultValue("" + UserListing.DEFAULT_MAX) int max) {
        context.requireAnyRealmRole(VIEW_ROLES);
        return problems(() -> {
            if (first < 0 || max < 1 || max > 500) {
                throw LifecycleProblem.invalid("max", "first must be at least 0 and max between 1 and 500");
            }
            return listing().page(filter(search, orgUnit, source, status, mfa), first, max);
        });
    }

    @GET
    @Path("users/stats")
    @Produces(MediaType.APPLICATION_JSON)
    public Map<String, Integer> stats() {
        context.requireAnyRealmRole(VIEW_ROLES);
        return listing().stats();
    }

    @GET
    @Path("users/export")
    @Produces("text/csv")
    public Response export(@QueryParam("search") String search, @QueryParam("orgUnit") String orgUnit,
            @QueryParam("source") String source, @QueryParam("status") String status, @QueryParam("mfa") String mfa) {
        context.requireAnyRealmRole(LockheadRoles.IAM_ADMIN, LockheadRoles.IAM_AUDITOR);
        UserListing.Filter filter = problems(() -> filter(search, orgUnit, source, status, mfa));
        List<UserListing.Row> rows = problems(() -> listing().rows(filter));
        Map<String, Object> event = new LinkedHashMap<>();
        event.put("type", "users.exported");
        event.put("filter", filter.toString());
        event.put("rows", rows.size());
        context.adminEvent().operation(OperationType.ACTION).resource(RESOURCE_TYPE).resourcePath("users", "export")
                .representation(event).success();
        return Response.ok(UserListing.csv(rows), "text/csv; charset=utf-8")
                .header("Content-Disposition", "attachment; filename=\"users.csv\"")
                .build();
    }

    private UserListing.Filter filter(String search, String orgUnit, String source, String status, String mfa) {
        UserStatus.Mfa mfaFilter = null;
        if (mfa != null && !mfa.isBlank()) {
            try {
                mfaFilter = UserStatus.Mfa.valueOf(mfa.strip().toUpperCase(java.util.Locale.ROOT));
            } catch (IllegalArgumentException e) {
                throw LifecycleProblem.invalid("mfa", "mfa must be passkey, totp or none");
            }
        }
        return new UserListing.Filter(blankToNull(search), blankToNull(orgUnit), blankToNull(source),
                status == null || status.isBlank() ? null : UserStatus.parse(status.strip()), mfaFilter);
    }

    /** Runs the call, answering a {@link LifecycleProblem} as Problem Details. */
    private static <T> T problems(Supplier<T> call) {
        try {
            return call.get();
        } catch (LifecycleProblem problem) {
            throw problem.toException();
        }
    }

    private UserModel user(String id) {
        UserModel user = context.session().users().getUserById(context.realm(), id);
        if (user == null || user.getServiceAccountClientLink() != null) {
            throw new NotFoundException("User not found");
        }
        return user;
    }

    private LifecycleService service() {
        return new LifecycleService(context.session(), context.realm(), clock, ProfileUserCreator.INSTANCE,
                ActivationEmail::send);
    }

    private UserListing listing() {
        return new UserListing(context.session(), context.realm(), clock);
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.strip();
    }
}
