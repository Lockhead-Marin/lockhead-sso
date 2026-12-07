package org.keycloak.lockhead.lifecycle;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;

import org.keycloak.models.UserModel;
import org.keycloak.models.credential.OTPCredentialModel;
import org.keycloak.models.credential.PasswordCredentialModel;
import org.keycloak.models.credential.WebAuthnCredentialModel;

import static org.keycloak.lockhead.lifecycle.LifecycleAttributes.ARCHIVED_AT;
import static org.keycloak.lockhead.lifecycle.LifecycleAttributes.DEACTIVATION_AT;
import static org.keycloak.lockhead.lifecycle.LifecycleAttributes.LOCKED_AT;

/**
 * Aggregated account state shown in the user list (MH-20), derived from {@code enabled}, lifecycle attributes,
 * credentials and the brute-force lock. The first matching state wins, in the order of the enum.
 */
public enum UserStatus {

    ARCHIVED,
    ADMIN_LOCKED,
    DISABLED,
    TEMPORARILY_LOCKED,
    PENDING_DEACTIVATION,
    PENDING_ACTIVATION,
    ACTIVE;

    /** MFA summary of MH-20: the strongest enrolled method. */
    public enum Mfa {
        PASSKEY,
        TOTP,
        NONE;

        public String value() {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    public String value() {
        return name().toLowerCase(Locale.ROOT).replace('_', '-');
    }

    public static UserStatus parse(String value) {
        for (UserStatus status : values()) {
            if (status.value().equalsIgnoreCase(value) || status.name().equalsIgnoreCase(value)) {
                return status;
            }
        }
        throw LifecycleProblem.invalid("status", "Unknown status " + value);
    }

    /**
     * @param temporarilyLockedUntil end of a brute-force lock, or null
     * @param credentialTypes types of the user's stored credentials
     */
    public static UserStatus of(UserModel user, Set<String> credentialTypes, Instant temporarilyLockedUntil,
            Instant now) {
        if (user.getFirstAttribute(ARCHIVED_AT) != null) {
            return ARCHIVED;
        }
        if (user.getFirstAttribute(LOCKED_AT) != null) {
            return ADMIN_LOCKED;
        }
        if (!user.isEnabled()) {
            return DISABLED;
        }
        if (temporarilyLockedUntil != null && temporarilyLockedUntil.isAfter(now)) {
            return TEMPORARILY_LOCKED;
        }
        if (user.getFirstAttribute(DEACTIVATION_AT) != null) {
            return PENDING_DEACTIVATION;
        }
        if (!credentialTypes.contains(PasswordCredentialModel.TYPE)
                && !credentialTypes.contains(WebAuthnCredentialModel.TYPE_PASSWORDLESS)) {
            return PENDING_ACTIVATION;
        }
        return ACTIVE;
    }

    public static Mfa mfa(Set<String> credentialTypes) {
        if (credentialTypes.contains(WebAuthnCredentialModel.TYPE_PASSWORDLESS)
                || credentialTypes.contains(WebAuthnCredentialModel.TYPE_TWOFACTOR)) {
            return Mfa.PASSKEY;
        }
        if (credentialTypes.contains(OTPCredentialModel.TYPE)) {
            return Mfa.TOTP;
        }
        return Mfa.NONE;
    }

    /** Enrolled MFA methods for the detail column, for example {@code [passkey, totp]}. */
    public static List<String> mfaMethods(Set<String> credentialTypes) {
        List<String> methods = new ArrayList<>();
        if (credentialTypes.contains(WebAuthnCredentialModel.TYPE_PASSWORDLESS)) {
            methods.add("passkey");
        }
        if (credentialTypes.contains(WebAuthnCredentialModel.TYPE_TWOFACTOR)) {
            methods.add("security-key");
        }
        if (credentialTypes.contains(OTPCredentialModel.TYPE)) {
            methods.add("totp");
        }
        return methods;
    }

    public static Set<String> credentialTypes(UserModel user) {
        return user.credentialManager().getStoredCredentialsStream().map(c -> c.getType()).collect(Collectors.toSet());
    }
}
