package org.keycloak.lockhead.lifecycle;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Stream;

import org.keycloak.models.GroupModel;
import org.keycloak.models.KeycloakSession;
import org.keycloak.models.RealmModel;
import org.keycloak.models.UserLoginFailureModel;
import org.keycloak.models.UserModel;

import static org.keycloak.lockhead.lifecycle.LifecycleAttributes.ACCOUNT_TYPE;
import static org.keycloak.lockhead.lifecycle.LifecycleAttributes.DEACTIVATION_AT;
import static org.keycloak.lockhead.lifecycle.LifecycleAttributes.EMPLOYEE_ID;
import static org.keycloak.lockhead.lifecycle.LifecycleAttributes.EXPIRES_AT;
import static org.keycloak.lockhead.lifecycle.LifecycleAttributes.JOB_TITLE;
import static org.keycloak.lockhead.lifecycle.LifecycleAttributes.LOCKED_REASON;
import static org.keycloak.lockhead.lifecycle.LifecycleAttributes.ORG_UNIT_CODE;
import static org.keycloak.lockhead.lifecycle.LifecycleAttributes.SOURCE;
import static org.keycloak.lockhead.lifecycle.LifecycleAttributes.SPONSOR_EMPLOYEE_ID;
import static org.keycloak.lockhead.lifecycle.LifecycleAttributes.SPONSOR_MISSING_SINCE;

/**
 * The user list of MH-20: rows with aggregated status and MFA summary, filters, stat counts and CSV export.
 * Service accounts are never listed. Filtering happens in memory over the realm's users, which suits the
 * expected realm size (a few thousand accounts).
 */
public class UserListing {

    /** Filters of MH-20; null means "any". */
    public record Filter(String search, String orgUnitCode, String source, UserStatus status, UserStatus.Mfa mfa) {
    }

    /** One row; no credential data (MH-20 CSV rule). */
    public record Row(String id, String username, String firstName, String lastName, String email,
            String employeeId, String orgUnitCode, String jobTitle, String accountType, String source,
            String status, Long temporarilyLockedUntil, String mfa, List<String> mfaMethods, String expiresAt,
            String deactivationAt, List<String> warnings, Long createdTimestamp) {
    }

    public record Page(int total, int first, int max, List<Row> users) {
    }

    public static final int DEFAULT_MAX = 50;
    public static final int WARN_EXPIRY_DAYS = 14;

    private final KeycloakSession session;
    private final RealmModel realm;
    private final Clock clock;

    public UserListing(KeycloakSession session, RealmModel realm, Clock clock) {
        this.session = session;
        this.realm = realm;
        this.clock = clock;
    }

    public Page page(Filter filter, int first, int max) {
        List<Row> rows = rows(filter);
        int from = Math.max(0, Math.min(first, rows.size()));
        int to = Math.min(rows.size(), from + Math.max(0, max));
        return new Page(rows.size(), first, max, rows.subList(from, to));
    }

    /** Count per status value plus {@code total}. */
    public Map<String, Integer> stats() {
        Map<UserStatus, Integer> counts = new EnumMap<>(UserStatus.class);
        for (UserStatus status : UserStatus.values()) {
            counts.put(status, 0);
        }
        List<Row> rows = rows(new Filter(null, null, null, null, null));
        rows.forEach(row -> counts.merge(UserStatus.parse(row.status()), 1, Integer::sum));
        Map<String, Integer> result = new LinkedHashMap<>();
        result.put("total", rows.size());
        counts.forEach((status, count) -> result.put(status.value(), count));
        return result;
    }

    public List<Row> rows(Filter filter) {
        Set<String> unitCodes = filter.orgUnitCode() == null ? null : unitAndBelow(filter.orgUnitCode());
        Instant now = clock.instant();
        return users(filter.search())
                .filter(user -> user.getServiceAccountClientLink() == null)
                .filter(user -> unitCodes == null || unitCodes.contains(user.getFirstAttribute(ORG_UNIT_CODE)))
                .filter(user -> filter.source() == null || filter.source().equals(user.getFirstAttribute(SOURCE)))
                .map(user -> row(user, now))
                .filter(row -> filter.status() == null || filter.status().value().equals(row.status()))
                .filter(row -> filter.mfa() == null || filter.mfa().value().equals(row.mfa()))
                .sorted((a, b) -> a.username().compareTo(b.username()))
                .toList();
    }

    Row row(UserModel user, Instant now) {
        Set<String> types = UserStatus.credentialTypes(user);
        Instant lockedUntil = temporarilyLockedUntil(user);
        UserStatus status = UserStatus.of(user, types, lockedUntil, now);
        return new Row(user.getId(), user.getUsername(), user.getFirstName(), user.getLastName(), user.getEmail(),
                user.getFirstAttribute(EMPLOYEE_ID), user.getFirstAttribute(ORG_UNIT_CODE),
                user.getFirstAttribute(JOB_TITLE), user.getFirstAttribute(ACCOUNT_TYPE), user.getFirstAttribute(SOURCE),
                status.value(),
                status == UserStatus.TEMPORARILY_LOCKED ? lockedUntil.toEpochMilli() : null,
                UserStatus.mfa(types).value(), UserStatus.mfaMethods(types), user.getFirstAttribute(EXPIRES_AT),
                user.getFirstAttribute(DEACTIVATION_AT), warnings(user, status, types), user.getCreatedTimestamp());
    }

    /** The warning flag of MH-20: expiring soon, sponsor missing, active without MFA, locked by the sponsor rule. */
    private List<String> warnings(UserModel user, UserStatus status, Set<String> types) {
        List<String> warnings = new ArrayList<>();
        String expires = user.getFirstAttribute(EXPIRES_AT);
        if (expires != null && user.isEnabled()) {
            try {
                LocalDate today = LifecycleTime.today(clock, LifecycleTime.zone(realm));
                if (!LocalDate.parse(expires).isAfter(today.plusDays(WARN_EXPIRY_DAYS))) {
                    warnings.add("expires-soon");
                }
            } catch (DateTimeParseException ignored) {
                warnings.add("invalid-expiry");
            }
        }
        if (user.getFirstAttribute(SPONSOR_MISSING_SINCE) != null) {
            warnings.add("sponsor-missing");
        } else if (user.getFirstAttribute(SPONSOR_EMPLOYEE_ID) == null
                && AccountType.of(user.getFirstAttribute(ACCOUNT_TYPE)).map(AccountType::fixedTerm).orElse(false)) {
            warnings.add("sponsor-missing");
        }
        if (status == UserStatus.ACTIVE && UserStatus.mfa(types) == UserStatus.Mfa.NONE) {
            warnings.add("no-mfa");
        }
        if (LifecycleAttributes.REASON_SPONSOR_MISSING.equals(user.getFirstAttribute(LOCKED_REASON))) {
            warnings.add("locked-sponsor-missing");
        }
        return warnings;
    }

    private Instant temporarilyLockedUntil(UserModel user) {
        if (!realm.isBruteForceProtected() || session.loginFailures() == null) {
            return null;
        }
        UserLoginFailureModel failure = session.loginFailures().getUserLoginFailure(realm, user.getId());
        if (failure == null || failure.getFailedLoginNotBefore() <= 0) {
            return null;
        }
        return Instant.ofEpochSecond(failure.getFailedLoginNotBefore());
    }

    /** Search of MH-20: name, email or username (Keycloak search), or exact {@code employee_id}; at least 2 chars. */
    private Stream<UserModel> users(String search) {
        Map<String, String> params = new LinkedHashMap<>();
        params.put(UserModel.INCLUDE_SERVICE_ACCOUNT, "false");
        if (search == null || search.isBlank()) {
            return session.users().searchForUserStream(realm, params, null, null);
        }
        String term = search.strip();
        if (term.length() < 2) {
            throw LifecycleProblem.invalid("search", "The search needs at least 2 characters");
        }
        params.put(UserModel.SEARCH, term);
        Set<String> seen = new HashSet<>();
        return Stream.concat(
                session.users().searchForUserByUserAttributeStream(realm, EMPLOYEE_ID, term),
                session.users().searchForUserStream(realm, params, null, null))
                .filter(user -> seen.add(user.getId()));
    }

    private Set<String> unitAndBelow(String code) {
        Set<String> codes = new HashSet<>();
        codes.add(code);
        new LifecycleService(session, realm, clock, null, null).orgUnit(code)
                .ifPresent(unit -> collectCodes(unit, codes));
        return codes;
    }

    private static void collectCodes(GroupModel group, Set<String> codes) {
        String code = group.getFirstAttribute(ORG_UNIT_CODE);
        if (code != null) {
            codes.add(code);
        }
        group.getSubGroupsStream().forEach(child -> collectCodes(child, codes));
    }

    /** CSV of the rows (RFC 4180), without credentials. */
    public static String csv(List<Row> rows) {
        StringBuilder out = new StringBuilder(
                "username,first_name,last_name,email,employee_id,org_unit_code,job_title,account_type,source,status,mfa,expires_at,warnings\r\n");
        for (Row row : rows) {
            out.append(String.join(",", Stream.of(row.username(), row.firstName(), row.lastName(), row.email(),
                    row.employeeId(), row.orgUnitCode(), row.jobTitle(), row.accountType(), row.source(), row.status(),
                    row.mfa(), row.expiresAt(), String.join(" ", row.warnings()))
                    .map(UserListing::cell).toList())).append("\r\n");
        }
        return out.toString();
    }

    /** Quotes a CSV cell and neutralises spreadsheet formulas. */
    static String cell(String value) {
        if (value == null) {
            return "";
        }
        String v = value;
        if (!v.isEmpty() && "=+-@\t\r".indexOf(v.charAt(0)) >= 0) {
            v = "'" + v;
        }
        if (v.contains(",") || v.contains("\"") || v.contains("\n") || v.contains("\r") || !v.equals(value)) {
            return "\"" + v.replace("\"", "\"\"") + "\"";
        }
        return v;
    }
}
