package org.keycloak.lockhead.groups;

import java.util.LinkedHashMap;
import java.util.Map;

import jakarta.ws.rs.core.Response;

import org.keycloak.services.ErrorResponseException;

/**
 * A refused group or organisation request, answered as RFC 9457 Problem Details ({@code application/problem+json}).
 */
public class GroupsProblem extends RuntimeException {

    public static final String MEDIA_TYPE = "application/problem+json";
    public static final String TYPE_PREFIX = "urn:lockhead:problem:";

    private final String type;
    private final String title;
    private final int status;
    private final String field;

    private GroupsProblem(String type, String title, int status, String field, String detail) {
        super(detail);
        this.type = type;
        this.title = title;
        this.status = status;
        this.field = field;
    }

    /** 400: a field is missing or invalid. */
    public static GroupsProblem invalid(String field, String detail) {
        return new GroupsProblem("invalid", "Invalid value", 400, field, detail);
    }

    /** 404: the requested group or user does not exist. */
    public static GroupsProblem notFound(String detail) {
        return new GroupsProblem("not-found", "Resource not found", 404, null, detail);
    }

    /** 403: the caller is not allowed to perform the operation. */
    public static GroupsProblem forbidden(String detail) {
        return new GroupsProblem("forbidden", "Operation forbidden", 403, null, detail);
    }

    /** 409: a unique value is already used by another group. */
    public static GroupsProblem duplicate(String field, String detail) {
        return new GroupsProblem("duplicate", "Duplicate value", 409, field, detail);
    }

    /** 409: the group or unit is in a state that prevents the operation (e.g. non-empty delete or referenced group). */
    public static GroupsProblem conflict(String detail) {
        return new GroupsProblem("conflict", "Operation not allowed in this state", 409, null, detail);
    }

    /** 409: conflict tied to a specific field. */
    public static GroupsProblem conflict(String field, String detail) {
        return new GroupsProblem("conflict", "Operation not allowed in this state", 409, field, detail);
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

    /** Turns this problem into an HTTP exception that rolls back the active transaction. */
    public ErrorResponseException toException() {
        return new ErrorResponseException(Response.status(status).type(MEDIA_TYPE).entity(body()).build());
    }
}
