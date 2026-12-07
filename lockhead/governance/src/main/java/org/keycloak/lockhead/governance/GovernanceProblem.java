package org.keycloak.lockhead.governance;

import java.util.LinkedHashMap;
import java.util.Map;

import jakarta.ws.rs.core.Response;

import org.keycloak.services.ErrorResponseException;

/**
 * A refused governance operation, answered as RFC 9457 Problem Details.
 */
public class GovernanceProblem extends RuntimeException {

    public static final String MEDIA_TYPE = "application/problem+json";
    public static final String TYPE_PREFIX = "urn:lockhead:problem:";

    private final String type;
    private final String title;
    private final int status;
    private final String field;

    private GovernanceProblem(String type, String title, int status, String field, String detail) {
        super(detail);
        this.type = type;
        this.title = title;
        this.status = status;
        this.field = field;
    }

    /** 400: a field is missing or invalid. */
    public static GovernanceProblem invalid(String field, String detail) {
        return new GovernanceProblem("invalid", "Invalid value", 400, field, detail);
    }

    /** 403: caller is not allowed to perform the operation. */
    public static GovernanceProblem forbidden(String detail) {
        return new GovernanceProblem("forbidden", "Forbidden", 403, null, detail);
    }

    /** 403: requester attempted to approve or reject their own request (LH-D06, TC-SSO-17). */
    public static GovernanceProblem selfApproval(String detail) {
        return new GovernanceProblem("self-approval", "Self-approval forbidden", 403, null, detail);
    }

    /** 403: direct change to a production-gated object bypassed the approval workflow. */
    public static GovernanceProblem approvalRequired(String detail) {
        return new GovernanceProblem("approval-required", "Approval required", 403, null, detail);
    }

    /** 409: the request is not in a state that allows the operation. */
    public static GovernanceProblem conflict(String detail) {
        return new GovernanceProblem("conflict", "Operation not allowed in this state", 409, null, detail);
    }

    /** 409: the request has passed its 72-hour expiration window. */
    public static GovernanceProblem expired(String detail) {
        return new GovernanceProblem("expired", "Approval request expired", 409, null, detail);
    }

    /** 409: re-validation at apply time failed because target state drifted or diff is no longer valid. */
    public static GovernanceProblem revalidationFailed(String field, String detail) {
        return new GovernanceProblem("revalidation-failed", "Approval re-validation failed", 409, field, detail);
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
