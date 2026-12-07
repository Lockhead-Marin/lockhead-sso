package org.keycloak.lockhead.tests;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import org.keycloak.lockhead.common.LockheadRoles;
import org.keycloak.representations.idm.GroupRepresentation;
import org.keycloak.representations.idm.UserRepresentation;
import org.keycloak.testframework.realm.UserBuilder;

/**
 * Deterministic synthetic directory generator for Lockhead SSO tests (LH-012).
 *
 * <p>Replaces the SRS anonymised customer copy with purely synthetic organisation units (up to 5 levels under
 * {@code /org}), functional groups under {@code /func}, and synthetic user accounts covering employees, sensitive
 * passkey-required staff, contractors with sponsor and expiry, and {@code adm-} IAM administrators.
 */
public final class SyntheticDirectoryGenerator {

    public static final String EMAIL_DOMAIN = "synthetic.example.test";
    public static final String DEFAULT_PASSWORD = "Lockhead-Synth-Pass-2026!";

    public static final String GROUP_PASSKEY_REQUIRED = "/func/passkey-required";
    public static final String GROUP_CONTRACTORS = "/func/contractors";
    public static final String GROUP_FINANCE_APPROVERS = "/func/finance-approvers";
    public static final String GROUP_ONCALL = "/func/oncall";

    public static final String ORG_ENGINEERING_PLATFORM = "/org/corp/ops/engineering/platform";
    public static final String ORG_FINANCE_TREASURY = "/org/corp/finance/accounting/treasury";
    public static final String ORG_IT_SECURITY_IAM = "/org/corp/it/security/iam";
    public static final String ORG_HR_OPERATIONS = "/org/corp/corporate/hr/operations";

    private static final String[] SYNTHETIC_GIVEN_NAMES = {
            "Alex", "Jordan", "Taylor", "Morgan", "Casey", "Riley", "Avery", "Quinn", "Skyler", "Rowan"
    };

    private static final String[] SYNTHETIC_FAMILY_NAMES = {
            "Vanguard", "Meridian", "Horizon", "Summit", "Beacon", "Harbor", "Vertex", "Solstice", "Keystone", "Atlas"
    };

    private static final String[] LOCALES = {"vi", "en", "km"};

    private SyntheticDirectoryGenerator() {
    }

    /**
     * Builds the synthetic {@code /org} (up to 5 levels below {@code /org}) and {@code /func} group tree.
     */
    public static List<GroupRepresentation> generateGroupTree() {
        GroupRepresentation orgRoot = group("org", "/org", Map.of(
                "description", List.of("Organisation tree, maintained by administrators (A02)"),
                "org_unit_code", List.of("ORG-ROOT"),
                "source", List.of("manual"),
                "status", List.of("active")));

        GroupRepresentation corp = group("corp", "/org/corp", orgAttrs("ORG-CORP"));

        GroupRepresentation ops = group("ops", "/org/corp/ops", orgAttrs("ORG-OPS"));
        GroupRepresentation eng = group("engineering", "/org/corp/ops/engineering", orgAttrs("ORG-OPS-ENG"));
        GroupRepresentation platform = group("platform", ORG_ENGINEERING_PLATFORM, orgAttrs("ORG-OPS-ENG-PLT"));
        eng.setSubGroups(List.of(platform));
        ops.setSubGroups(List.of(eng));

        GroupRepresentation fin = group("finance", "/org/corp/finance", orgAttrs("ORG-FIN"));
        GroupRepresentation acc = group("accounting", "/org/corp/finance/accounting", orgAttrs("ORG-FIN-ACC"));
        GroupRepresentation treasury = group("treasury", ORG_FINANCE_TREASURY, orgAttrs("ORG-FIN-ACC-TRS"));
        acc.setSubGroups(List.of(treasury));
        fin.setSubGroups(List.of(acc));

        GroupRepresentation it = group("it", "/org/corp/it", orgAttrs("ORG-IT"));
        GroupRepresentation sec = group("security", "/org/corp/it/security", orgAttrs("ORG-IT-SEC"));
        GroupRepresentation iam = group("iam", ORG_IT_SECURITY_IAM, orgAttrs("ORG-IT-SEC-IAM"));
        sec.setSubGroups(List.of(iam));
        it.setSubGroups(List.of(sec));

        GroupRepresentation corporate = group("corporate", "/org/corp/corporate", orgAttrs("ORG-CRP"));
        GroupRepresentation hr = group("hr", "/org/corp/corporate/hr", orgAttrs("ORG-CRP-HR"));
        GroupRepresentation hrOps = group("operations", ORG_HR_OPERATIONS, orgAttrs("ORG-CRP-HR-OPS"));
        hr.setSubGroups(List.of(hrOps));
        corporate.setSubGroups(List.of(hr));

        corp.setSubGroups(List.of(ops, fin, it, corporate));
        orgRoot.setSubGroups(List.of(corp));

        GroupRepresentation funcRoot = group("func", "/func", Map.of(
                "description", List.of("Functional groups managed by administrators")));
        funcRoot.setSubGroups(List.of(
                group("passkey-required", GROUP_PASSKEY_REQUIRED, Map.of(
                        "description", List.of("Members may only sign in with a passkey or FIDO2 key (lockhead-phr)"))),
                group("contractors", GROUP_CONTRACTORS, Map.of(
                        "description", List.of("Contractors and seasonal workers"))),
                group("finance-approvers", GROUP_FINANCE_APPROVERS, Map.of(
                        "description", List.of("Finance payment approvers"))),
                group("oncall", GROUP_ONCALL, Map.of(
                        "description", List.of("On-call operations rotation")))));

        return List.of(orgRoot, funcRoot);
    }

    /**
     * Generates a balanced synthetic directory cohort (staff, sensitive staff, contractors, and IAM role holders).
     */
    public static List<SyntheticUserSpec> generateCohort(int staffCount, int sensitiveCount, int contractorCount, LocalDate referenceDate) {
        if (staffCount < 0 || sensitiveCount < 0 || contractorCount < 0) {
            throw new IllegalArgumentException("Counts must be non-negative");
        }
        Objects.requireNonNull(referenceDate, "referenceDate");

        List<SyntheticUserSpec> result = new ArrayList<>();
        for (int i = 1; i <= staffCount; i++) {
            result.add(staffUser(i));
        }
        for (int i = 1; i <= sensitiveCount; i++) {
            result.add(sensitiveStaffUser(i));
        }
        String defaultSponsor = staffCount > 0 ? String.format("EMP-%04d", 1) : "EMP-1001";
        for (int i = 1; i <= contractorCount; i++) {
            result.add(contractorUser(i, defaultSponsor, referenceDate.plusDays(90)));
        }
        result.add(adminUser(1, LockheadRoles.IAM_ADMIN));
        result.add(adminUser(2, LockheadRoles.IAM_APPROVER));
        result.add(adminUser(3, LockheadRoles.IAM_AUDITOR));
        result.add(adminUser(4, LockheadRoles.IAM_HELPDESK));
        return List.copyOf(result);
    }

    public static SyntheticUserSpec staffUser(int index) {
        String suffix = String.format("%03d", index);
        String username = "staff." + suffix;
        return new SyntheticUserSpec(
                username,
                username + "@" + EMAIL_DOMAIN,
                givenName(index),
                familyName(index) + " Staff",
                String.format("EMP-%04d", index),
                "ORG-OPS-ENG-PLT",
                "Platform Engineer",
                String.format("+84 28 3800 %04d", 1000 + index),
                "employee",
                null,
                null,
                "manual",
                LOCALES[index % LOCALES.length],
                List.of(ORG_ENGINEERING_PLATFORM),
                List.of(LockheadRoles.STAFF),
                DEFAULT_PASSWORD,
                LockheadTestUsers.totpSecretFor(username));
    }

    public static SyntheticUserSpec sensitiveStaffUser(int index) {
        String suffix = String.format("%03d", index);
        String username = "acct." + suffix;
        return new SyntheticUserSpec(
                username,
                username + "@" + EMAIL_DOMAIN,
                givenName(index + 3),
                familyName(index + 3) + " Finance",
                String.format("EMP-%04d", 500 + index),
                "ORG-FIN-ACC-TRS",
                "Treasury Accountant",
                String.format("+84 28 3800 %04d", 2000 + index),
                "employee",
                null,
                null,
                "manual",
                LOCALES[(index + 1) % LOCALES.length],
                List.of(ORG_FINANCE_TREASURY, GROUP_PASSKEY_REQUIRED, GROUP_FINANCE_APPROVERS),
                List.of(LockheadRoles.STAFF),
                DEFAULT_PASSWORD,
                LockheadTestUsers.totpSecretFor(username));
    }

    public static SyntheticUserSpec contractorUser(int index, String sponsorEmployeeId, LocalDate expiresAt) {
        Objects.requireNonNull(sponsorEmployeeId, "sponsorEmployeeId");
        Objects.requireNonNull(expiresAt, "expiresAt");
        String suffix = String.format("%03d", index);
        String username = "contractor." + suffix;
        return new SyntheticUserSpec(
                username,
                username + "@" + EMAIL_DOMAIN,
                givenName(index + 5),
                familyName(index + 5) + " Contractor",
                String.format("CTR-%04d", index),
                "ORG-OPS-ENG-PLT",
                "External Specialist",
                String.format("+84 28 3800 %04d", 3000 + index),
                "contractor",
                expiresAt.toString(),
                sponsorEmployeeId,
                "manual",
                "en",
                List.of(ORG_ENGINEERING_PLATFORM, GROUP_CONTRACTORS),
                List.of(LockheadRoles.CONTRACTOR),
                DEFAULT_PASSWORD,
                LockheadTestUsers.totpSecretFor(username));
    }

    public static SyntheticUserSpec adminUser(int index, String iamRole) {
        Objects.requireNonNull(iamRole, "iamRole");
        String roleSlug = iamRole.replace("iam.", "");
        String username = String.format("adm-%s.%03d", roleSlug, index);
        return new SyntheticUserSpec(
                username,
                username + "@" + EMAIL_DOMAIN,
                givenName(index + 7),
                familyName(index + 7) + " Admin",
                String.format("ADM-%04d", index),
                "ORG-IT-SEC-IAM",
                "IAM " + Character.toUpperCase(roleSlug.charAt(0)) + roleSlug.substring(1),
                String.format("+84 28 3800 %04d", 9000 + index),
                "privileged",
                null,
                null,
                "manual",
                "en",
                List.of(ORG_IT_SECURITY_IAM, GROUP_PASSKEY_REQUIRED),
                List.of(LockheadRoles.STAFF, iamRole),
                DEFAULT_PASSWORD,
                LockheadTestUsers.totpSecretFor(username));
    }

    private static String givenName(int seed) {
        return SYNTHETIC_GIVEN_NAMES[Math.floorMod(seed, SYNTHETIC_GIVEN_NAMES.length)];
    }

    private static String familyName(int seed) {
        return SYNTHETIC_FAMILY_NAMES[Math.floorMod(seed, SYNTHETIC_FAMILY_NAMES.length)];
    }

    private static Map<String, List<String>> orgAttrs(String code) {
        Map<String, List<String>> attrs = new LinkedHashMap<>();
        attrs.put("org_unit_code", List.of(code));
        attrs.put("source", List.of("manual"));
        attrs.put("status", List.of("active"));
        return attrs;
    }

    private static GroupRepresentation group(String name, String path, Map<String, List<String>> attributes) {
        GroupRepresentation group = new GroupRepresentation();
        group.setName(name);
        group.setPath(path);
        group.setAttributes(new LinkedHashMap<>(attributes));
        return group;
    }

    /**
     * Immutable specification of a synthetic Lockhead user account.
     */
    public record SyntheticUserSpec(
            String username,
            String email,
            String firstName,
            String lastName,
            String employeeId,
            String orgUnitCode,
            String jobTitle,
            String phone,
            String accountType,
            String expiresAt,
            String sponsorEmployeeId,
            String source,
            String locale,
            List<String> groups,
            List<String> realmRoles,
            String password,
            String totpSecret) {

        public UserBuilder toUserBuilder() {
            UserBuilder builder = UserBuilder.create()
                    .username(username)
                    .email(email)
                    .name(firstName, lastName)
                    .emailVerified(true)
                    .enabled(true)
                    .attribute("employee_id", employeeId)
                    .attribute("org_unit_code", orgUnitCode)
                    .attribute("account_type", accountType)
                    .attribute("source", source);
            if (jobTitle != null) {
                builder.attribute("job_title", jobTitle);
            }
            if (phone != null) {
                builder.attribute("phone", phone);
            }
            if (expiresAt != null) {
                builder.attribute("expires_at", expiresAt);
            }
            if (sponsorEmployeeId != null) {
                builder.attribute("sponsor_employee_id", sponsorEmployeeId);
            }
            if (locale != null) {
                builder.attribute("locale", locale);
            }
            if (groups != null && !groups.isEmpty()) {
                builder.groups(groups.toArray(String[]::new));
            }
            if (realmRoles != null && !realmRoles.isEmpty()) {
                builder.realmRoles(realmRoles.toArray(String[]::new));
            }
            if (password != null) {
                builder.password(password);
            }
            if (totpSecret != null) {
                builder.totpSecret(totpSecret);
            }
            return builder;
        }

        public UserRepresentation toUserRepresentation() {
            return toUserBuilder().build();
        }
    }
}
