package org.keycloak.lockhead.themes;

import java.util.List;

/**
 * Constants for the customer-neutral {@code lockhead} login and email themes.
 */
public final class LockheadThemes {

    public static final String THEME_NAME = "lockhead";

    public static final String DEFAULT_LOCALE = "vi";

    public static final List<String> SUPPORTED_LOCALES = List.of("vi", "en", "km");

    /**
     * Complete catalog of email template identifiers from {@code lockhead/wiki/notifications.md}.
     */
    public static final List<String> EMAIL_TEMPLATE_IDS = List.of(
            "lockhead-activation",
            "password-reset",
            "lockhead-password-changed",
            "lockhead-credential-changed",
            "lockhead-new-device",
            "lockhead-locked",
            "lockhead-was-it-you",
            "lockhead-security-alert",
            "lockhead-admin-action",
            "lockhead-sponsor-reminder",
            "lockhead-secret-expiry",
            "lockhead-activation-complete",
            "lockhead-approval-request"
    );

    private LockheadThemes() {
    }
}
