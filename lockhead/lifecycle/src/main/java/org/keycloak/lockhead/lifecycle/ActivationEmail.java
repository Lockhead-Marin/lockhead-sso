package org.keycloak.lockhead.lifecycle;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;

import jakarta.ws.rs.core.UriInfo;

import org.keycloak.authentication.actiontoken.execactions.ExecuteActionsActionToken;
import org.keycloak.common.util.Time;
import org.keycloak.email.EmailException;
import org.keycloak.email.EmailTemplateProvider;
import org.keycloak.lockhead.common.email.LockheadEmails;
import org.keycloak.models.Constants;
import org.keycloak.models.KeycloakSession;
import org.keycloak.models.RealmModel;
import org.keycloak.models.UserModel;
import org.keycloak.services.resources.LoginActionsService;

import org.jboss.logging.Logger;

/**
 * Sends the {@code lockhead-activation} email (FR-SSO-06.01): a single-use link, valid 72 hours, that runs the
 * account's required actions (set password, enrol MFA).
 * <p>
 * Until the Lockhead email theme (LH-004) ships the {@code lockhead-activation} template, sending it fails and the
 * built-in {@code executeActions} email with the same link is sent instead.
 * A privileged {@code adm-} account has no email of its own (FR-SSO-06.11): its link goes to the owner's address.
 */
public final class ActivationEmail {

    public static final String TEMPLATE_ID = "lockhead-activation";
    public static final int LIFESPAN_SECONDS = 72 * 3600;

    private static final Logger LOG = Logger.getLogger(ActivationEmail.class);

    private ActivationEmail() {
    }

    /**
     * @param recipient the user whose email address receives the link: the account itself, or the owner of an
     *            {@code adm-} account
     * @return {@code true} when an email was sent
     */
    public static boolean send(KeycloakSession session, RealmModel realm, UserModel user, UserModel recipient) {
        if (recipient == null || recipient.getEmail() == null) {
            LOG.warnf("No email address for the activation of user %s", user.getId());
            return false;
        }
        List<String> actions = user.getRequiredActionsStream().toList();
        int expiration = Time.currentTime() + LIFESPAN_SECONDS;
        ExecuteActionsActionToken token = new ExecuteActionsActionToken(user.getId(), user.getEmail(), expiration,
                actions, null, null);
        UriInfo uri = session.getContext().getUri();
        String link = LoginActionsService.actionTokenProcessor(uri)
                .queryParam("key", token.serialize(session, realm, uri))
                .build(realm.getName())
                .toString();
        long minutes = TimeUnit.SECONDS.toMinutes(LIFESPAN_SECONDS);

        Map<String, Object> attributes = new HashMap<>();
        attributes.put("link", link);
        attributes.put("linkExpiration", minutes);
        attributes.put("username", user.getUsername());
        attributes.put(Constants.TEMPLATE_ATTR_REQUIRED_ACTIONS, actions);
        try {
            LockheadEmails.send(session, realm, user, TEMPLATE_ID, attributes, recipient.getEmail());
            return true;
        } catch (EmailException | RuntimeException e) {
            LOG.debugf(e, "Template %s not sent, falling back to executeActions", TEMPLATE_ID);
        }
        try {
            session.getProvider(EmailTemplateProvider.class)
                    .setAttribute(Constants.TEMPLATE_ATTR_REQUIRED_ACTIONS, actions)
                    .setAttribute(Constants.IGNORE_ACCEPT_LANGUAGE_HEADER, true)
                    .setRealm(realm)
                    .setUser(recipient)
                    .sendExecuteActions(link, minutes);
            return true;
        } catch (EmailException e) {
            LOG.warnf(e, "Failed to send the activation email for user %s", user.getId());
            return false;
        }
    }
}
