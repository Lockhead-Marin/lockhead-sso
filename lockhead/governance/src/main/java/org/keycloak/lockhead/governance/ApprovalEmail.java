package org.keycloak.lockhead.governance;

import java.util.LinkedHashMap;
import java.util.Map;

import org.keycloak.email.EmailException;
import org.keycloak.lockhead.common.LockheadRoles;
import org.keycloak.lockhead.common.email.LockheadEmails;
import org.keycloak.lockhead.governance.jpa.ApprovalRequestEntity;
import org.keycloak.models.KeycloakSession;
import org.keycloak.models.RealmModel;
import org.keycloak.models.RoleModel;
import org.keycloak.models.UserModel;

import org.jboss.logging.Logger;

/**
 * Sends the {@code lockhead-approval-request} email template when an approval request is submitted or decided
 * (notifications.md, FR-SSO-08.05, FR-SSO-10.05).
 * <p>
 * Email delivery is best-effort: missing SMTP settings or template failures are logged and never roll back an
 * approval transaction.
 */
public final class ApprovalEmail {

    public static final String TEMPLATE_ID = "lockhead-approval-request";

    private static final Logger LOG = Logger.getLogger(ApprovalEmail.class);

    private ApprovalEmail() {
    }

    @FunctionalInterface
    public interface Sender {
        void notify(KeycloakSession session, RealmModel realm, ApprovalRequestEntity request, String eventType);
    }

    public static void send(KeycloakSession session, RealmModel realm, ApprovalRequestEntity request,
            String eventType) {
        if (session == null || realm == null || request == null) {
            return;
        }
        Map<String, Object> attributes = new LinkedHashMap<>();
        attributes.put("requestId", request.getId());
        attributes.put("kind", request.getKind());
        attributes.put("target", request.getTarget());
        attributes.put("status", request.getStatus());
        attributes.put("requestedBy", request.getRequestedByUsername() != null
                ? request.getRequestedByUsername()
                : request.getRequestedBy());
        attributes.put("decidedBy", request.getDecidedByUsername() != null
                ? request.getDecidedByUsername()
                : request.getDecidedBy());
        attributes.put("decisionNote", request.getDecisionNote());
        attributes.put("eventType", eventType);

        // Notify requester if they have an email address.
        sendToUserById(session, realm, request.getRequestedBy(), attributes);

        // When a new request is submitted, also notify users holding iam.approver (excluding the requester).
        if ("submitted".equals(eventType)) {
            notifyApprovers(session, realm, request.getRequestedBy(), attributes);
        }
    }

    private static void notifyApprovers(KeycloakSession session, RealmModel realm, String requesterId,
            Map<String, Object> attributes) {
        try {
            RoleModel approverRole = realm.getRole(LockheadRoles.IAM_APPROVER);
            if (approverRole == null) {
                return;
            }
            session.users().getRoleMembersStream(realm, approverRole)
                    .filter(u -> u != null && u.isEnabled() && !u.getId().equals(requesterId))
                    .forEach(u -> sendToUser(session, realm, u, attributes));
        } catch (RuntimeException e) {
            LOG.debugf(e, "Could not enumerate iam.approver members for approval notification");
        }
    }

    private static void sendToUserById(KeycloakSession session, RealmModel realm, String userId,
            Map<String, Object> attributes) {
        if (userId == null) {
            return;
        }
        try {
            UserModel user = session.users().getUserById(realm, userId);
            if (user != null) {
                sendToUser(session, realm, user, attributes);
            }
        } catch (RuntimeException e) {
            LOG.debugf(e, "Could not look up user %s for approval email", userId);
        }
    }

    private static void sendToUser(KeycloakSession session, RealmModel realm, UserModel user,
            Map<String, Object> attributes) {
        if (user == null || user.getEmail() == null || user.getEmail().isBlank()) {
            return;
        }
        try {
            LockheadEmails.send(session, realm, user, TEMPLATE_ID, attributes);
        } catch (EmailException | RuntimeException e) {
            LOG.debugf(e, "Could not send %s email to %s", TEMPLATE_ID, user.getUsername());
        }
    }
}
