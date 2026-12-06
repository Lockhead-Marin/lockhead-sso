package org.keycloak.lockhead.common.email;

import java.util.Map;
import java.util.regex.Pattern;

import org.keycloak.email.EmailException;
import org.keycloak.email.EmailTemplateProvider;
import org.keycloak.models.KeycloakSession;
import org.keycloak.models.RealmModel;
import org.keycloak.models.UserModel;

/**
 * Sends an email from the realm's email theme by template id (lockhead/wiki/notifications.md).
 * <p>
 * Template id {@code lockhead-new-device} renders {@code html/lockhead-new-device.ftl} and
 * {@code text/lockhead-new-device.ftl} with subject message key {@code lockheadNewDeviceSubject}.
 */
public final class LockheadEmails {

    private static final Pattern TEMPLATE_ID = Pattern.compile("[a-z0-9]+(-[a-z0-9]+)*");

    private LockheadEmails() {
    }

    /** Sends the template to the user's email address. */
    public static void send(KeycloakSession session, RealmModel realm, UserModel user, String templateId,
            Map<String, Object> attributes) throws EmailException {
        provider(session, realm, user).send(subjectKey(templateId), bodyTemplate(templateId), attributes);
    }

    /** Sends the template to another address, for example the security mailbox; {@code user} may be null. */
    public static void send(KeycloakSession session, RealmModel realm, UserModel user, String templateId,
            Map<String, Object> attributes, String destinationEmail) throws EmailException {
        provider(session, realm, user).send(subjectKey(templateId), bodyTemplate(templateId), attributes,
                destinationEmail);
    }

    /** {@code lockhead-new-device} to {@code lockheadNewDeviceSubject}. */
    public static String subjectKey(String templateId) {
        String[] parts = checked(templateId).split("-");
        StringBuilder key = new StringBuilder(parts[0]);
        for (int i = 1; i < parts.length; i++) {
            key.append(Character.toUpperCase(parts[i].charAt(0))).append(parts[i].substring(1));
        }
        return key.append("Subject").toString();
    }

    /** {@code lockhead-new-device} to {@code lockhead-new-device.ftl}. */
    public static String bodyTemplate(String templateId) {
        return checked(templateId) + ".ftl";
    }

    private static String checked(String templateId) {
        if (templateId == null || !TEMPLATE_ID.matcher(templateId).matches()) {
            throw new IllegalArgumentException("Invalid email template id: " + templateId);
        }
        return templateId;
    }

    private static EmailTemplateProvider provider(KeycloakSession session, RealmModel realm, UserModel user) {
        EmailTemplateProvider provider = session.getProvider(EmailTemplateProvider.class).setRealm(realm);
        return user == null ? provider : provider.setUser(user);
    }
}
