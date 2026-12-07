package org.keycloak.lockhead.groups;

import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

import org.keycloak.lockhead.common.admin.AdminAction;
import org.keycloak.models.ClientModel;
import org.keycloak.models.GroupModel;
import org.keycloak.models.KeycloakSession;
import org.keycloak.models.RealmModel;
import org.keycloak.models.UserModel;

import static org.keycloak.lockhead.groups.GroupAttributes.ACR_MFA;
import static org.keycloak.lockhead.groups.GroupAttributes.ACR_PHR;
import static org.keycloak.lockhead.groups.GroupAttributes.APPLIED_POLICY;
import static org.keycloak.lockhead.groups.GroupAttributes.CLIENT_GROUP_ATTRIBUTES;
import static org.keycloak.lockhead.groups.GroupAttributes.DESCRIPTION;
import static org.keycloak.lockhead.groups.GroupAttributes.EMPLOYEE_ID;
import static org.keycloak.lockhead.groups.GroupAttributes.FUNC_PREFIX;
import static org.keycloak.lockhead.groups.GroupAttributes.FUNC_ROOT;
import static org.keycloak.lockhead.groups.GroupAttributes.HEAD_ALIAS;
import static org.keycloak.lockhead.groups.GroupAttributes.HEAD_USER_ID;
import static org.keycloak.lockhead.groups.GroupAttributes.JOB_TITLE;
import static org.keycloak.lockhead.groups.GroupAttributes.MAX_ORG_DEPTH;
import static org.keycloak.lockhead.groups.GroupAttributes.ORG_PREFIX;
import static org.keycloak.lockhead.groups.GroupAttributes.ORG_ROOT;
import static org.keycloak.lockhead.groups.GroupAttributes.ORG_UNIT_CODE;
import static org.keycloak.lockhead.groups.GroupAttributes.PASSKEY_REQUIRED_PATH;
import static org.keycloak.lockhead.groups.GroupAttributes.PRIMARY_ORG_GROUP_ID;
import static org.keycloak.lockhead.groups.GroupAttributes.REALM_POLICY_GROUPS;
import static org.keycloak.lockhead.groups.GroupAttributes.SOURCE;
import static org.keycloak.lockhead.groups.GroupAttributes.SOURCE_ADMIN;
import static org.keycloak.lockhead.groups.GroupAttributes.SOURCE_MANUAL;
import static org.keycloak.lockhead.groups.GroupAttributes.SOURCE_ORG;
import static org.keycloak.lockhead.groups.GroupAttributes.SOURCE_RULE;
import static org.keycloak.lockhead.groups.GroupAttributes.STATUS;
import static org.keycloak.lockhead.groups.GroupAttributes.STATUS_ACTIVE;
import static org.keycloak.lockhead.groups.GroupAttributes.STATUS_INACTIVE;
import static org.keycloak.lockhead.groups.GroupAttributes.funcExpiryAttr;
import static org.keycloak.lockhead.groups.GroupAttributes.funcSourceAttr;

/**
 * Organisation tree ({@code /org/...}), functional groups ({@code /func/...}), automatic membership rules,
 * and user org unit assignment (FR-SSO-07.01 to 07.06, MH-26, TC-SSO-13).
 */
public class GroupService {

    private static final int PAGE_SIZE = 100;

    private final KeycloakSession session;
    private final RealmModel realm;
    private final Clock clock;
    private final GroupLifecycleHook hook;

    public GroupService(KeycloakSession session, RealmModel realm, Clock clock) {
        this(session, realm, clock, null);
    }

    public GroupService(KeycloakSession session, RealmModel realm, Clock clock, GroupLifecycleHook hook) {
        this.session = Objects.requireNonNull(session, "session");
        this.realm = Objects.requireNonNull(realm, "realm");
        this.clock = Objects.requireNonNull(clock, "clock");
        this.hook = GroupLifecycleHooks.dispatcher(hook);
    }

    // -------------------------------------------------------------------------
    // Request and response records
    // -------------------------------------------------------------------------

    public static class CreateOrgUnitRequest {
        public String name;
        public String orgUnitCode;
        public String parentId;
        public String headUserId;
        public String reason;
    }

    public static class UpdateOrgUnitRequest {
        public String name;
        public String orgUnitCode;
        public String parentId;
        public String headUserId;
        public String status;
        public String reason;
    }

    public static class AssignOrgUnitsRequest {
        public String primaryGroupId;
        public String primaryOrgUnitCode;
        public List<String> secondaryGroupIds;
        public List<String> secondaryOrgUnitCodes;
        public String jobTitle;
        public String reason;
    }

    public static class CreateFunctionalGroupRequest {
        public String name;
        public String description;
        public String appliedPolicy;
        public MembershipRule rule;
        public String reason;
    }

    public static class UpdateFunctionalGroupRequest {
        public String name;
        public String description;
        public String appliedPolicy;
        public MembershipRule rule;
        public String reason;
    }

    public static class AddFunctionalMemberRequest {
        public String userId;
        public String expiresAt;
        public String reason;
    }

    public record OrgUnitNode(
            String id,
            String name,
            String path,
            String orgUnitCode,
            String parentId,
            String status,
            String headUserId,
            String headUsername,
            String headName,
            int level,
            int directMemberCount,
            int totalMemberCount,
            List<OrgUnitNode> children) {
    }

    public record OrgUnitDetail(
            String id,
            String name,
            String path,
            String orgUnitCode,
            String parentId,
            String status,
            String headUserId,
            String headUsername,
            String headName,
            int level,
            int directMemberCount,
            int totalMemberCount,
            Map<String, Object> tokenAttributesPreview,
            List<String> appliedRules,
            String inheritedMfaPolicy) {
    }

    public record OrgMember(
            String userId,
            String username,
            String email,
            String firstName,
            String lastName,
            String employeeId,
            String jobTitle,
            String orgUnitCode,
            boolean primary,
            boolean enabled,
            List<String> mfaMethods) {
    }

    public record UserOrgAssignmentResult(
            String userId,
            String username,
            String orgUnitCode,
            String primaryGroupId,
            String primaryGroupPath,
            List<String> secondaryGroupIds,
            List<String> groups) {
    }

    public record FunctionalGroupSummary(
            String id,
            String name,
            String path,
            String description,
            String appliedPolicy,
            MembershipRule rule,
            int memberCount,
            boolean referenced,
            List<String> referencedBy) {
    }

    public record FunctionalGroupDetail(
            String id,
            String name,
            String path,
            String description,
            String appliedPolicy,
            MembershipRule rule,
            int memberCount,
            List<FunctionalMember> members,
            boolean referenced,
            List<String> referencedBy) {
    }

    public record FunctionalMember(
            String userId,
            String username,
            String email,
            String firstName,
            String lastName,
            String employeeId,
            String jobTitle,
            String source,
            String expiresAt) {
    }

    public record UserGroupSummary(
            String groupId,
            String name,
            String path,
            String source,
            boolean primary,
            String expiresAt) {
    }

    // -------------------------------------------------------------------------
    // Path and hierarchy helpers
    // -------------------------------------------------------------------------

    public static String pathOf(GroupModel group) {
        if (group == null) {
            return "";
        }
        List<String> parts = new ArrayList<>();
        for (GroupModel current = group; current != null; current = current.getParent()) {
            parts.add(0, current.getName());
        }
        return "/" + String.join("/", parts);
    }

    public static boolean isOrgRoot(GroupModel group) {
        return group != null && group.getParent() == null && ORG_ROOT.equals(group.getName());
    }

    public static boolean isOrgUnit(GroupModel group) {
        if (group == null) {
            return false;
        }
        String path = pathOf(group);
        return path.startsWith(ORG_PREFIX + "/");
    }

    public static boolean isOrgGroupOrRoot(GroupModel group) {
        return isOrgRoot(group) || isOrgUnit(group);
    }

    public static boolean isFuncRoot(GroupModel group) {
        return group != null && group.getParent() == null && FUNC_ROOT.equals(group.getName());
    }

    public static boolean isFuncGroup(GroupModel group) {
        if (group == null) {
            return false;
        }
        String path = pathOf(group);
        return path.startsWith(FUNC_PREFIX + "/");
    }

    /** Depth of an org group below {@code /org} ({@code /org} itself is 0, direct children are 1). */
    public static int orgDepth(GroupModel group) {
        int depth = 0;
        for (GroupModel current = group; current != null && current.getParent() != null; current = current.getParent()) {
            depth++;
        }
        return depth;
    }

    public static String statusOf(GroupModel group) {
        String status = group == null ? null : group.getFirstAttribute(STATUS);
        return STATUS_INACTIVE.equalsIgnoreCase(status) ? STATUS_INACTIVE : STATUS_ACTIVE;
    }

    public static String headUserIdOf(GroupModel group) {
        if (group == null) {
            return null;
        }
        String head = group.getFirstAttribute(HEAD_USER_ID);
        if (head == null || head.isBlank()) {
            head = group.getFirstAttribute(HEAD_ALIAS);
        }
        return head == null || head.isBlank() ? null : head.strip();
    }

    public static String descriptionOf(GroupModel group) {
        if (group == null) {
            return null;
        }
        String desc = group.getDescription();
        if (desc == null || desc.isBlank()) {
            desc = group.getFirstAttribute(DESCRIPTION);
        }
        return desc == null || desc.isBlank() ? null : desc.strip();
    }

    // -------------------------------------------------------------------------
    // Org tree & org unit operations
    // -------------------------------------------------------------------------

    public List<OrgUnitNode> getOrgTree(String search) {
        Optional<GroupModel> orgRoot = findTopGroup(ORG_ROOT);
        if (orgRoot.isEmpty()) {
            return List.of();
        }
        String normalizedSearch = search == null || search.isBlank() ? null : search.strip().toLowerCase(Locale.ROOT);
        return orgRoot.get().getSubGroupsStream()
                .sorted(Comparator.comparing(GroupModel::getName))
                .map(child -> buildOrgNode(child, normalizedSearch))
                .filter(Objects::nonNull)
                .toList();
    }

    private OrgUnitNode buildOrgNode(GroupModel group, String search) {
        List<OrgUnitNode> children = group.getSubGroupsStream()
                .sorted(Comparator.comparing(GroupModel::getName))
                .map(child -> buildOrgNode(child, search))
                .filter(Objects::nonNull)
                .toList();

        String code = group.getFirstAttribute(ORG_UNIT_CODE);
        String path = pathOf(group);
        if (search != null && children.isEmpty()) {
            boolean matchesSelf = group.getName().toLowerCase(Locale.ROOT).contains(search)
                    || path.toLowerCase(Locale.ROOT).contains(search)
                    || (code != null && code.toLowerCase(Locale.ROOT).contains(search));
            if (!matchesSelf) {
                return null;
            }
        }

        Set<String> directIds = directMemberIds(group);
        Set<String> totalIds = totalMemberIds(group);
        HeadInfo head = resolveHead(group);
        return new OrgUnitNode(
                group.getId(),
                group.getName(),
                path,
                code,
                group.getParentId(),
                statusOf(group),
                head.userId(),
                head.username(),
                head.fullName(),
                orgDepth(group),
                directIds.size(),
                totalIds.size(),
                children);
    }

    public OrgUnitDetail getOrgUnit(String groupId) {
        GroupModel group = requireOrgUnit(groupId);
        return toOrgUnitDetail(group);
    }

    public OrgUnitDetail createOrgUnit(CreateOrgUnitRequest request) {
        if (request == null) {
            throw GroupsProblem.invalid("body", "Request body is required");
        }
        String name = requireName(request.name);
        String code = requireOrgUnitCode(request.orgUnitCode);
        ensureUniqueOrgUnitCode(code, null);

        GroupModel parent = resolveOrgParent(request.parentId);
        if (STATUS_INACTIVE.equals(statusOf(parent))) {
            throw GroupsProblem.conflict("parentId", "Cannot create a child unit under an inactive org unit");
        }
        int newDepth = orgDepth(parent) + 1;
        if (newDepth > MAX_ORG_DEPTH) {
            throw GroupsProblem.invalid("parentId", "Org tree depth cannot exceed " + MAX_ORG_DEPTH + " levels");
        }
        ensureUniqueSiblingName(parent, name, null);
        String headUserId = validateHeadUser(request.headUserId);

        GroupModel created = session.groups().createGroup(realm, name, parent);
        created.setSingleAttribute(ORG_UNIT_CODE, code);
        created.setSingleAttribute(STATUS, STATUS_ACTIVE);
        created.setSingleAttribute(SOURCE, SOURCE_ADMIN);
        if (headUserId != null) {
            created.setSingleAttribute(HEAD_USER_ID, headUserId);
        }

        emitGroupChanged(created, "org_unit.created", null, request.reason,
                Map.of(ORG_UNIT_CODE, code, STATUS, STATUS_ACTIVE));
        return toOrgUnitDetail(created);
    }

    public OrgUnitDetail updateOrgUnit(String groupId, UpdateOrgUnitRequest request) {
        if (request == null) {
            throw GroupsProblem.invalid("body", "Request body is required");
        }
        GroupModel group = requireOrgUnit(groupId);
        String oldCode = group.getFirstAttribute(ORG_UNIT_CODE);
        String oldPath = pathOf(group);

        GroupModel targetParent = group.getParent();
        boolean moveRequested = request.parentId != null && !request.parentId.isBlank()
                && !request.parentId.strip().equals(group.getParentId());
        if (moveRequested) {
            targetParent = resolveOrgParent(request.parentId);
            if (isSelfOrDescendant(group, targetParent)) {
                throw GroupsProblem.invalid("parentId", "Cannot move an org unit into itself or one of its descendants");
            }
            if (STATUS_INACTIVE.equals(statusOf(targetParent))) {
                throw GroupsProblem.conflict("parentId", "Cannot move an org unit under an inactive parent unit");
            }
            int maxSubtreeDepth = maxSubtreeRelativeDepth(group);
            if (orgDepth(targetParent) + 1 + maxSubtreeDepth > MAX_ORG_DEPTH) {
                throw GroupsProblem.invalid("parentId", "Org tree depth cannot exceed " + MAX_ORG_DEPTH + " levels");
            }
        }

        String newName = request.name == null || request.name.isBlank() ? group.getName() : requireName(request.name);
        if (!newName.equals(group.getName()) || moveRequested) {
            ensureUniqueSiblingName(targetParent, newName, group.getId());
        }
        if (!newName.equals(group.getName())) {
            group.setName(newName);
        }
        if (moveRequested) {
            session.groups().moveGroup(realm, group, targetParent);
        }

        String newCode = oldCode;
        if (request.orgUnitCode != null && !request.orgUnitCode.isBlank()) {
            newCode = requireOrgUnitCode(request.orgUnitCode);
            if (!newCode.equalsIgnoreCase(oldCode)) {
                ensureUniqueOrgUnitCode(newCode, group.getId());
                group.setSingleAttribute(ORG_UNIT_CODE, newCode);
            }
        }

        if (request.headUserId != null) {
            if (request.headUserId.isBlank()) {
                group.removeAttribute(HEAD_USER_ID);
                group.removeAttribute(HEAD_ALIAS);
            } else {
                group.setSingleAttribute(HEAD_USER_ID, validateHeadUser(request.headUserId));
            }
        }

        if (request.status != null && !request.status.isBlank()) {
            String normalizedStatus = request.status.strip().toLowerCase(Locale.ROOT);
            if (!STATUS_ACTIVE.equals(normalizedStatus) && !STATUS_INACTIVE.equals(normalizedStatus)) {
                throw GroupsProblem.invalid("status", "status must be active or inactive");
            }
            group.setSingleAttribute(STATUS, normalizedStatus);
        }

        String currentPath = pathOf(group);
        if (!Objects.equals(oldCode, newCode) || !Objects.equals(oldPath, currentPath)) {
            syncMembersAfterUnitChange(group, oldCode, newCode, request.reason);
        }

        emitGroupChanged(group, "org_unit.updated", null, request.reason,
                Map.of(ORG_UNIT_CODE, newCode == null ? "" : newCode, STATUS, statusOf(group)));
        return toOrgUnitDetail(group);
    }

    /**
     * Dissolves an org unit (FR-SSO-07.04): marks {@code status = inactive} without deleting the unit.
     */
    public OrgUnitDetail dissolveOrgUnit(String groupId, String reason) {
        GroupModel group = requireOrgUnit(groupId);
        group.setSingleAttribute(STATUS, STATUS_INACTIVE);
        emitGroupChanged(group, "org_unit.dissolved", null, reason,
                Map.of(ORG_UNIT_CODE, Optional.ofNullable(group.getFirstAttribute(ORG_UNIT_CODE)).orElse(""),
                        STATUS, STATUS_INACTIVE));
        return toOrgUnitDetail(group);
    }

    /**
     * Deletes an org unit only when it has no members and no child units (FR-SSO-07.04).
     */
    public void deleteOrgUnit(String groupId, String reason) {
        String cleanReason = AdminAction.requireReason(reason);
        GroupModel group = requireOrgUnit(groupId);
        Set<String> totalMembers = totalMemberIds(group);
        long childCount = group.getSubGroupsStream().count();
        if (!totalMembers.isEmpty() || childCount > 0) {
            throw GroupsProblem.conflict(
                    "Cannot delete non-empty org unit " + pathOf(group)
                            + " (members=" + totalMembers.size() + ", childUnits=" + childCount
                            + "); dissolve the unit instead until empty");
        }
        String id = group.getId();
        String name = group.getName();
        String path = pathOf(group);
        String code = Optional.ofNullable(group.getFirstAttribute(ORG_UNIT_CODE)).orElse("");
        session.groups().removeGroup(realm, group);
        hook.onGroupChanged(session, realm, new GroupLifecycleHook.GroupChangedEvent(
                realm.getId(), id, name, path, "org_unit.deleted", null, cleanReason, clock.instant(),
                Map.of(ORG_UNIT_CODE, code)));
    }

    public List<OrgMember> getOrgUnitMembers(String groupId, int first, int max) {
        GroupModel group = requireOrgUnit(groupId);
        String unitCode = group.getFirstAttribute(ORG_UNIT_CODE);
        return directMembers(group).stream()
                .sorted(Comparator.comparing(UserModel::getUsername, String.CASE_INSENSITIVE_ORDER))
                .skip(Math.max(0, first))
                .limit(max <= 0 ? PAGE_SIZE : max)
                .map(user -> toOrgMember(user, group.getId(), unitCode))
                .toList();
    }

    // -------------------------------------------------------------------------
    // User org unit assignment & automatic rule evaluation
    // -------------------------------------------------------------------------

    /**
     * Assigns a user's primary and secondary {@code /org/...} units, updates {@code org_unit_code} to follow the
     * primary unit (FR-SSO-07.05), re-evaluates all {@code /func/...} membership rules, and emits
     * {@code group.changed} and {@code user.updated} (TC-SSO-13).
     */
    public UserOrgAssignmentResult assignUserOrgUnits(String userId, AssignOrgUnitsRequest request) {
        if (request == null) {
            throw GroupsProblem.invalid("body", "Request body is required");
        }
        UserModel user = requireUser(userId);
        GroupModel primaryGroup = resolveRequestedOrgUnit(request.primaryGroupId, request.primaryOrgUnitCode, "primaryOrgUnit");
        if (STATUS_INACTIVE.equals(statusOf(primaryGroup))) {
            throw GroupsProblem.conflict("primaryOrgUnit",
                    "Cannot assign user to inactive org unit " + pathOf(primaryGroup));
        }
        String primaryCode = primaryGroup.getFirstAttribute(ORG_UNIT_CODE);
        if (primaryCode == null || primaryCode.isBlank()) {
            throw GroupsProblem.invalid("primaryOrgUnit", "Primary org unit is missing org_unit_code");
        }

        Map<String, GroupModel> desiredOrgGroups = new LinkedHashMap<>();
        desiredOrgGroups.put(primaryGroup.getId(), primaryGroup);

        if (request.secondaryGroupIds != null) {
            for (String secId : request.secondaryGroupIds) {
                if (secId != null && !secId.isBlank()) {
                    GroupModel sec = requireOrgUnit(secId.strip());
                    requireActiveOrgUnit(sec, "secondaryGroupIds");
                    desiredOrgGroups.put(sec.getId(), sec);
                }
            }
        }
        if (request.secondaryOrgUnitCodes != null) {
            for (String secCode : request.secondaryOrgUnitCodes) {
                if (secCode != null && !secCode.isBlank()) {
                    GroupModel sec = findOrgUnitByCode(secCode.strip())
                            .orElseThrow(() -> GroupsProblem.invalid("secondaryOrgUnitCodes",
                                    "Unknown org_unit_code: " + secCode));
                    requireActiveOrgUnit(sec, "secondaryOrgUnitCodes");
                    desiredOrgGroups.put(sec.getId(), sec);
                }
            }
        }

        if (request.jobTitle != null) {
            if (request.jobTitle.isBlank()) {
                user.removeAttribute(JOB_TITLE);
            } else {
                user.setSingleAttribute(JOB_TITLE, request.jobTitle.strip());
            }
        }

        List<GroupModel> currentOrgGroups = user.getGroupsStream()
                .filter(GroupService::isOrgUnit)
                .toList();

        for (GroupModel existing : currentOrgGroups) {
            if (!desiredOrgGroups.containsKey(existing.getId())) {
                user.leaveGroup(existing);
                emitGroupChanged(existing, "member.removed", user.getId(), request.reason,
                        Map.of("username", user.getUsername(), SOURCE, SOURCE_ORG));
            }
        }

        Set<String> existingOrgIds = currentOrgGroups.stream().map(GroupModel::getId).collect(Collectors.toSet());
        for (GroupModel target : desiredOrgGroups.values()) {
            if (!existingOrgIds.contains(target.getId())) {
                user.joinGroup(target);
                emitGroupChanged(target, "member.added", user.getId(), request.reason,
                        Map.of("username", user.getUsername(), SOURCE, SOURCE_ORG,
                                "primary", Boolean.toString(target.getId().equals(primaryGroup.getId()))));
            }
        }

        user.setSingleAttribute(PRIMARY_ORG_GROUP_ID, primaryGroup.getId());
        user.setSingleAttribute(ORG_UNIT_CODE, primaryCode);

        evaluateRulesForUser(user, request.reason);

        List<String> groupPaths = user.getGroupsStream()
                .map(GroupService::pathOf)
                .sorted()
                .toList();
        List<String> secondaryIds = desiredOrgGroups.keySet().stream()
                .filter(id -> !id.equals(primaryGroup.getId()))
                .toList();

        emitUserUpdated(user, primaryCode, groupPaths, request.reason);

        return new UserOrgAssignmentResult(
                user.getId(),
                user.getUsername(),
                primaryCode,
                primaryGroup.getId(),
                pathOf(primaryGroup),
                secondaryIds,
                groupPaths);
    }

    /**
     * Re-evaluates all {@code /func/...} membership rules for a single user and adds or removes rule-derived
     * functional group memberships accordingly.
     */
    public void evaluateRulesForUser(UserModel user, String reason) {
        Set<String> userOrgCodes = new LinkedHashSet<>();
        Set<String> userOrgPaths = new LinkedHashSet<>();
        String primaryCode = user.getFirstAttribute(ORG_UNIT_CODE);
        if (primaryCode != null && !primaryCode.isBlank()) {
            userOrgCodes.add(primaryCode.strip());
        }
        user.getGroupsStream()
                .filter(GroupService::isOrgUnit)
                .forEach(orgGroup -> {
                    String code = orgGroup.getFirstAttribute(ORG_UNIT_CODE);
                    if (code != null && !code.isBlank()) {
                        userOrgCodes.add(code.strip());
                    }
                    userOrgPaths.add(pathOf(orgGroup));
                });
        String jobTitle = user.getFirstAttribute(JOB_TITLE);

        Set<String> currentGroupIds = user.getGroupsStream().map(GroupModel::getId).collect(Collectors.toSet());
        for (GroupModel funcGroup : allFunctionalGroups()) {
            MembershipRule rule = MembershipRule.readFrom(funcGroup);
            boolean matches = !rule.isEmpty() && rule.matches(userOrgCodes, userOrgPaths, jobTitle);
            boolean isMember = currentGroupIds.contains(funcGroup.getId());
            String source = user.getFirstAttribute(funcSourceAttr(funcGroup.getId()));

            if (matches && !isMember) {
                user.joinGroup(funcGroup);
                user.setSingleAttribute(funcSourceAttr(funcGroup.getId()), SOURCE_RULE);
                emitGroupChanged(funcGroup, "member.added.rule", user.getId(), reason,
                        Map.of("username", user.getUsername(), SOURCE, SOURCE_RULE));
            } else if (!matches && isMember && !SOURCE_MANUAL.equalsIgnoreCase(source)) {
                user.leaveGroup(funcGroup);
                user.removeAttribute(funcSourceAttr(funcGroup.getId()));
                user.removeAttribute(funcExpiryAttr(funcGroup.getId()));
                emitGroupChanged(funcGroup, "member.removed.rule", user.getId(), reason,
                        Map.of("username", user.getUsername(), SOURCE, SOURCE_RULE));
            }
        }
    }

    // -------------------------------------------------------------------------
    // Functional groups CRUD & membership
    // -------------------------------------------------------------------------

    public List<FunctionalGroupSummary> listFunctionalGroups() {
        return allFunctionalGroups().stream()
                .map(this::toFunctionalGroupSummary)
                .toList();
    }

    public FunctionalGroupDetail getFunctionalGroup(String groupId) {
        GroupModel group = requireFunctionalGroup(groupId);
        return toFunctionalGroupDetail(group);
    }

    public FunctionalGroupDetail createFunctionalGroup(CreateFunctionalGroupRequest request) {
        if (request == null) {
            throw GroupsProblem.invalid("body", "Request body is required");
        }
        String name = requireName(request.name);
        GroupModel funcRoot = ensureFuncRoot();
        ensureUniqueSiblingName(funcRoot, name, null);

        GroupModel group = session.groups().createGroup(realm, name, funcRoot);
        applyFunctionalGroupMetadata(group, request.description, request.appliedPolicy, request.rule);

        emitGroupChanged(group, "functional_group.created", null, request.reason,
                Map.of("path", pathOf(group)));

        if (request.rule != null && !request.rule.isEmpty()) {
            evaluateRuleForGroup(group, request.reason);
        }
        return toFunctionalGroupDetail(group);
    }

    public FunctionalGroupDetail updateFunctionalGroup(String groupId, UpdateFunctionalGroupRequest request) {
        if (request == null) {
            throw GroupsProblem.invalid("body", "Request body is required");
        }
        GroupModel group = requireFunctionalGroup(groupId);
        if (request.name != null && !request.name.isBlank()) {
            String newName = requireName(request.name);
            if (!newName.equals(group.getName())) {
                List<String> refs = findReferences(group);
                if (!refs.isEmpty()) {
                    throw GroupsProblem.conflict("name",
                            "Cannot rename functional group " + pathOf(group) + " referenced by: " + String.join(", ", refs));
                }
                ensureUniqueSiblingName(group.getParent(), newName, group.getId());
                group.setName(newName);
            }
        }

        applyFunctionalGroupMetadata(group, request.description, request.appliedPolicy, request.rule);
        emitGroupChanged(group, "functional_group.updated", null, request.reason,
                Map.of("path", pathOf(group)));

        evaluateRuleForGroup(group, request.reason);
        return toFunctionalGroupDetail(group);
    }

    public void deleteFunctionalGroup(String groupId, String reason) {
        GroupModel group = requireFunctionalGroup(groupId);
        List<String> refs = findReferences(group);
        if (!refs.isEmpty()) {
            throw GroupsProblem.conflict(
                    "Functional group " + pathOf(group) + " cannot be deleted because it is referenced by: "
                            + String.join(", ", refs));
        }
        for (UserModel member : directMembers(group)) {
            member.removeAttribute(funcExpiryAttr(group.getId()));
            member.removeAttribute(funcSourceAttr(group.getId()));
        }
        String id = group.getId();
        String name = group.getName();
        String path = pathOf(group);
        session.groups().removeGroup(realm, group);
        hook.onGroupChanged(session, realm, new GroupLifecycleHook.GroupChangedEvent(
                realm.getId(), id, name, path, "functional_group.deleted", null, reason, clock.instant(),
                Map.of("path", path)));
    }

    public FunctionalMember addFunctionalGroupMember(String groupId, AddFunctionalMemberRequest request) {
        if (request == null) {
            throw GroupsProblem.invalid("body", "Request body is required");
        }
        String cleanReason = AdminAction.requireReason(request.reason);
        GroupModel group = requireFunctionalGroup(groupId);
        if (request.userId == null || request.userId.isBlank()) {
            throw GroupsProblem.invalid("userId", "userId is required");
        }
        UserModel user = requireUser(request.userId.strip());

        String expiryString = null;
        if (request.expiresAt != null && !request.expiresAt.isBlank()) {
            Instant expiry = GroupsTime.parseExpiry(request.expiresAt, realm);
            if (!expiry.isAfter(clock.instant())) {
                throw GroupsProblem.invalid("expiresAt", "expiresAt must be in the future");
            }
            expiryString = expiry.toString();
            user.setSingleAttribute(funcExpiryAttr(group.getId()), expiryString);
        } else {
            user.removeAttribute(funcExpiryAttr(group.getId()));
        }

        user.setSingleAttribute(funcSourceAttr(group.getId()), SOURCE_MANUAL);
        boolean alreadyMember = user.getGroupsStream().anyMatch(g -> g.getId().equals(group.getId()));
        if (!alreadyMember) {
            user.joinGroup(group);
        }

        Map<String, Object> details = new LinkedHashMap<>();
        details.put("username", user.getUsername());
        details.put(SOURCE, SOURCE_MANUAL);
        if (expiryString != null) {
            details.put("expiresAt", expiryString);
        }
        emitGroupChanged(group, "member.added", user.getId(), cleanReason, details);
        emitUserUpdated(user, user.getFirstAttribute(ORG_UNIT_CODE),
                user.getGroupsStream().map(GroupService::pathOf).sorted().toList(), cleanReason);

        return toFunctionalMember(user, group);
    }

    public void removeFunctionalGroupMember(String groupId, String userId, String reason) {
        GroupModel group = requireFunctionalGroup(groupId);
        UserModel user = requireUser(userId);
        boolean isMember = user.getGroupsStream().anyMatch(g -> g.getId().equals(group.getId()));
        if (!isMember) {
            throw GroupsProblem.notFound("User is not a member of " + pathOf(group));
        }
        user.leaveGroup(group);
        user.removeAttribute(funcExpiryAttr(group.getId()));
        user.removeAttribute(funcSourceAttr(group.getId()));

        emitGroupChanged(group, "member.removed", user.getId(), reason,
                Map.of("username", user.getUsername()));
        emitUserUpdated(user, user.getFirstAttribute(ORG_UNIT_CODE),
                user.getGroupsStream().map(GroupService::pathOf).sorted().toList(), reason);
    }

    public List<UserGroupSummary> getUserGroups(String userId) {
        UserModel user = requireUser(userId);
        String primaryOrgGroupId = user.getFirstAttribute(PRIMARY_ORG_GROUP_ID);
        String primaryCode = user.getFirstAttribute(ORG_UNIT_CODE);
        return user.getGroupsStream()
                .sorted(Comparator.comparing(GroupService::pathOf))
                .map(group -> {
                    String path = pathOf(group);
                    if (isOrgUnit(group)) {
                        boolean isPrimary = group.getId().equals(primaryOrgGroupId)
                                || (primaryOrgGroupId == null && primaryCode != null
                                        && primaryCode.equalsIgnoreCase(group.getFirstAttribute(ORG_UNIT_CODE)));
                        return new UserGroupSummary(group.getId(), group.getName(), path, SOURCE_ORG, isPrimary, null);
                    }
                    String source = user.getFirstAttribute(funcSourceAttr(group.getId()));
                    if (source == null || source.isBlank()) {
                        source = SOURCE_MANUAL;
                    }
                    String expiresAt = user.getFirstAttribute(funcExpiryAttr(group.getId()));
                    return new UserGroupSummary(group.getId(), group.getName(), path, source, false, expiresAt);
                })
                .toList();
    }

    /** Computes the token claim preview ({@code org_unit_code} and {@code groups}) for a user. */
    public static Map<String, Object> tokenClaimsPreview(UserModel user) {
        Map<String, Object> claims = new LinkedHashMap<>();
        claims.put(ORG_UNIT_CODE, user.getFirstAttribute(ORG_UNIT_CODE));
        claims.put("groups", user.getGroupsStream().map(GroupService::pathOf).sorted().toList());
        return claims;
    }

    // -------------------------------------------------------------------------
    // Policy & client reference detection
    // -------------------------------------------------------------------------

    /**
     * Returns all policy and client references to a functional group.
     * A non-empty list prevents deletion of the functional group (MH-26, LH-014).
     */
    public List<String> findReferences(GroupModel group) {
        List<String> references = new ArrayList<>();
        String path = pathOf(group);
        String name = group.getName();
        String id = group.getId();

        if (PASSKEY_REQUIRED_PATH.equals(path)) {
            references.add("policy:browser-lockhead(" + ACR_PHR + ")");
        }

        String appliedPolicy = group.getFirstAttribute(APPLIED_POLICY);
        if (appliedPolicy != null && !appliedPolicy.isBlank()) {
            references.add("policy:" + appliedPolicy.strip());
        }

        String realmPolicies = realm.getAttribute(REALM_POLICY_GROUPS);
        if (matchesTokenList(realmPolicies, id, name, path)) {
            references.add("policy:realm(" + REALM_POLICY_GROUPS + ")");
        }

        for (ClientModel client : realmClients()) {
            for (String attr : CLIENT_GROUP_ATTRIBUTES) {
                String value = client.getAttribute(attr);
                if (matchesTokenList(value, id, name, path)) {
                    references.add("client:" + client.getClientId());
                    break;
                }
            }
        }
        return references;
    }

    private static boolean matchesTokenList(String raw, String id, String name, String path) {
        if (raw == null || raw.isBlank()) {
            return false;
        }
        for (String token : raw.split("[,;\\s]+")) {
            String trimmed = token.strip();
            if (!trimmed.isEmpty() && (trimmed.equals(id)
                    || trimmed.equalsIgnoreCase(name)
                    || trimmed.equalsIgnoreCase(path))) {
                return true;
            }
        }
        return false;
    }

    // -------------------------------------------------------------------------
    // Internal helpers
    // -------------------------------------------------------------------------

    private void evaluateRuleForGroup(GroupModel funcGroup, String reason) {
        MembershipRule rule = MembershipRule.readFrom(funcGroup);
        Map<String, String> params = Map.of(UserModel.INCLUDE_SERVICE_ACCOUNT, "false");
        for (int first = 0;; first += PAGE_SIZE) {
            List<UserModel> page = session.users().searchForUserStream(realm, params, first, PAGE_SIZE).toList();
            for (UserModel user : page) {
                if (user.getServiceAccountClientLink() != null) {
                    continue;
                }
                evaluateSingleGroupRuleForUser(funcGroup, rule, user, reason);
            }
            if (page.size() < PAGE_SIZE) {
                break;
            }
        }
    }

    private void evaluateSingleGroupRuleForUser(GroupModel funcGroup, MembershipRule rule, UserModel user, String reason) {
        Set<String> userOrgCodes = new LinkedHashSet<>();
        Set<String> userOrgPaths = new LinkedHashSet<>();
        String primaryCode = user.getFirstAttribute(ORG_UNIT_CODE);
        if (primaryCode != null && !primaryCode.isBlank()) {
            userOrgCodes.add(primaryCode.strip());
        }
        user.getGroupsStream()
                .filter(GroupService::isOrgUnit)
                .forEach(orgGroup -> {
                    String code = orgGroup.getFirstAttribute(ORG_UNIT_CODE);
                    if (code != null && !code.isBlank()) {
                        userOrgCodes.add(code.strip());
                    }
                    userOrgPaths.add(pathOf(orgGroup));
                });
        String jobTitle = user.getFirstAttribute(JOB_TITLE);
        boolean matches = !rule.isEmpty() && rule.matches(userOrgCodes, userOrgPaths, jobTitle);
        boolean isMember = user.getGroupsStream().anyMatch(g -> g.getId().equals(funcGroup.getId()));
        String source = user.getFirstAttribute(funcSourceAttr(funcGroup.getId()));

        if (matches && !isMember) {
            user.joinGroup(funcGroup);
            user.setSingleAttribute(funcSourceAttr(funcGroup.getId()), SOURCE_RULE);
            emitGroupChanged(funcGroup, "member.added.rule", user.getId(), reason,
                    Map.of("username", user.getUsername(), SOURCE, SOURCE_RULE));
            emitUserUpdated(user, user.getFirstAttribute(ORG_UNIT_CODE),
                    user.getGroupsStream().map(GroupService::pathOf).sorted().toList(), reason);
        } else if (!matches && isMember && !SOURCE_MANUAL.equalsIgnoreCase(source)) {
            user.leaveGroup(funcGroup);
            user.removeAttribute(funcSourceAttr(funcGroup.getId()));
            user.removeAttribute(funcExpiryAttr(funcGroup.getId()));
            emitGroupChanged(funcGroup, "member.removed.rule", user.getId(), reason,
                    Map.of("username", user.getUsername(), SOURCE, SOURCE_RULE));
            emitUserUpdated(user, user.getFirstAttribute(ORG_UNIT_CODE),
                    user.getGroupsStream().map(GroupService::pathOf).sorted().toList(), reason);
        }
    }

    private void syncMembersAfterUnitChange(GroupModel orgGroup, String oldCode, String newCode, String reason) {
        for (UserModel member : directMembers(orgGroup)) {
            String primaryGroupId = member.getFirstAttribute(PRIMARY_ORG_GROUP_ID);
            String currentUserCode = member.getFirstAttribute(ORG_UNIT_CODE);
            boolean isPrimary = orgGroup.getId().equals(primaryGroupId)
                    || (primaryGroupId == null && oldCode != null && oldCode.equalsIgnoreCase(currentUserCode));
            if (isPrimary && newCode != null) {
                member.setSingleAttribute(ORG_UNIT_CODE, newCode);
            }
            evaluateRulesForUser(member, reason);
            emitUserUpdated(member, member.getFirstAttribute(ORG_UNIT_CODE),
                    member.getGroupsStream().map(GroupService::pathOf).sorted().toList(), reason);
        }
    }

    private void applyFunctionalGroupMetadata(GroupModel group, String description, String appliedPolicy,
            MembershipRule rule) {
        if (description != null) {
            String clean = description.strip();
            group.setDescription(clean.isEmpty() ? null : clean);
            if (clean.isEmpty()) {
                group.removeAttribute(DESCRIPTION);
            } else {
                group.setSingleAttribute(DESCRIPTION, clean);
            }
        }
        if (appliedPolicy != null) {
            if (appliedPolicy.isBlank()) {
                group.removeAttribute(APPLIED_POLICY);
            } else {
                group.setSingleAttribute(APPLIED_POLICY, appliedPolicy.strip());
            }
        }
        if (rule != null) {
            rule.writeTo(group);
        }
    }

    private OrgUnitDetail toOrgUnitDetail(GroupModel group) {
        String code = group.getFirstAttribute(ORG_UNIT_CODE);
        String path = pathOf(group);
        Set<String> directIds = directMemberIds(group);
        Set<String> totalIds = totalMemberIds(group);
        HeadInfo head = resolveHead(group);

        List<String> matchingFuncPaths = new ArrayList<>();
        boolean requiresPasskey = false;
        for (GroupModel funcGroup : allFunctionalGroups()) {
            MembershipRule rule = MembershipRule.readFrom(funcGroup);
            if (rule.matchesOrgUnit(code, path)) {
                String funcPath = pathOf(funcGroup);
                matchingFuncPaths.add(funcPath);
                if (PASSKEY_REQUIRED_PATH.equals(funcPath)
                        || ACR_PHR.equalsIgnoreCase(funcGroup.getFirstAttribute(APPLIED_POLICY))) {
                    requiresPasskey = true;
                }
            }
        }

        List<String> previewGroups = new ArrayList<>();
        previewGroups.add(path);
        previewGroups.addAll(matchingFuncPaths);

        Map<String, Object> tokenPreview = new LinkedHashMap<>();
        tokenPreview.put(ORG_UNIT_CODE, code);
        tokenPreview.put("groups", previewGroups);

        return new OrgUnitDetail(
                group.getId(),
                group.getName(),
                path,
                code,
                group.getParentId(),
                statusOf(group),
                head.userId(),
                head.username(),
                head.fullName(),
                orgDepth(group),
                directIds.size(),
                totalIds.size(),
                tokenPreview,
                matchingFuncPaths,
                requiresPasskey ? ACR_PHR : ACR_MFA);
    }

    private FunctionalGroupSummary toFunctionalGroupSummary(GroupModel group) {
        List<String> refs = findReferences(group);
        return new FunctionalGroupSummary(
                group.getId(),
                group.getName(),
                pathOf(group),
                descriptionOf(group),
                group.getFirstAttribute(APPLIED_POLICY),
                MembershipRule.readFrom(group),
                directMemberIds(group).size(),
                !refs.isEmpty(),
                refs);
    }

    private FunctionalGroupDetail toFunctionalGroupDetail(GroupModel group) {
        List<String> refs = findReferences(group);
        List<FunctionalMember> members = directMembers(group).stream()
                .sorted(Comparator.comparing(UserModel::getUsername, String.CASE_INSENSITIVE_ORDER))
                .map(user -> toFunctionalMember(user, group))
                .toList();
        return new FunctionalGroupDetail(
                group.getId(),
                group.getName(),
                pathOf(group),
                descriptionOf(group),
                group.getFirstAttribute(APPLIED_POLICY),
                MembershipRule.readFrom(group),
                members.size(),
                members,
                !refs.isEmpty(),
                refs);
    }

    private FunctionalMember toFunctionalMember(UserModel user, GroupModel group) {
        String source = user.getFirstAttribute(funcSourceAttr(group.getId()));
        if (source == null || source.isBlank()) {
            source = SOURCE_MANUAL;
        }
        String expiresAt = user.getFirstAttribute(funcExpiryAttr(group.getId()));
        return new FunctionalMember(
                user.getId(),
                user.getUsername(),
                user.getEmail(),
                user.getFirstName(),
                user.getLastName(),
                user.getFirstAttribute(EMPLOYEE_ID),
                user.getFirstAttribute(JOB_TITLE),
                source,
                expiresAt);
    }

    private OrgMember toOrgMember(UserModel user, String groupId, String unitCode) {
        String primaryGroupId = user.getFirstAttribute(PRIMARY_ORG_GROUP_ID);
        String userOrgCode = user.getFirstAttribute(ORG_UNIT_CODE);
        boolean isPrimary = groupId.equals(primaryGroupId)
                || (primaryGroupId == null && unitCode != null && unitCode.equalsIgnoreCase(userOrgCode));
        List<String> mfaMethods = user.credentialManager() == null ? List.of()
                : user.credentialManager().getStoredCredentialsStream()
                        .map(c -> c.getType())
                        .filter(t -> !"password".equals(t))
                        .distinct()
                        .toList();
        return new OrgMember(
                user.getId(),
                user.getUsername(),
                user.getEmail(),
                user.getFirstName(),
                user.getLastName(),
                user.getFirstAttribute(EMPLOYEE_ID),
                user.getFirstAttribute(JOB_TITLE),
                userOrgCode,
                isPrimary,
                user.isEnabled(),
                mfaMethods);
    }

    private record HeadInfo(String userId, String username, String fullName) {
    }

    private HeadInfo resolveHead(GroupModel group) {
        String headId = headUserIdOf(group);
        if (headId == null) {
            return new HeadInfo(null, null, null);
        }
        UserModel head = session.users().getUserById(realm, headId);
        if (head == null) {
            return new HeadInfo(headId, null, null);
        }
        String first = head.getFirstName() == null ? "" : head.getFirstName().strip();
        String last = head.getLastName() == null ? "" : head.getLastName().strip();
        String full = (first + " " + last).strip();
        return new HeadInfo(head.getId(), head.getUsername(), full.isEmpty() ? head.getUsername() : full);
    }

    private List<UserModel> directMembers(GroupModel group) {
        return session.users().getGroupMembersStream(realm, group)
                .filter(u -> u.getServiceAccountClientLink() == null)
                .toList();
    }

    private Set<String> directMemberIds(GroupModel group) {
        return directMembers(group).stream().map(UserModel::getId).collect(Collectors.toCollection(LinkedHashSet::new));
    }

    private Set<String> totalMemberIds(GroupModel group) {
        Set<String> ids = new LinkedHashSet<>(directMemberIds(group));
        group.getSubGroupsStream().forEach(child -> ids.addAll(totalMemberIds(child)));
        return ids;
    }

    private List<GroupModel> allFunctionalGroups() {
        return findTopGroup(FUNC_ROOT)
                .map(root -> root.getSubGroupsStream()
                        .sorted(Comparator.comparing(GroupModel::getName))
                        .toList())
                .orElse(List.of());
    }

    private List<GroupModel> allOrgUnits() {
        Optional<GroupModel> root = findTopGroup(ORG_ROOT);
        if (root.isEmpty()) {
            return List.of();
        }
        List<GroupModel> units = new ArrayList<>();
        collectSubGroups(root.get(), units);
        return units;
    }

    private static void collectSubGroups(GroupModel parent, List<GroupModel> target) {
        parent.getSubGroupsStream().forEach(child -> {
            target.add(child);
            collectSubGroups(child, target);
        });
    }

    private Optional<GroupModel> findTopGroup(String name) {
        return session.groups().getTopLevelGroupsStream(realm)
                .filter(g -> name.equals(g.getName()))
                .findFirst();
    }

    private GroupModel ensureOrgRoot() {
        return findTopGroup(ORG_ROOT)
                .orElseGet(() -> session.groups().createGroup(realm, ORG_ROOT, (GroupModel) null));
    }

    private GroupModel ensureFuncRoot() {
        return findTopGroup(FUNC_ROOT)
                .orElseGet(() -> session.groups().createGroup(realm, FUNC_ROOT, (GroupModel) null));
    }

    public Optional<GroupModel> findOrgUnitByCode(String code) {
        if (code == null || code.isBlank()) {
            return Optional.empty();
        }
        String clean = code.strip();
        return allOrgUnits().stream()
                .filter(g -> clean.equalsIgnoreCase(g.getFirstAttribute(ORG_UNIT_CODE)))
                .findFirst();
    }

    private GroupModel resolveOrgParent(String parentId) {
        if (parentId == null || parentId.isBlank()) {
            return ensureOrgRoot();
        }
        GroupModel parent = session.groups().getGroupById(realm, parentId.strip());
        if (parent == null) {
            throw GroupsProblem.notFound("Parent org unit not found: " + parentId);
        }
        if (!isOrgGroupOrRoot(parent)) {
            throw GroupsProblem.invalid("parentId", "Parent group must be /org or an /org/... unit");
        }
        return parent;
    }

    private GroupModel resolveRequestedOrgUnit(String groupId, String orgUnitCode, String fieldName) {
        if (groupId != null && !groupId.isBlank()) {
            return requireOrgUnit(groupId.strip());
        }
        if (orgUnitCode != null && !orgUnitCode.isBlank()) {
            return findOrgUnitByCode(orgUnitCode.strip())
                    .orElseThrow(() -> GroupsProblem.invalid(fieldName, "Unknown org_unit_code: " + orgUnitCode));
        }
        throw GroupsProblem.invalid(fieldName, "Primary org unit id or org_unit_code is required");
    }

    private static void requireActiveOrgUnit(GroupModel group, String field) {
        if (STATUS_INACTIVE.equals(statusOf(group))) {
            throw GroupsProblem.conflict(field, "Cannot assign user to inactive org unit " + pathOf(group));
        }
    }

    private GroupModel requireOrgUnit(String groupId) {
        if (groupId == null || groupId.isBlank()) {
            throw GroupsProblem.invalid("id", "Org unit id is required");
        }
        GroupModel group = session.groups().getGroupById(realm, groupId);
        if (group == null || !isOrgUnit(group)) {
            throw GroupsProblem.notFound("Org unit not found: " + groupId);
        }
        return group;
    }

    private GroupModel requireFunctionalGroup(String groupId) {
        if (groupId == null || groupId.isBlank()) {
            throw GroupsProblem.invalid("id", "Functional group id is required");
        }
        GroupModel group = session.groups().getGroupById(realm, groupId);
        if (group == null || !isFuncGroup(group)) {
            throw GroupsProblem.notFound("Functional group not found: " + groupId);
        }
        return group;
    }

    private UserModel requireUser(String userId) {
        if (userId == null || userId.isBlank()) {
            throw GroupsProblem.invalid("userId", "User id is required");
        }
        UserModel user = session.users().getUserById(realm, userId);
        if (user == null || user.getServiceAccountClientLink() != null) {
            throw GroupsProblem.notFound("User not found: " + userId);
        }
        return user;
    }

    private String validateHeadUser(String headUserId) {
        if (headUserId == null || headUserId.isBlank()) {
            return null;
        }
        UserModel head = requireUser(headUserId.strip());
        return head.getId();
    }

    private void ensureUniqueOrgUnitCode(String code, String excludeGroupId) {
        for (GroupModel unit : allOrgUnits()) {
            if (excludeGroupId != null && excludeGroupId.equals(unit.getId())) {
                continue;
            }
            String existing = unit.getFirstAttribute(ORG_UNIT_CODE);
            if (existing != null && existing.equalsIgnoreCase(code)) {
                throw GroupsProblem.duplicate(ORG_UNIT_CODE,
                        "org_unit_code " + code + " is already used by " + pathOf(unit));
            }
        }
    }

    private static void ensureUniqueSiblingName(GroupModel parent, String name, String excludeGroupId) {
        boolean duplicate = parent.getSubGroupsStream()
                .filter(sibling -> excludeGroupId == null || !excludeGroupId.equals(sibling.getId()))
                .anyMatch(sibling -> sibling.getName().equalsIgnoreCase(name));
        if (duplicate) {
            throw GroupsProblem.duplicate("name",
                    "A group named " + name + " already exists under " + pathOf(parent));
        }
    }

    private static boolean isSelfOrDescendant(GroupModel unit, GroupModel candidateParent) {
        for (GroupModel current = candidateParent; current != null; current = current.getParent()) {
            if (unit.getId().equals(current.getId())) {
                return true;
            }
        }
        return false;
    }

    private static int maxSubtreeRelativeDepth(GroupModel group) {
        return group.getSubGroupsStream()
                .mapToInt(child -> 1 + maxSubtreeRelativeDepth(child))
                .max()
                .orElse(0);
    }

    private static String requireName(String name) {
        if (name == null || name.isBlank()) {
            throw GroupsProblem.invalid("name", "Group name is required");
        }
        String stripped = name.strip();
        if (stripped.contains("/")) {
            throw GroupsProblem.invalid("name", "Group name must not contain '/'");
        }
        return stripped;
    }

    private static String requireOrgUnitCode(String code) {
        if (code == null || code.isBlank()) {
            throw GroupsProblem.invalid(ORG_UNIT_CODE, "org_unit_code is required");
        }
        String stripped = code.strip();
        if (stripped.length() > 64) {
            throw GroupsProblem.invalid(ORG_UNIT_CODE, "org_unit_code must be at most 64 characters");
        }
        return stripped;
    }

    private Collection<ClientModel> realmClients() {
        try {
            return realm.getClientsStream() == null ? List.of() : realm.getClientsStream().toList();
        } catch (UnsupportedOperationException e) {
            return List.of();
        }
    }

    private void emitGroupChanged(GroupModel group, String action, String userId, String reason,
            Map<String, Object> details) {
        hook.onGroupChanged(session, realm, new GroupLifecycleHook.GroupChangedEvent(
                realm.getId(),
                group.getId(),
                group.getName(),
                pathOf(group),
                action,
                userId,
                reason,
                clock.instant(),
                details));
    }

    private void emitUserUpdated(UserModel user, String primaryOrgCode, List<String> groups, String reason) {
        Map<String, Object> details = new LinkedHashMap<>();
        details.put(ORG_UNIT_CODE, primaryOrgCode);
        details.put("groups", groups);
        String jobTitle = user.getFirstAttribute(JOB_TITLE);
        if (jobTitle != null) {
            details.put(JOB_TITLE, jobTitle);
        }
        hook.onUserUpdated(session, realm, new GroupLifecycleHook.UserUpdatedEvent(
                realm.getId(),
                user.getId(),
                user.getUsername(),
                primaryOrgCode,
                groups,
                reason,
                clock.instant(),
                details));
    }
}
