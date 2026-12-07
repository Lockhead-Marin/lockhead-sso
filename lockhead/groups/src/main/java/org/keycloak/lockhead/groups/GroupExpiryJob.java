package org.keycloak.lockhead.groups;

import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.keycloak.Config;
import org.keycloak.models.GroupModel;
import org.keycloak.models.KeycloakSession;
import org.keycloak.models.RealmModel;
import org.keycloak.models.UserModel;
import org.keycloak.timer.ScheduledTask;

import org.jboss.logging.Logger;

import static org.keycloak.lockhead.groups.GroupAttributes.FUNC_ROOT;
import static org.keycloak.lockhead.groups.GroupAttributes.ORG_UNIT_CODE;
import static org.keycloak.lockhead.groups.GroupAttributes.funcExpiryAttr;
import static org.keycloak.lockhead.groups.GroupAttributes.funcSourceAttr;

/**
 * Scheduled job that removes expired {@code /func/...} group memberships (FR-SSO-07.03).
 */
public class GroupExpiryJob implements ScheduledTask {

    public static final String TASK_NAME = "lockhead-groups-expiry";
    private static final Logger LOG = Logger.getLogger(GroupExpiryJob.class);

    public record ExpiredMembership(String userId, String username, String groupId, String groupPath, Instant expiredAt) {
    }

    public record Result(int expiredRemoved, List<ExpiredMembership> memberships) {
    }

    private final Clock clock;
    private final GroupLifecycleHook hook;

    public GroupExpiryJob() {
        this(GroupsTime.serverClock(), null);
    }

    public GroupExpiryJob(Clock clock) {
        this(clock, null);
    }

    public GroupExpiryJob(Clock clock, GroupLifecycleHook hook) {
        this.clock = clock;
        this.hook = GroupLifecycleHooks.dispatcher(hook);
    }

    @Override
    public String getTaskName() {
        return TASK_NAME;
    }

    @Override
    public void run(KeycloakSession session) {
        String adminRealm = Config.getAdminRealm();
        session.realms().getRealmsStream()
                .filter(realm -> !realm.getName().equals(adminRealm))
                .toList()
                .forEach(realm -> {
                    session.getContext().setRealm(realm);
                    Result result = run(session, realm);
                    if (result.expiredRemoved() > 0) {
                        LOG.infof("Removed %d expired functional group memberships in realm %s",
                                result.expiredRemoved(), realm.getName());
                    }
                });
    }

    public Result run(KeycloakSession session, RealmModel realm) {
        Instant now = clock.instant();
        List<ExpiredMembership> removed = new ArrayList<>();

        Optional<GroupModel> funcRoot = session.groups().getTopLevelGroupsStream(realm)
                .filter(g -> FUNC_ROOT.equals(g.getName()))
                .findFirst();
        if (funcRoot.isEmpty()) {
            return new Result(0, List.of());
        }

        List<GroupModel> funcGroups = funcRoot.get().getSubGroupsStream().toList();
        for (GroupModel group : funcGroups) {
            String expiryAttr = funcExpiryAttr(group.getId());
            String sourceAttr = funcSourceAttr(group.getId());
            String path = GroupService.pathOf(group);
            List<UserModel> members = session.users().getGroupMembersStream(realm, group)
                    .filter(u -> u.getServiceAccountClientLink() == null)
                    .toList();

            for (UserModel user : members) {
                Instant expiresAt = GroupsTime.parseStoredInstant(user.getFirstAttribute(expiryAttr));
                if (expiresAt != null && !now.isBefore(expiresAt)) {
                    user.leaveGroup(group);
                    user.removeAttribute(expiryAttr);
                    user.removeAttribute(sourceAttr);

                    ExpiredMembership entry = new ExpiredMembership(
                            user.getId(), user.getUsername(), group.getId(), path, expiresAt);
                    removed.add(entry);

                    Map<String, Object> details = new LinkedHashMap<>();
                    details.put("username", user.getUsername());
                    details.put("expiredAt", expiresAt.toString());
                    hook.onGroupChanged(session, realm, new GroupLifecycleHook.GroupChangedEvent(
                            realm.getId(), group.getId(), group.getName(), path,
                            "member.expired", user.getId(), "Functional group membership expired", now, details));

                    List<String> remainingGroups = user.getGroupsStream()
                            .map(GroupService::pathOf)
                            .sorted()
                            .toList();
                    String primaryCode = user.getFirstAttribute(ORG_UNIT_CODE);
                    hook.onUserUpdated(session, realm, new GroupLifecycleHook.UserUpdatedEvent(
                            realm.getId(), user.getId(), user.getUsername(), primaryCode,
                            remainingGroups, "Functional group membership expired", now,
                            Map.of("expiredGroup", path, "groups", remainingGroups)));
                }
            }
        }

        return new Result(removed.size(), List.copyOf(removed));
    }
}
