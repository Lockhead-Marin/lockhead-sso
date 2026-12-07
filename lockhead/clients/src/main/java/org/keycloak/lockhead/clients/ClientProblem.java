package org.keycloak.lockhead.clients;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

import jakarta.ws.rs.core.Response;

import org.keycloak.services.ErrorResponseException;

/**
 * A refused client governance request, formatted as RFC 9457 Problem Details naming the offending field(s).
 */
public class ClientProblem extends RuntimeException {

    public static final String MEDIA_TYPE = "application/problem+json";
    public static final String TYPE_PREFIX = "urn:lockhead:problem:";

    private final String type;
    private final String title;
    private final int status;
    private final String field;
    private final Map<String, String> errors;

    private ClientProblem(String type, String title, int status, String field, String detail,
            Map<String, String> errors) {
        super(detail);
        this.type = type;
        this.title = title;
        this.status = status;
        this.field = field;
        this.errors = errors == null ? Map.of() : Collections.unmodifiableMap(new LinkedHashMap<>(errors));
    }

    /** 400: a single field is missing or invalid. */
    public static ClientProblem invalid(String field, String detail) {
        Map<String, String> map = new LinkedHashMap<>();
        if (field != null) {
            map.put(field, detail);
        }
        return new ClientProblem("invalid", "Invalid value", 400, field, detail, map);
    }

    /** 400: one or more fields failed validation. */
    public static ClientProblem invalid(Map<String, String> errors) {
        if (errors == null || errors.isEmpty()) {
            return invalid(null, "Validation failed");
        }
        Map.Entry<String, String> first = errors.entrySet().iterator().next();
        return new ClientProblem("invalid", "Invalid value", 400, first.getKey(), first.getValue(), errors);
    }

    /** 409: a unique client identifier is already used in the realm. */
    public static ClientProblem duplicate(String field, String detail) {
        Map<String, String> map = field == null ? Map.of() : Map.of(field, detail);
        return new ClientProblem("duplicate", "Duplicate value", 409, field, detail, map);
    }

    /** 409: the client is not in a state that allows the operation. */
    public static ClientProblem conflict(String detail) {
        return new ClientProblem("conflict", "Operation not allowed in this state", 409, null, detail, Map.of());
    }

    /** 403: caller is not permitted to perform the operation (for example, approving own production change). */
    public static ClientProblem forbidden(String detail) {
        return new ClientProblem("forbidden", "Forbidden", 403, null, detail, Map.of());
    }

    public String type() {
        return TYPE_PREFIX + type;
    }

    public String title() {
        return title;
    }

    public int status() {
        return status;
    }

    public String field() {
        return field;
    }

    public Map<String, String> errors() {
        return errors;
    }

    public Map<String, Object> body() {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("type", type());
        body.put("title", title);
        body.put("status", status);
        body.put("detail", getMessage());
        if (field != null) {
            body.put("field", field);
        }
        if (!errors.isEmpty()) {
            body.put("errors", errors);
        }
        return body;
    }

    /** Converts this problem to a JAX-RS {@link ErrorResponseException}. */
    public ErrorResponseException toException() {
        return new ErrorResponseException(Response.status(status).type(MEDIA_TYPE).entity(body()).build());
    }
}
