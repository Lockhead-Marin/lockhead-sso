package org.keycloak.lockhead.groups;

import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;

import org.keycloak.models.GroupModel;

/**
 * Automatic membership rule on a {@code /func/...} functional group (MH-26, FR-SSO-07.02).
 * <p>
 * Rules match users by organisation unit ({@code org_unit_code} or {@code /org/...} path) and/or {@code job_title}.
 * When both lists are populated, {@code matchMode} controls whether a user matches on {@code ANY} criterion (default)
 * or must satisfy {@code ALL} criteria.
 */
public record MembershipRule(List<String> orgUnitCodes, List<String> jobTitles, String matchMode) {

    public static final String MATCH_ANY = "ANY";
    public static final String MATCH_ALL = "ALL";
    public static final MembershipRule EMPTY = new MembershipRule(List.of(), List.of(), MATCH_ANY);

    public MembershipRule {
        orgUnitCodes = normalizeList(orgUnitCodes);
        jobTitles = normalizeList(jobTitles);
        matchMode = normalizeMatchMode(matchMode);
    }

    public static MembershipRule ofOrgUnits(String... orgUnitCodes) {
        return new MembershipRule(List.of(orgUnitCodes), List.of(), MATCH_ANY);
    }

    public static MembershipRule ofJobTitles(String... jobTitles) {
        return new MembershipRule(List.of(), List.of(jobTitles), MATCH_ANY);
    }

    public boolean isEmpty() {
        return orgUnitCodes.isEmpty() && jobTitles.isEmpty();
    }

    /**
     * Evaluates whether a user with the given org unit codes, org group paths, and job title satisfies this rule.
     */
    public boolean matches(Collection<String> userOrgUnitCodes, Collection<String> userOrgPaths, String userJobTitle) {
        if (isEmpty()) {
            return false;
        }
        boolean hasOrgCriteria = !orgUnitCodes.isEmpty();
        boolean hasTitleCriteria = !jobTitles.isEmpty();

        boolean orgMatches = hasOrgCriteria && matchesOrg(userOrgUnitCodes, userOrgPaths);
        boolean titleMatches = hasTitleCriteria && matchesTitle(userJobTitle);

        if (hasOrgCriteria && hasTitleCriteria) {
            return MATCH_ALL.equals(matchMode) ? (orgMatches && titleMatches) : (orgMatches || titleMatches);
        }
        return hasOrgCriteria ? orgMatches : titleMatches;
    }

    /** Whether this rule references the given org unit code or path directly. */
    public boolean matchesOrgUnit(String orgUnitCode, String orgPath) {
        if (orgUnitCodes.isEmpty()) {
            return false;
        }
        return matchesOrg(
                orgUnitCode == null ? Set.of() : Set.of(orgUnitCode),
                orgPath == null ? Set.of() : Set.of(orgPath));
    }

    private boolean matchesOrg(Collection<String> userOrgUnitCodes, Collection<String> userOrgPaths) {
        for (String criterion : orgUnitCodes) {
            if (criterion.startsWith("/")) {
                if (userOrgPaths != null) {
                    for (String path : userOrgPaths) {
                        if (path != null && (path.equalsIgnoreCase(criterion)
                                || path.toLowerCase(Locale.ROOT).startsWith(criterion.toLowerCase(Locale.ROOT) + "/"))) {
                            return true;
                        }
                    }
                }
            } else if (userOrgUnitCodes != null) {
                for (String code : userOrgUnitCodes) {
                    if (code != null && code.strip().equalsIgnoreCase(criterion)) {
                        return true;
                    }
                }
            }
        }
        return false;
    }

    private boolean matchesTitle(String userJobTitle) {
        if (userJobTitle == null || userJobTitle.isBlank()) {
            return false;
        }
        String normalized = userJobTitle.strip();
        return jobTitles.stream().anyMatch(t -> t.equalsIgnoreCase(normalized));
    }

    /** Reads the membership rule stored in the attributes of a functional group. */
    public static MembershipRule readFrom(GroupModel group) {
        if (group == null) {
            return EMPTY;
        }
        List<String> orgCodes = group.getAttributeStream(GroupAttributes.RULE_ORG_UNIT_CODES).toList();
        List<String> titles = group.getAttributeStream(GroupAttributes.RULE_JOB_TITLES).toList();
        String mode = group.getFirstAttribute(GroupAttributes.RULE_MATCH_MODE);
        return new MembershipRule(orgCodes, titles, mode);
    }

    /** Writes or clears the membership rule attributes on a functional group. */
    public void writeTo(GroupModel group) {
        if (orgUnitCodes.isEmpty()) {
            group.removeAttribute(GroupAttributes.RULE_ORG_UNIT_CODES);
        } else {
            group.setAttribute(GroupAttributes.RULE_ORG_UNIT_CODES, orgUnitCodes);
        }
        if (jobTitles.isEmpty()) {
            group.removeAttribute(GroupAttributes.RULE_JOB_TITLES);
        } else {
            group.setAttribute(GroupAttributes.RULE_JOB_TITLES, jobTitles);
        }
        if (isEmpty()) {
            group.removeAttribute(GroupAttributes.RULE_MATCH_MODE);
        } else {
            group.setSingleAttribute(GroupAttributes.RULE_MATCH_MODE, matchMode);
        }
    }

    private static List<String> normalizeList(List<String> raw) {
        if (raw == null || raw.isEmpty()) {
            return List.of();
        }
        return raw.stream()
                .filter(Objects::nonNull)
                .map(String::strip)
                .filter(s -> !s.isEmpty())
                .distinct()
                .toList();
    }

    private static String normalizeMatchMode(String mode) {
        if (mode == null || mode.isBlank()) {
            return MATCH_ANY;
        }
        String upper = mode.strip().toUpperCase(Locale.ROOT);
        if (!MATCH_ANY.equals(upper) && !MATCH_ALL.equals(upper)) {
            throw GroupsProblem.invalid("matchMode", "matchMode must be ANY or ALL");
        }
        return upper;
    }
}
