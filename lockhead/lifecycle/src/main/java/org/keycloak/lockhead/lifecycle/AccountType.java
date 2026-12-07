package org.keycloak.lockhead.lifecycle;

import java.util.Locale;
import java.util.Optional;

/**
 * Account types of FR-SSO-06.07 and FR-SSO-06.11, stored in the {@code account_type} user attribute.
 * Partners and suppliers are created as {@link #CONTRACTOR}, auditors as {@link #CONSULTANT}.
 */
public enum AccountType {

    EMPLOYEE(false, 0),
    CONTRACTOR(true, 180),
    CONSULTANT(true, 90),
    PRIVILEGED(false, 0),
    SERVICE(false, 0);

    private final boolean fixedTerm;
    private final int maxDays;

    AccountType(boolean fixedTerm, int maxDays) {
        this.fixedTerm = fixedTerm;
        this.maxDays = maxDays;
    }

    /** Whether the account needs a sponsor and an expiry date of at most {@link #maxDays()} after its start. */
    public boolean fixedTerm() {
        return fixedTerm;
    }

    public int maxDays() {
        return maxDays;
    }

    /** Value of the {@code account_type} attribute. */
    public String value() {
        return name().toLowerCase(Locale.ROOT);
    }

    public static Optional<AccountType> of(String value) {
        if (value == null) {
            return Optional.empty();
        }
        for (AccountType type : values()) {
            if (type.value().equals(value.strip().toLowerCase(Locale.ROOT))) {
                return Optional.of(type);
            }
        }
        return Optional.empty();
    }
}
