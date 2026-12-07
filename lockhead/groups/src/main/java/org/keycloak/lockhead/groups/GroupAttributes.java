package org.keycloak.lockhead.groups;

import java.util.List;

/**
 * Group, user, client, and realm attribute names for Lockhead org units and functional groups
 * (lockhead/wiki/features/F07-groups-org.md, lockhead/wiki/data-model.md).
 */
public final class GroupAttributes {

    public static final String ORG_ROOT = "org";
    public static final String FUNC_ROOT = "func";
    public static final String ORG_PREFIX = "/org";
    public static final String FUNC_PREFIX = "/func";

    public static final String PASSKEY_REQUIRED_NAME = "passkey-required";
    public static final String PASSKEY_REQUIRED_PATH = "/func/passkey-required";
    public static final String CONTRACTORS_NAME = "contractors";
    public static final String CONTRACTORS_PATH = "/func/contractors";

    /** Maximum depth of org units beneath {@code /org} (FR-SSO-07.01). */
    public static final int MAX_ORG_DEPTH = 5;

    /** Unique organisation unit code on {@code /org/...} groups and primary unit code on users (FR-SSO-07.01, 07.05). */
    public static final String ORG_UNIT_CODE = "org_unit_code";
    /** User ID of the head of an {@code /org/...} unit (FR-SSO-07.01). */
    public static final String HEAD_USER_ID = "head_user_id";
    /** Short alias accepted for {@link #HEAD_USER_ID}. */
    public static final String HEAD_ALIAS = "head";
    /** Lifecycle status of an {@code /org/...} unit: {@code active} or {@code inactive} (FR-SSO-07.04). */
    public static final String STATUS = "status";
    public static final String STATUS_ACTIVE = "active";
    public static final String STATUS_INACTIVE = "inactive";
    public static final String SOURCE = "source";
    public static final String SOURCE_ADMIN = "admin";

    /** Description attribute on groups when stored as an attribute alongside {@code GroupModel#getDescription()}. */
    public static final String DESCRIPTION = "description";
    /** Optional security/MFA policy identifier bound to a functional group (e.g. {@code lockhead-phr}). */
    public static final String APPLIED_POLICY = "applied_policy";

    /** Multi-valued attribute on {@code /func/...} storing org unit codes or paths for automatic membership rules. */
    public static final String RULE_ORG_UNIT_CODES = "lockhead.rule.org_unit_codes";
    /** Multi-valued attribute on {@code /func/...} storing job titles for automatic membership rules. */
    public static final String RULE_JOB_TITLES = "lockhead.rule.job_titles";
    /** Rule combination mode when both org units and job titles are set: {@code ANY} (default) or {@code ALL}. */
    public static final String RULE_MATCH_MODE = "lockhead.rule.match_mode";

    /** User attribute holding the user's job title. */
    public static final String JOB_TITLE = "job_title";
    /** User attribute holding the employee ID. */
    public static final String EMPLOYEE_ID = "employee_id";
    /** User attribute tracking the group ID of the user's primary {@code /org/...} unit (FR-SSO-07.05). */
    public static final String PRIMARY_ORG_GROUP_ID = "primary_org_group_id";

    /** Prefix of user attributes storing functional group membership expiry ISO-8601 instants: {@code lockhead.func.expiry.<groupId>}. */
    public static final String FUNC_EXPIRY_PREFIX = "lockhead.func.expiry.";
    /** Prefix of user attributes storing how the user joined a functional group ({@code manual} or {@code rule}): {@code lockhead.func.source.<groupId>}. */
    public static final String FUNC_SOURCE_PREFIX = "lockhead.func.source.";

    public static final String SOURCE_ORG = "org";
    public static final String SOURCE_RULE = "rule";
    public static final String SOURCE_MANUAL = "manual";

    /** Client attribute keys checked before deleting a functional group. */
    public static final List<String> CLIENT_GROUP_ATTRIBUTES = List.of(
            "required_groups",
            "allowed_groups",
            "lockhead.groups",
            "min_acr_groups",
            "policy_groups");

    /** Realm attribute listing policy-protected functional group paths, names, or IDs. */
    public static final String REALM_POLICY_GROUPS = "lockhead.policy.groups";

    public static final String ACR_PHR = "lockhead-phr";
    public static final String ACR_MFA = "lockhead-mfa";

    public static String funcExpiryAttr(String groupId) {
        return FUNC_EXPIRY_PREFIX + groupId;
    }

    public static String funcSourceAttr(String groupId) {
        return FUNC_SOURCE_PREFIX + groupId;
    }

    private GroupAttributes() {
    }
}
