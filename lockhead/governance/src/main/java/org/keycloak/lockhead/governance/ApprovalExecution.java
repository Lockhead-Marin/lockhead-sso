package org.keycloak.lockhead.governance;

import java.util.function.Supplier;

import org.keycloak.models.KeycloakSession;

/**
 * Marks the current execution scope as applying an approved {@code LOCKHEAD_APPROVAL_REQUEST},
 * so {@link NativeAdminApprovalGuard} allows the underlying model mutations to proceed.
 */
public final class ApprovalExecution {

    public static final String SESSION_ATTR = "lockhead.governance.applying";

    private static final ThreadLocal<Integer> DEPTH = ThreadLocal.withInitial(() -> 0);

    private ApprovalExecution() {
    }

    public static boolean isApplying(KeycloakSession session) {
        if (DEPTH.get() > 0) {
            return true;
        }
        if (session == null) {
            return false;
        }
        try {
            return Boolean.TRUE.equals(session.getAttribute(SESSION_ATTR));
        } catch (UnsupportedOperationException e) {
            return false;
        }
    }

    public static <T> T runWithApproval(KeycloakSession session, Supplier<T> action) {
        int previousDepth = DEPTH.get();
        DEPTH.set(previousDepth + 1);
        boolean setOnSession = false;
        if (session != null) {
            try {
                session.setAttribute(SESSION_ATTR, Boolean.TRUE);
                setOnSession = true;
            } catch (UnsupportedOperationException ignored) {
                // Minimal test session proxy may not implement session attributes; ThreadLocal still tracks it.
            }
        }
        try {
            return action.get();
        } finally {
            if (previousDepth == 0) {
                DEPTH.remove();
            } else {
                DEPTH.set(previousDepth);
            }
            if (setOnSession && previousDepth == 0) {
                try {
                    session.removeAttribute(SESSION_ATTR);
                } catch (UnsupportedOperationException ignored) {
                }
            }
        }
    }
}
