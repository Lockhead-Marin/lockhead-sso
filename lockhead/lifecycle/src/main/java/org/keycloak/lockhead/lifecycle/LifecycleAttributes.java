package org.keycloak.lockhead.lifecycle;

import java.util.List;

/**
 * User attribute names used by the lifecycle (lockhead/wiki/data-model.md).
 * <p>
 * The first group is declared in the realm user profile and editable by admins only (FR-SSO-06.08).
 * The {@code lockhead.*} attributes are system state: not declared in the user profile, so with the
 * {@code ADMIN_VIEW} unmanaged attribute policy admins can see them and users can neither see nor edit them.
 * Timestamps are ISO-8601 instants.
 */
public final class LifecycleAttributes {

    public static final String EMPLOYEE_ID = "employee_id";
    public static final String ORG_UNIT_CODE = "org_unit_code";
    public static final String JOB_TITLE = "job_title";
    public static final String PHONE = "phone";
    public static final String ACCOUNT_TYPE = "account_type";
    /** ISO date; the account is disabled at 23:59 of that day in the realm time zone. */
    public static final String EXPIRES_AT = "expires_at";
    public static final String SPONSOR_EMPLOYEE_ID = "sponsor_employee_id";
    public static final String SOURCE = "source";

    public static final String SOURCE_MANUAL = "manual";

    /** Profile attributes only admins may change. */
    public static final List<String> MANAGED = List.of(EMPLOYEE_ID, ORG_UNIT_CODE, JOB_TITLE, PHONE, ACCOUNT_TYPE,
            EXPIRES_AT, SPONSOR_EMPLOYEE_ID, SOURCE);

    /** When the account was last disabled; the archive job counts 90 days from here. */
    public static final String DISABLED_AT = "lockhead.disabled_at";
    /** Why: {@code expired}, {@code admin}; set together with {@link #DISABLED_AT}. */
    public static final String DISABLED_REASON = "lockhead.disabled_reason";
    /** Set once the account has been disabled for 90 days (FR-SSO-06.06); never deleted. */
    public static final String ARCHIVED_AT = "lockhead.archived_at";
    /** Admin lock (also used by LH-018); the account is disabled while this is set. */
    public static final String LOCKED_AT = "lockhead.locked_at";
    public static final String LOCKED_REASON = "lockhead.locked_reason";
    /** First time the jobs saw the sponsor missing or disabled. */
    public static final String SPONSOR_MISSING_SINCE = "lockhead.sponsor_missing_since";
    /** The {@code expires_at} value the sponsor was last reminded about. */
    public static final String SPONSOR_REMINDED_FOR = "lockhead.sponsor_reminded_for";
    /** Scheduled deactivation time, set by LH-019; shown as "pending deactivation". */
    public static final String DEACTIVATION_AT = "lockhead.deactivation_at";
    /** Justification given at creation (MH-21). */
    public static final String JUSTIFICATION = "lockhead.justification";

    public static final String REASON_EXPIRED = "expired";
    public static final String REASON_SPONSOR_MISSING = "sponsor_missing";
    public static final String REASON_ADMIN = "admin";

    private LifecycleAttributes() {
    }
}
