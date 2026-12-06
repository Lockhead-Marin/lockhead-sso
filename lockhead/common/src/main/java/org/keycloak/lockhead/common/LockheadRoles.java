package org.keycloak.lockhead.common;

import java.util.List;

/**
 * Coarse realm roles of decision LH-D06 (lockhead/wiki/decisions.md).
 */
public final class LockheadRoles {

    public static final String STAFF = "staff";
    public static final String CONTRACTOR = "contractor";
    public static final String IAM_ADMIN = "iam.admin";
    public static final String IAM_APPROVER = "iam.approver";
    public static final String IAM_AUDITOR = "iam.auditor";
    public static final String IAM_HELPDESK = "iam.helpdesk";

    /** All coarse realm roles, in the order of LH-D06. */
    public static final List<String> ALL = List.of(STAFF, CONTRACTOR, IAM_ADMIN, IAM_APPROVER, IAM_AUDITOR, IAM_HELPDESK);

    /** The administrative roles that may call Lockhead admin endpoints at all. */
    public static final List<String> IAM_ROLES = List.of(IAM_ADMIN, IAM_APPROVER, IAM_AUDITOR, IAM_HELPDESK);

    private LockheadRoles() {
    }
}
