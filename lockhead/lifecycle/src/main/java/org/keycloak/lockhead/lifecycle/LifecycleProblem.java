package org.keycloak.lockhead.lifecycle;

import java.util.LinkedHashMap;
import java.util.Map;

import jakarta.ws.rs.core.Response;

import org.keycloak.services.ErrorResponseException;

/**
 * A refused lifecycle request, answered as RFC 9457 Problem Details naming the offending field.
 * The admin resource turns it into the HTTP response with {@link #toException()}, which also rolls back the
 * transaction.
 * <pre>
 * {"type": "urn:lockhead:problem:duplicate", "title": "Duplicate value", "status": 409,
 *  "detail": "employee_id E100 is already used", "field": "employee_id"}
 * </pre>
 */
public class LifecycleProblem extends RuntimeException {

    public static final String MEDIA_TYPE = "application/problem+json";
    public static final String TYPE_PREFIX = "urn:lockhead:problem:";

    private final String type;
    private final String title;
    private final int status;
    private final String field;

    private LifecycleProblem(String type, String title, int status, String field, String detail) {
        super(detail);
        this.type = type;
        this.title = title;
        this.status = status;
        this.field = field;
    }

    /** 400: a field is missing or invalid. */
    public static LifecycleProblem invalid(String field, String detail) {
        return new LifecycleProblem("invalid", "Invalid value", 400, field, detail);
    }

    /** 409: a unique value is already used by another account. */
    public static LifecycleProblem duplicate(String field, String detail) {
        return new LifecycleProblem("duplicate", "Duplicate value", 409, field, detail);
    }

    /** 409: the account is not in a state that allows the operation. */
    public static LifecycleProblem conflict(String detail) {
        return new LifecycleProblem("conflict", "Operation not allowed in this state", 409, null, detail);
    }

    public String type() {
        return TYPE_PREFIX + type;
    }

    public int status() {
        return status;
    }

    public String field() {
        return field;
    }

    public String title() {
        return title;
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
        return body;
    }

    /** The Problem Details response as an exception that rolls back the transaction. */
    public ErrorResponseException toException() {
        return new ErrorResponseException(Response.status(status).type(MEDIA_TYPE).entity(body()).build());
    }
}
