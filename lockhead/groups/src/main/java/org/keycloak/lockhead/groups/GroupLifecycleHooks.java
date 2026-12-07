package org.keycloak.lockhead.groups;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;

import org.keycloak.models.KeycloakSession;
import org.keycloak.models.RealmModel;

/**
 * Registry and dispatcher for {@link GroupLifecycleHook} listeners, plus a bounded per-realm change history log
 * backing MH-26's change history view.
 */
public final class GroupLifecycleHooks {

    public static final int MAX_HISTORY_PER_REALM = 200;

    private static final List<GroupLifecycleHook> HOOKS = new CopyOnWriteArrayList<>();
    private static final Map<String, List<GroupLifecycleHook.GroupChangedEvent>> HISTORY = new ConcurrentHashMap<>();

    private GroupLifecycleHooks() {
    }

    /** Registers a global hook listener (used by {@code lockhead/outbox} in LH-039 or integration tests). */
    public static void register(GroupLifecycleHook hook) {
        if (hook != null && !HOOKS.contains(hook)) {
            HOOKS.add(hook);
        }
    }

    public static void unregister(GroupLifecycleHook hook) {
        HOOKS.remove(hook);
    }

    /** Returns a composite hook that records history, notifies global hooks, and invokes the given extra hook. */
    public static GroupLifecycleHook dispatcher(GroupLifecycleHook extra) {
        return new GroupLifecycleHook() {
            @Override
            public void onGroupChanged(KeycloakSession session, RealmModel realm, GroupChangedEvent event) {
                recordHistory(realm == null ? event.realmId() : realm.getId(), event);
                for (GroupLifecycleHook hook : HOOKS) {
                    hook.onGroupChanged(session, realm, event);
                }
                if (extra != null) {
                    extra.onGroupChanged(session, realm, event);
                }
            }

            @Override
            public void onUserUpdated(KeycloakSession session, RealmModel realm, UserUpdatedEvent event) {
                for (GroupLifecycleHook hook : HOOKS) {
                    hook.onUserUpdated(session, realm, event);
                }
                if (extra != null) {
                    extra.onUserUpdated(session, realm, event);
                }
            }
        };
    }

    public static List<GroupLifecycleHook.GroupChangedEvent> history(String realmId) {
        if (realmId == null) {
            return List.of();
        }
        List<GroupLifecycleHook.GroupChangedEvent> list = HISTORY.get(realmId);
        if (list == null) {
            return List.of();
        }
        synchronized (list) {
            return List.copyOf(list);
        }
    }

    public static void clearHistory(String realmId) {
        if (realmId != null) {
            HISTORY.remove(realmId);
        }
    }

    private static void recordHistory(String realmId, GroupLifecycleHook.GroupChangedEvent event) {
        if (realmId == null) {
            return;
        }
        List<GroupLifecycleHook.GroupChangedEvent> list = HISTORY.computeIfAbsent(realmId,
                k -> Collections.synchronizedList(new ArrayList<>()));
        synchronized (list) {
            list.add(0, event);
            if (list.size() > MAX_HISTORY_PER_REALM) {
                list.subList(MAX_HISTORY_PER_REALM, list.size()).clear();
            }
        }
    }
}
