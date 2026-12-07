package org.keycloak.lockhead.events.admin;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.time.format.DateTimeParseException;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import jakarta.ws.rs.GET;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.QueryParam;
import jakarta.ws.rs.WebApplicationException;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;

import org.keycloak.events.admin.OperationType;
import org.keycloak.lockhead.common.LockheadRoles;
import org.keycloak.lockhead.common.admin.LockheadAdminContext;
import org.keycloak.lockhead.common.admin.LockheadAdminResourceProviderFactory;
import org.keycloak.lockhead.events.EventSearch;
import org.keycloak.lockhead.events.jpa.AuthEventEntity;
import org.keycloak.models.UserModel;

/**
 * Event search and export, {@code /admin/realms/{realm}/lockhead-events/events} (FR-SSO-12.05, MH-33).
 * <ul>
 * <li>{@code GET events}: JSON array, newest first, paged with {@code first} and {@code max} (at most 100).</li>
 * <li>{@code GET events/count}: number of matching events.</li>
 * <li>{@code GET events/export}: CSV of matching events (at most 10,000), recorded as an admin event.</li>
 * </ul>
 * Filters: {@code user} (id or username), {@code ip}, {@code type} (repeat or comma separated), {@code category}
 * ({@code USER}, {@code ADMIN}), {@code client}, {@code risk} (repeat or comma separated), {@code result}
 * ({@code SUCCESS}, {@code FAILURE}), {@code from} and {@code to} (epoch milliseconds, ISO-8601 instant or date;
 * {@code to} exclusive). Roles: {@code iam.admin} and {@code iam.auditor} for all three (role matrix in
 * tokens-api-events.md); only {@code iam.admin} sees the {@code error} reason of failed events.
 */
public class LockheadEventsAdminResourceProviderFactory extends LockheadAdminResourceProviderFactory {

    public static final String ID = "lockhead-events";
    public static final String EXPORT_RESOURCE_TYPE = "LOCKHEAD_EVENTS";
    static final int MAX_PAGE = 100;
    static final int MAX_EXPORT = 10000;

    @Override
    public String getId() {
        return ID;
    }

    @Override
    protected Object createResource(LockheadAdminContext context) {
        return new EventsResource(context);
    }

    public static class EventsResource {

        private final LockheadAdminContext context;

        public EventsResource(LockheadAdminContext context) {
            this.context = context;
        }

        @GET
        @Path("events")
        @Produces(MediaType.APPLICATION_JSON)
        public List<AuthEventRepresentation> search(@QueryParam("user") String user, @QueryParam("ip") String ip,
                @QueryParam("type") List<String> types, @QueryParam("category") String category,
                @QueryParam("client") String client, @QueryParam("risk") List<String> risks,
                @QueryParam("result") String result, @QueryParam("from") String from, @QueryParam("to") String to,
                @QueryParam("first") Integer first, @QueryParam("max") Integer max) {
            requireReader();
            int pageSize = max == null ? MAX_PAGE : max;
            if (pageSize < 0 || pageSize > MAX_PAGE) {
                throw badRequest("max must be between 0 and " + MAX_PAGE);
            }
            if (first != null && first < 0) {
                throw badRequest("first must not be negative");
            }
            boolean showError = canSeeErrors();
            return search(user, ip, types, category, client, risks, result, from, to)
                    .first(first == null ? 0 : first).max(pageSize).list().stream()
                    .map(e -> AuthEventRepresentation.of(e, showError))
                    .toList();
        }

        @GET
        @Path("events/count")
        @Produces(MediaType.APPLICATION_JSON)
        public long count(@QueryParam("user") String user, @QueryParam("ip") String ip,
                @QueryParam("type") List<String> types, @QueryParam("category") String category,
                @QueryParam("client") String client, @QueryParam("risk") List<String> risks,
                @QueryParam("result") String result, @QueryParam("from") String from, @QueryParam("to") String to) {
            requireReader();
            return search(user, ip, types, category, client, risks, result, from, to).count();
        }

        @GET
        @Path("events/export")
        @Produces("text/csv")
        public Response export(@QueryParam("user") String user, @QueryParam("ip") String ip,
                @QueryParam("type") List<String> types, @QueryParam("category") String category,
                @QueryParam("client") String client, @QueryParam("risk") List<String> risks,
                @QueryParam("result") String result, @QueryParam("from") String from, @QueryParam("to") String to) {
            requireExporter();
            boolean showError = canSeeErrors();
            List<AuthEventRepresentation> rows = search(user, ip, types, category, client, risks, result, from, to)
                    .max(MAX_EXPORT).list().stream()
                    .map(e -> AuthEventRepresentation.of(e, showError))
                    .toList();
            Map<String, String> filters = new LinkedHashMap<>();
            filters.put("user", user);
            filters.put("ip", ip);
            filters.put("type", join(types));
            filters.put("category", category);
            filters.put("client", client);
            filters.put("risk", join(risks));
            filters.put("result", result);
            filters.put("from", from);
            filters.put("to", to);
            var adminEvent = context.adminEvent().operation(OperationType.ACTION).resource(EXPORT_RESOURCE_TYPE)
                    .resourcePath(ID, "events", "export");
            filters.forEach((k, v) -> {
                if (v != null && !v.isBlank()) {
                    adminEvent.detail("filter_" + k, v);
                }
            });
            adminEvent.detail("rows", Integer.toString(rows.size())).success();
            return Response.ok(EventsCsv.write(rows), "text/csv; charset=utf-8")
                    .header("Content-Disposition", "attachment; filename=\"lockhead-events.csv\"")
                    .build();
        }

        private EventSearch search(String user, String ip, List<String> types, String category, String client,
                List<String> risks, String result, String from, String to) {
            Long fromMillis = time("from", from);
            Long toMillis = time("to", to);
            if (fromMillis != null && toMillis != null && fromMillis >= toMillis) {
                throw badRequest("from must be before to");
            }
            return EventSearch.realm(context.session(), context.realm().getId())
                    .user(userId(user))
                    .ipAddress(blankToNull(ip))
                    .types(upper(split(types)))
                    .category(oneOf("category", upper(blankToNull(category)), AuthEventEntity.CATEGORY_USER,
                            AuthEventEntity.CATEGORY_ADMIN))
                    .client(blankToNull(client))
                    .risks(split(risks).stream().map(r -> r.toLowerCase(Locale.ROOT)).toList())
                    .result(oneOf("result", upper(blankToNull(result)), AuthEventEntity.RESULT_SUCCESS,
                            AuthEventEntity.RESULT_FAILURE))
                    .from(fromMillis)
                    .to(toMillis);
        }

        /** Readers: role matrix row "Events: search, export | admin, auditor". */
        private void requireReader() {
            context.requireAnyRealmRole(LockheadRoles.IAM_ADMIN, LockheadRoles.IAM_AUDITOR);
        }

        /** Same roles as reading: the role matrix lets auditors export; every export is an admin event. */
        private void requireExporter() {
            context.requireAnyRealmRole(LockheadRoles.IAM_ADMIN, LockheadRoles.IAM_AUDITOR);
        }

        private boolean canSeeErrors() {
            return context.hasAnyRealmRole(LockheadRoles.IAM_ADMIN);
        }

        /** Accepts a user id or a username; an unknown value is used as an id (the user may be deleted). */
        private String userId(String user) {
            String value = blankToNull(user);
            if (value == null) {
                return null;
            }
            UserModel byId = context.session().users().getUserById(context.realm(), value);
            if (byId != null) {
                return byId.getId();
            }
            UserModel byName = context.session().users().getUserByUsername(context.realm(), value);
            return byName != null ? byName.getId() : value;
        }
    }

    static Long time(String name, String value) {
        String v = blankToNull(value);
        if (v == null) {
            return null;
        }
        try {
            if (v.chars().allMatch(Character::isDigit)) {
                return Long.parseLong(v);
            }
            if (v.length() == 10) {
                return LocalDate.parse(v).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli();
            }
            return Instant.parse(v).toEpochMilli();
        } catch (NumberFormatException | DateTimeParseException e) {
            throw badRequest(name + " must be epoch milliseconds, an ISO-8601 instant or a date");
        }
    }

    static List<String> split(List<String> values) {
        if (values == null) {
            return List.of();
        }
        return values.stream()
                .filter(v -> v != null)
                .flatMap(v -> Arrays.stream(v.split(",")))
                .map(String::strip)
                .filter(v -> !v.isEmpty())
                .toList();
    }

    private static List<String> upper(List<String> values) {
        return values.stream().map(v -> v.toUpperCase(Locale.ROOT)).toList();
    }

    private static String upper(String value) {
        return value == null ? null : value.toUpperCase(Locale.ROOT);
    }

    private static String oneOf(String name, String value, String... allowed) {
        if (value == null || Arrays.asList(allowed).contains(value)) {
            return value;
        }
        throw badRequest(name + " must be one of " + String.join(", ", allowed));
    }

    private static String join(List<String> values) {
        return String.join(",", split(values));
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.strip();
    }

    /** 400 as RFC 9457 Problem Details. */
    static WebApplicationException badRequest(String detail) {
        Map<String, Object> problem = new LinkedHashMap<>();
        problem.put("type", "about:blank");
        problem.put("title", "Bad Request");
        problem.put("status", 400);
        problem.put("detail", detail);
        return new WebApplicationException(detail,
                Response.status(Response.Status.BAD_REQUEST).type("application/problem+json").entity(problem).build());
    }
}
