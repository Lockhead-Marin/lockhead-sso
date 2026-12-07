package org.keycloak.lockhead.clients;

import java.util.List;
import java.util.Set;

/**
 * Client and realm attribute keys for Lockhead connected application governance (LH-010, SSO-F08).
 */
public final class ClientAttributes {

    /** Business owner identifier (username or employee_id). */
    public static final String OWNER_BUSINESS = "owner_business";
    /** Technical contact identifier (username or employee_id). */
    public static final String OWNER_TECH = "owner_tech";
    /** Target deployment environment: {@code development}, {@code uat}, or {@code production}. */
    public static final String ENVIRONMENT = "environment";
    /** Minimum Authentication Context Class Reference required by the client. */
    public static final String MIN_ACR = "min_acr";
    /** Lockhead governance state: {@code active}, {@code testing}, {@code suspended}, or {@code pending_production}. */
    public static final String STATE = "lockhead.state";
    /** Previous Lockhead state saved when a client is suspended so resume restores it. */
    public static final String PREVIOUS_STATE = "lockhead.previous_state";
    /** Connected application type: {@code server_web}, {@code spa_mobile}, {@code third_party}, or {@code saml}. */
    public static final String APP_TYPE = "lockhead.app_type";

    public static final String SUSPENDED_AT = "lockhead.suspended_at";
    public static final String SUSPENDED_BY = "lockhead.suspended_by";
    public static final String SUSPENDED_REASON = "lockhead.suspended_reason";
    public static final String RESUMED_AT = "lockhead.resumed_at";
    public static final String RESUMED_BY = "lockhead.resumed_by";
    public static final String RESUMED_REASON = "lockhead.resumed_reason";

    /** Standard Keycloak OIDC back-channel logout URL attribute. */
    public static final String BACKCHANNEL_LOGOUT_URL = "backchannel.logout.url";
    public static final String BACKCHANNEL_LOGOUT_SESSION_REQUIRED = "backchannel.logout.session.required";
    /** Last HTTP status code from the 15-minute back-channel health probe (or {@code 0} on network error). */
    public static final String BACKCHANNEL_LAST_STATUS = "lockhead.backchannel.last_status";
    /** Number of failed probes in the rolling 24-hour window. */
    public static final String BACKCHANNEL_ERROR_COUNT = "lockhead.backchannel.error_count";
    /** Comma-separated ISO-8601 timestamps of the failed probes inside the 24-hour window. */
    public static final String BACKCHANNEL_ERROR_TIMES = "lockhead.backchannel.error_times";
    /** ISO-8601 timestamp when the back-channel logout URL was last probed. */
    public static final String BACKCHANNEL_LAST_CHECKED_AT = "lockhead.backchannel.last_checked_at";
    /** ISO-8601 timestamp when the back-channel logout URL last failed a probe. */
    public static final String BACKCHANNEL_LAST_ERROR_AT = "lockhead.backchannel.last_error_at";

    /** Standard Keycloak secret creation time (epoch seconds) and Lockhead secret metadata. */
    public static final String SECRET_CREATION_TIME = "client.secret.creation.time";
    public static final String SECRET_EXPIRES_AT = "lockhead.secret.expires_at";
    public static final String SECRET_HINT = "lockhead.secret.hint";
    public static final String SECRET_VERSION = "lockhead.secret.version";

    /** Two-person production approval attributes (hook for LH-009, LH-D06). */
    public static final String APPROVAL_REQUEST_ID = "lockhead.approval.request_id";
    public static final String APPROVAL_KIND = "lockhead.approval.kind";
    public static final String APPROVAL_STATUS = "lockhead.approval.status";
    public static final String APPROVAL_REQUESTED_BY = "lockhead.approval.requested_by";
    public static final String APPROVAL_REQUESTED_AT = "lockhead.approval.requested_at";
    public static final String APPROVAL_DECIDED_BY = "lockhead.approval.decided_by";
    public static final String APPROVAL_DECIDED_AT = "lockhead.approval.decided_at";
    public static final String APPROVAL_NOTE = "lockhead.approval.note";
    public static final String PENDING_UPDATE = "lockhead.approval.pending_update";

    public static final String APPROVAL_KIND_CLIENT_CREATE = "client_create";
    public static final String APPROVAL_KIND_CLIENT_UPDATE = "client_update";

    /** Standard OIDC configuration attributes. */
    public static final String PKCE_CODE_CHALLENGE_METHOD = "pkce.code.challenge.method";
    public static final String POST_LOGOUT_REDIRECT_URIS = "post.logout.redirect.uris";
    public static final String USE_REFRESH_TOKENS = "use.refresh.tokens";
    public static final String USE_REFRESH_TOKEN_FOR_CLIENT_CREDENTIALS_GRANT = "use.refresh.token.client.credentials.grant";
    public static final String ROTATE_REFRESH_TOKENS = "lockhead.rotate.refresh.tokens";
    public static final String ACCESS_TOKEN_LIFESPAN = "access.token.lifespan";
    public static final String CLIENT_SESSION_IDLE_TIMEOUT = "client.session.idle.timeout";
    public static final String CLIENT_SESSION_MAX_LIFESPAN = "client.session.max.lifespan";
    public static final String DEFAULT_ACR_VALUES = "default.acr.values";
    public static final String MINIMUM_ACR_VALUE = "minimum.acr.value";

    /** SAML client attributes. */
    public static final String SAML_CLIENT_SIGNATURE = "saml.client.signature";
    public static final String SAML_SIGNING_CERTIFICATE = "saml.signing.certificate";

    /** Daily login counter attribute for MH-34 stat cards. */
    public static final String LOGINS_TODAY = "lockhead.logins.today";
    public static final String LOGINS_TODAY_DATE = "lockhead.logins.today.date";

    /** Realm attributes controlling allowed home URL domains and production redirect URI domains. */
    public static final String REALM_ALLOWED_DOMAINS = "lockhead.allowed.domains";
    public static final String REALM_PRODUCTION_DOMAINS = "lockhead.production.domains";
    public static final String REALM_PROD_DOMAINS_ALIAS = "lockhead.prod.domains";

    /** Allowed minimum ACR values (supports both AAL names and Lockhead ACR names). */
    public static final List<String> ALLOWED_MIN_ACR = List.of(
            "lockhead-aal1",
            "lockhead-aal2",
            "lockhead-phr",
            "lockhead-pwd",
            "lockhead-mfa");

    /** Default confidential client authenticator (LH-D07). */
    public static final String AUTH_PRIVATE_KEY_JWT = "private_key_jwt";
    public static final String AUTH_CLIENT_JWT = "client-jwt";
    public static final String AUTH_CLIENT_SECRET = "client-secret";
    public static final String AUTH_CLIENT_SECRET_BASIC = "client_secret_basic";

    /** Built-in Keycloak system clients excluded from the Lockhead connected app catalog by default. */
    public static final Set<String> SYSTEM_CLIENTS = Set.of(
            "account",
            "account-console",
            "admin-cli",
            "broker",
            "realm-management",
            "security-admin-console");

    private ClientAttributes() {
    }
}
