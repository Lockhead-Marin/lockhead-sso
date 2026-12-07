package org.keycloak.lockhead.tests;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

import org.keycloak.lockhead.common.LockheadRoles;
import org.keycloak.models.utils.TimeBasedOTP;
import org.keycloak.representations.idm.UserRepresentation;
import org.keycloak.testframework.realm.UserBuilder;
import org.keycloak.tests.webauthn.authenticators.DefaultVirtualAuthOptions;
import org.keycloak.tests.webauthn.authenticators.VirtualAuthenticatorManager;

import org.openqa.selenium.WebDriver;

/**
 * Reusable user and credential builders for Lockhead integration tests (LH-012).
 */
public final class LockheadTestUsers {

    public static final String DEFAULT_PASSWORD = SyntheticDirectoryGenerator.DEFAULT_PASSWORD;

    private LockheadTestUsers() {
    }

    /**
     * Deterministic TOTP secret for a username.
     */
    public static String totpSecretFor(String username) {
        Objects.requireNonNull(username, "username");
        return "lockhead-totp-" + username;
    }

    /**
     * Generates a current 6-digit TOTP code for the user's deterministic TOTP secret.
     */
    public static String generateTotp(String username) {
        return generateTotpFromSecret(totpSecretFor(username));
    }

    /**
     * Generates a current 6-digit TOTP code from a raw secret string using the Lockhead OTP policy
     * (HmacSHA1, 6 digits, 30-second period).
     */
    public static String generateTotpFromSecret(String secret) {
        Objects.requireNonNull(secret, "secret");
        return new TimeBasedOTP().generateTOTP(secret);
    }

    /**
     * Attaches a virtual WebAuthn passkey authenticator (resident key, user verification) to a Selenium driver.
     */
    public static VirtualAuthenticatorManager attachVirtualPasskeyAuthenticator(WebDriver driver) {
        Objects.requireNonNull(driver, "driver");
        VirtualAuthenticatorManager manager = new VirtualAuthenticatorManager(driver);
        manager.useAuthenticator(DefaultVirtualAuthOptions.PASSKEYS.getOptions());
        return manager;
    }

    /**
     * Starts a custom synthetic user builder pre-populated with valid Lockhead user-profile attributes.
     */
    public static Builder user(String username) {
        return new Builder(username);
    }

    /**
     * Creates a standard staff user with password, TOTP credential, {@code staff} role, and engineering org group.
     */
    public static UserBuilder staff(String username, String employeeId) {
        return user(username)
                .employeeId(employeeId)
                .orgUnitCode("ORG-OPS-ENG-PLT")
                .jobTitle("Software Engineer")
                .accountType("employee")
                .groups(SyntheticDirectoryGenerator.ORG_ENGINEERING_PLATFORM)
                .roles(LockheadRoles.STAFF)
                .withDefaultPassword()
                .withTotp()
                .toUserBuilder();
    }

    /**
     * Creates a sensitive staff user (e.g. accountant) in {@code /func/passkey-required}.
     */
    public static UserBuilder sensitiveStaff(String username, String employeeId) {
        return user(username)
                .employeeId(employeeId)
                .orgUnitCode("ORG-FIN-ACC-TRS")
                .jobTitle("Senior Accountant")
                .accountType("employee")
                .groups(SyntheticDirectoryGenerator.ORG_FINANCE_TREASURY, SyntheticDirectoryGenerator.GROUP_PASSKEY_REQUIRED)
                .roles(LockheadRoles.STAFF)
                .withDefaultPassword()
                .withTotp()
                .toUserBuilder();
    }

    /**
     * Creates a manual contractor user with sponsor and expiry date.
     */
    public static UserBuilder contractor(String username, String employeeId, String sponsorEmployeeId, LocalDate expiresAt) {
        return user(username)
                .employeeId(employeeId)
                .orgUnitCode("ORG-OPS-ENG-PLT")
                .jobTitle("External Contractor")
                .accountType("contractor")
                .sponsorEmployeeId(sponsorEmployeeId)
                .expiresAt(expiresAt)
                .groups(SyntheticDirectoryGenerator.ORG_ENGINEERING_PLATFORM, SyntheticDirectoryGenerator.GROUP_CONTRACTORS)
                .roles(LockheadRoles.CONTRACTOR)
                .withDefaultPassword()
                .withTotp()
                .toUserBuilder();
    }

    /**
     * Creates a privileged IAM administrator ({@code adm-*} account) with the specified {@code iam.*} role.
     */
    public static UserBuilder iamAdmin(String username, String employeeId, String iamRole) {
        if (!username.startsWith("adm-")) {
            throw new IllegalArgumentException("Privileged IAM accounts must use an adm- username prefix: " + username);
        }
        if (!LockheadRoles.IAM_ROLES.contains(iamRole)) {
            throw new IllegalArgumentException("Expected one of " + LockheadRoles.IAM_ROLES + " but got: " + iamRole);
        }
        return user(username)
                .employeeId(employeeId)
                .orgUnitCode("ORG-IT-SEC-IAM")
                .jobTitle("IAM Administrator")
                .accountType("privileged")
                .groups(SyntheticDirectoryGenerator.ORG_IT_SECURITY_IAM, SyntheticDirectoryGenerator.GROUP_PASSKEY_REQUIRED)
                .roles(LockheadRoles.STAFF, iamRole)
                .withDefaultPassword()
                .withTotp()
                .toUserBuilder();
    }

    /**
     * Fluent builder for a synthetic user with Lockhead user profile attributes, groups, roles, and credentials.
     */
    public static final class Builder {

        private final String username;
        private String email;
        private String firstName = "Synthetic";
        private String lastName;
        private String employeeId = "EMP-9000";
        private String orgUnitCode = "ORG-OPS-ENG-PLT";
        private String jobTitle = "Synthetic Staff";
        private String phone = "+84 28 3800 9000";
        private String accountType = "employee";
        private String expiresAt;
        private String sponsorEmployeeId;
        private String source = "manual";
        private String locale = "en";
        private final List<String> groups = new ArrayList<>();
        private final List<String> roles = new ArrayList<>();
        private String password;
        private String totpSecret;

        private Builder(String username) {
            this.username = Objects.requireNonNull(username, "username");
            this.email = username + "@" + SyntheticDirectoryGenerator.EMAIL_DOMAIN;
            this.lastName = username.replace('.', '-');
        }

        public Builder email(String email) {
            this.email = Objects.requireNonNull(email, "email");
            return this;
        }

        public Builder name(String firstName, String lastName) {
            this.firstName = Objects.requireNonNull(firstName, "firstName");
            this.lastName = Objects.requireNonNull(lastName, "lastName");
            return this;
        }

        public Builder employeeId(String employeeId) {
            this.employeeId = Objects.requireNonNull(employeeId, "employeeId");
            return this;
        }

        public Builder orgUnitCode(String orgUnitCode) {
            this.orgUnitCode = Objects.requireNonNull(orgUnitCode, "orgUnitCode");
            return this;
        }

        public Builder jobTitle(String jobTitle) {
            this.jobTitle = jobTitle;
            return this;
        }

        public Builder phone(String phone) {
            this.phone = phone;
            return this;
        }

        public Builder accountType(String accountType) {
            this.accountType = Objects.requireNonNull(accountType, "accountType");
            return this;
        }

        public Builder expiresAt(LocalDate expiresAt) {
            this.expiresAt = expiresAt == null ? null : expiresAt.toString();
            return this;
        }

        public Builder sponsorEmployeeId(String sponsorEmployeeId) {
            this.sponsorEmployeeId = sponsorEmployeeId;
            return this;
        }

        public Builder source(String source) {
            this.source = Objects.requireNonNull(source, "source");
            return this;
        }

        public Builder locale(String locale) {
            this.locale = locale;
            return this;
        }

        public Builder groups(String... groupPaths) {
            this.groups.clear();
            this.groups.addAll(List.of(groupPaths));
            return this;
        }

        public Builder roles(String... realmRoles) {
            this.roles.clear();
            this.roles.addAll(List.of(realmRoles));
            return this;
        }

        public Builder password(String password) {
            this.password = password;
            return this;
        }

        public Builder withDefaultPassword() {
            this.password = DEFAULT_PASSWORD;
            return this;
        }

        public Builder totpSecret(String totpSecret) {
            this.totpSecret = totpSecret;
            return this;
        }

        public Builder withTotp() {
            this.totpSecret = totpSecretFor(username);
            return this;
        }

        public SyntheticDirectoryGenerator.SyntheticUserSpec buildSpec() {
            return new SyntheticDirectoryGenerator.SyntheticUserSpec(
                    username,
                    email,
                    firstName,
                    lastName,
                    employeeId,
                    orgUnitCode,
                    jobTitle,
                    phone,
                    accountType,
                    expiresAt,
                    sponsorEmployeeId,
                    source,
                    locale,
                    List.copyOf(groups),
                    List.copyOf(roles),
                    password,
                    totpSecret);
        }

        public UserBuilder toUserBuilder() {
            return buildSpec().toUserBuilder();
        }

        public UserRepresentation buildRepresentation() {
            return toUserBuilder().build();
        }
    }
}
