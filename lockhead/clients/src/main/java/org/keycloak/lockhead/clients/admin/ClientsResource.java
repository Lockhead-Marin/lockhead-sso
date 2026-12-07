package org.keycloak.lockhead.clients.admin;

import java.time.Clock;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Supplier;

import jakarta.ws.rs.Consumes;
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
import org.keycloak.lockhead.clients.BackChannelLogoutProbe;
import org.keycloak.lockhead.clients.ClientAttributes;
import org.keycloak.lockhead.clients.ClientCatalog;
import org.keycloak.lockhead.clients.ClientGovernanceService;
import org.keycloak.lockhead.clients.ClientProblem;
import org.keycloak.lockhead.clients.ClientRegistrationRequest;
import org.keycloak.lockhead.clients.ClientValidation;
import org.keycloak.lockhead.common.LockheadRoles;
import org.keycloak.lockhead.common.admin.LockheadAdminContext;
import org.keycloak.models.ClientModel;
import org.keycloak.models.UserModel;

/**
 * {@code /admin/realms/{realm}/lockhead-clients}:
 * <ul>
 * <li>{@code GET /}: connected app catalog with search, filters, and summary stats (MH-34),
 * {@code iam.admin}, {@code iam.auditor};</li>
 * <li>{@code GET /stats}: summary statistics for the 4 MH-34 stat cards, {@code iam.admin}, {@code iam.auditor};</li>
 * <li>{@code POST /validate}: wizard step or full payload validation (MH-27, MH-28), {@code iam.admin};</li>
 * <li>{@code POST /}: register a connected app with secure defaults and return any generated secret once (MH-27..29,
 * LH-D07), {@code iam.admin};</li>
 * <li>{@code GET /{id}}: connected app detail (never returns {@code secret}), {@code iam.admin},
 * {@code iam.auditor};</li>
 * <li>{@code PUT /{id}}: update a connected app (queues approval if production), {@code iam.admin};</li>
 * <li>{@code POST /{id}/suspend} and {@code POST /{id}/resume}: suspend or resume with mandatory reason and session
 * revocation, {@code iam.admin};</li>
 * <li>{@code POST /{id}/approve}: approve a pending production client change, {@code iam.approver} (distinct from
 * requester);</li>
 * <li>{@code POST /probe}: run back-channel logout health probes on demand, {@code iam.admin}.</li>
 * </ul>
 */
public class ClientsResource {

    public static final String RESOURCE_TYPE = "LOCKHEAD_CLIENT";
    public static final String CLIENT_CREATED = "client.created";
    public static final String CLIENT_UPDATED = "client.updated";
    public static final String CLIENT_SUSPENDED = "client.suspended";
    public static final String CLIENT_RESUMED = "client.resumed";
    public static final String CLIENT_APPROVED = "client.approved";

    private static final String[] VIEW_ROLES = { LockheadRoles.IAM_ADMIN, LockheadRoles.IAM_AUDITOR };

    private final LockheadAdminContext context;
    private final Clock clock;
    private final BackChannelLogoutProbe.UrlProber prober;

    public ClientsResource(LockheadAdminContext context) {
        this(context, Clock.systemUTC(), null);
    }

    public ClientsResource(LockheadAdminContext context, Clock clock, BackChannelLogoutProbe.UrlProber prober) {
        this.context = context;
        this.clock = clock;
        this.prober = prober;
    }

    /** Request body for {@code POST /{id}/suspend}, {@code POST /{id}/resume}, and {@code POST /{id}/approve}. */
    public static class ReasonRequest {
        public String reason;
    }

    @GET
    @Produces(MediaType.APPLICATION_JSON)
    public ClientCatalog.CatalogPage list(
            @QueryParam("search") String search,
            @QueryParam("environment") String environment,
            @QueryParam("type") String type,
            @QueryParam("state") String state,
            @QueryParam("first") @DefaultValue("0") int first,
            @QueryParam("max") @DefaultValue("" + ClientCatalog.DEFAULT_MAX) int max) {
        context.requireAnyRealmRole(VIEW_ROLES);
        return problems(() -> {
            if (first < 0 || max < 1 || max > 100) {
                throw ClientProblem.invalid("max", "first must be at least 0 and max between 1 and 100");
            }
            return catalog().page(new ClientCatalog.Filter(search, environment, type, state), first, max);
        });
    }

    @GET
    @Path("clients")
    @Produces(MediaType.APPLICATION_JSON)
    public ClientCatalog.CatalogPage listAlias(
            @QueryParam("search") String search,
            @QueryParam("environment") String environment,
            @QueryParam("type") String type,
            @QueryParam("state") String state,
            @QueryParam("first") @DefaultValue("0") int first,
            @QueryParam("max") @DefaultValue("" + ClientCatalog.DEFAULT_MAX) int max) {
        return list(search, environment, type, state, first, max);
    }

    @GET
    @Path("stats")
    @Produces(MediaType.APPLICATION_JSON)
    public ClientCatalog.CatalogStats stats() {
        context.requireAnyRealmRole(VIEW_ROLES);
        return catalog().stats();
    }

    @POST
    @Path("validate")
    @Consumes(MediaType.APPLICATION_JSON)
    @Produces(MediaType.APPLICATION_JSON)
    public Map<String, Object> validate(ClientRegistrationRequest request) {
        context.requireAnyRealmRole(LockheadRoles.IAM_ADMIN);
        ClientValidation.ValidationResult result = problems(() -> {
            ClientValidation.ValidationResult r = service().validate(request);
            r.throwIfInvalid();
            return r;
        });
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("valid", result.valid());
        body.put("errors", result.errors());
        return body;
    }

    @POST
    @Consumes(MediaType.APPLICATION_JSON)
    @Produces(MediaType.APPLICATION_JSON)
    public Response create(ClientRegistrationRequest request) {
        context.requireAnyRealmRole(LockheadRoles.IAM_ADMIN);
        ClientGovernanceService.CreatedClient created = problems(() -> service().create(request, callerName()));
        ClientModel client = created.client();

        Map<String, Object> body = new LinkedHashMap<>();
        body.put("id", client.getId());
        body.put("clientId", client.getClientId());
        body.put("name", client.getName());
        body.put("protocol", client.getProtocol());
        body.put("environment", client.getAttribute(ClientAttributes.ENVIRONMENT));
        body.put("minAcr", client.getAttribute(ClientAttributes.MIN_ACR));
        body.put("ownerBusiness", client.getAttribute(ClientAttributes.OWNER_BUSINESS));
        body.put("ownerTech", client.getAttribute(ClientAttributes.OWNER_TECH));
        body.put("state", client.getAttribute(ClientAttributes.STATE));
        body.put("enabled", client.isEnabled());
        body.put("clientAuthenticatorType", client.getClientAuthenticatorType());
        if (created.oneTimeSecret() != null) {
            body.put("secret", created.oneTimeSecret());
            body.put("secretExpiresAt", created.secretExpiresAt().toString());
        }
        if (created.approvalTicket() != null) {
            body.put("approvalRequestId", created.approvalTicket().requestId());
            body.put("approvalKind", created.approvalTicket().kind());
            body.put("approvalStatus", created.approvalTicket().status());
        }

        Map<String, Object> event = new LinkedHashMap<>(body);
        event.remove("secret");
        event.put("type", CLIENT_CREATED);
        context.adminEvent().operation(OperationType.CREATE).resource(RESOURCE_TYPE)
                .resourcePath("clients", client.getId())
                .representation(event)
                .success();

        return Response.status(Response.Status.CREATED).entity(body).build();
    }

    @POST
    @Path("clients")
    @Consumes(MediaType.APPLICATION_JSON)
    @Produces(MediaType.APPLICATION_JSON)
    public Response createAlias(ClientRegistrationRequest request) {
        return create(request);
    }

    @GET
    @Path("{id}")
    @Produces(MediaType.APPLICATION_JSON)
    public ClientCatalog.ClientDetail get(@PathParam("id") String id) {
        context.requireAnyRealmRole(VIEW_ROLES);
        return catalog().detail(findClient(id));
    }

    @GET
    @Path("clients/{id}")
    @Produces(MediaType.APPLICATION_JSON)
    public ClientCatalog.ClientDetail getAlias(@PathParam("id") String id) {
        return get(id);
    }

    @PUT
    @Path("{id}")
    @Consumes(MediaType.APPLICATION_JSON)
    @Produces(MediaType.APPLICATION_JSON)
    public Map<String, Object> update(@PathParam("id") String id, ClientRegistrationRequest request) {
        context.requireAnyRealmRole(LockheadRoles.IAM_ADMIN);
        ClientModel client = findClient(id);
        ClientGovernanceService.UpdatedClient updated = problems(
                () -> service().update(client, request, callerName()));

        Map<String, Object> body = new LinkedHashMap<>();
        body.put("id", client.getId());
        body.put("clientId", client.getClientId());
        body.put("name", client.getName());
        body.put("environment", client.getAttribute(ClientAttributes.ENVIRONMENT));
        body.put("state", client.getAttribute(ClientAttributes.STATE));
        body.put("enabled", client.isEnabled());
        body.put("pendingApproval", updated.pendingApproval());
        if (updated.approvalTicket() != null) {
            body.put("approvalRequestId", updated.approvalTicket().requestId());
            body.put("approvalKind", updated.approvalTicket().kind());
            body.put("approvalStatus", updated.approvalTicket().status());
        }

        Map<String, Object> event = new LinkedHashMap<>(body);
        event.put("type", CLIENT_UPDATED);
        context.adminEvent().operation(OperationType.UPDATE).resource(RESOURCE_TYPE)
                .resourcePath("clients", client.getId())
                .representation(event)
                .success();
        return body;
    }

    @PUT
    @Path("clients/{id}")
    @Consumes(MediaType.APPLICATION_JSON)
    @Produces(MediaType.APPLICATION_JSON)
    public Map<String, Object> updateAlias(@PathParam("id") String id, ClientRegistrationRequest request) {
        return update(id, request);
    }

    @POST
    @Path("{id}/suspend")
    @Consumes(MediaType.APPLICATION_JSON)
    @Produces(MediaType.APPLICATION_JSON)
    public Map<String, Object> suspend(@PathParam("id") String id, ReasonRequest request) {
        context.requireAnyRealmRole(LockheadRoles.IAM_ADMIN);
        String reason = request == null ? null : request.reason;
        context.action().resource(RESOURCE_TYPE).path("clients", id, "suspend").reason(reason).validate();
        ClientModel client = findClient(id);
        ClientGovernanceService.SuspendResult result = problems(
                () -> service().suspend(client, reason, callerName()));

        Map<String, Object> body = new LinkedHashMap<>();
        body.put("id", client.getId());
        body.put("clientId", client.getClientId());
        body.put("state", result.state());
        body.put("enabled", result.enabled());
        body.put("revokedSessions", result.revokedSessions());

        Map<String, Object> event = new LinkedHashMap<>(body);
        event.put("type", CLIENT_SUSPENDED);
        context.action().resource(RESOURCE_TYPE).path("clients", client.getId(), "suspend")
                .representation(event)
                .reason(reason)
                .record();
        return body;
    }

    @POST
    @Path("clients/{id}/suspend")
    @Consumes(MediaType.APPLICATION_JSON)
    @Produces(MediaType.APPLICATION_JSON)
    public Map<String, Object> suspendAlias(@PathParam("id") String id, ReasonRequest request) {
        return suspend(id, request);
    }

    @POST
    @Path("{id}/resume")
    @Consumes(MediaType.APPLICATION_JSON)
    @Produces(MediaType.APPLICATION_JSON)
    public Map<String, Object> resume(@PathParam("id") String id, ReasonRequest request) {
        context.requireAnyRealmRole(LockheadRoles.IAM_ADMIN);
        String reason = request == null ? null : request.reason;
        context.action().resource(RESOURCE_TYPE).path("clients", id, "resume").reason(reason).validate();
        ClientModel client = findClient(id);
        ClientGovernanceService.SuspendResult result = problems(
                () -> service().resume(client, reason, callerName()));

        Map<String, Object> body = new LinkedHashMap<>();
        body.put("id", client.getId());
        body.put("clientId", client.getClientId());
        body.put("state", result.state());
        body.put("enabled", result.enabled());

        Map<String, Object> event = new LinkedHashMap<>(body);
        event.put("type", CLIENT_RESUMED);
        context.action().resource(RESOURCE_TYPE).path("clients", client.getId(), "resume")
                .representation(event)
                .reason(reason)
                .record();
        return body;
    }

    @POST
    @Path("clients/{id}/resume")
    @Consumes(MediaType.APPLICATION_JSON)
    @Produces(MediaType.APPLICATION_JSON)
    public Map<String, Object> resumeAlias(@PathParam("id") String id, ReasonRequest request) {
        return resume(id, request);
    }

    @POST
    @Path("{id}/approve")
    @Consumes(MediaType.APPLICATION_JSON)
    @Produces(MediaType.APPLICATION_JSON)
    public Map<String, Object> approve(@PathParam("id") String id, ReasonRequest request) {
        context.requireAnyRealmRole(LockheadRoles.IAM_APPROVER);
        String reason = request == null ? null : request.reason;
        context.action().resource(RESOURCE_TYPE).path("clients", id, "approve").reason(reason).validate();
        ClientModel client = findClient(id);
        problems(() -> service().approveProduction(client, callerName(), reason));

        Map<String, Object> body = new LinkedHashMap<>();
        body.put("id", client.getId());
        body.put("clientId", client.getClientId());
        body.put("state", client.getAttribute(ClientAttributes.STATE));
        body.put("enabled", client.isEnabled());
        body.put("approvalStatus", client.getAttribute(ClientAttributes.APPROVAL_STATUS));

        Map<String, Object> event = new LinkedHashMap<>(body);
        event.put("type", CLIENT_APPROVED);
        context.action().resource(RESOURCE_TYPE).path("clients", client.getId(), "approve")
                .representation(event)
                .reason(reason)
                .record();
        return body;
    }

    @POST
    @Path("clients/{id}/approve")
    @Consumes(MediaType.APPLICATION_JSON)
    @Produces(MediaType.APPLICATION_JSON)
    public Map<String, Object> approveAlias(@PathParam("id") String id, ReasonRequest request) {
        return approve(id, request);
    }

    @POST
    @Path("probe")
    @Produces(MediaType.APPLICATION_JSON)
    public BackChannelLogoutProbe.ProbeSummary probe() {
        context.requireAnyRealmRole(LockheadRoles.IAM_ADMIN);
        BackChannelLogoutProbe runner = prober == null
                ? new BackChannelLogoutProbe()
                : new BackChannelLogoutProbe(clock, prober);
        return runner.run(context.realm());
    }

    private ClientModel findClient(String idOrClientId) {
        ClientModel client = context.realm().getClientById(idOrClientId);
        if (client == null) {
            client = context.realm().getClientByClientId(idOrClientId);
        }
        if (client == null || ClientAttributes.SYSTEM_CLIENTS.contains(client.getClientId())) {
            throw new NotFoundException("Client not found");
        }
        return client;
    }

    private ClientGovernanceService service() {
        return new ClientGovernanceService(context.session(), context.realm(), clock);
    }

    private ClientCatalog catalog() {
        return new ClientCatalog(context.session(), context.realm(), clock);
    }

    private String callerName() {
        UserModel caller = context.caller();
        if (caller == null) {
            return "admin";
        }
        return caller.getUsername() != null ? caller.getUsername() : caller.getId();
    }

    private static <T> T problems(Supplier<T> call) {
        try {
            return call.get();
        } catch (ClientProblem problem) {
            throw problem.toException();
        }
    }
}
