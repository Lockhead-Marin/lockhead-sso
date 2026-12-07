package org.keycloak.lockhead.lifecycle;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeParseException;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.keycloak.Config;
import org.keycloak.email.EmailException;
import org.keycloak.lockhead.common.email.LockheadEmails;
import org.keycloak.models.KeycloakSession;
import org.keycloak.models.RealmModel;
import org.keycloak.models.UserModel;
import org.keycloak.timer.ScheduledTask;

import org.jboss.logging.Logger;

import static org.keycloak.lockhead.lifecycle.LifecycleAttributes.ARCHIVED_AT;
import static org.keycloak.lockhead.lifecycle.LifecycleAttributes.DISABLED_AT;
import static org.keycloak.lockhead.lifecycle.LifecycleAttributes.DISABLED_REASON;
import static org.keycloak.lockhead.lifecycle.LifecycleAttributes.EXPIRES_AT;
import static org.keycloak.lockhead.lifecycle.LifecycleAttributes.LOCKED_AT;
import static org.keycloak.lockhead.lifecycle.LifecycleAttributes.LOCKED_REASON;
import static org.keycloak.lockhead.lifecycle.LifecycleAttributes.REASON_ADMIN;
import static org.keycloak.lockhead.lifecycle.LifecycleAttributes.REASON_EXPIRED;
import static org.keycloak.lockhead.lifecycle.LifecycleAttributes.REASON_SPONSOR_MISSING;
import static org.keycloak.lockhead.lifecycle.LifecycleAttributes.SPONSOR_EMPLOYEE_ID;
import static org.keycloak.lockhead.lifecycle.LifecycleAttributes.SPONSOR_MISSING_SINCE;
import static org.keycloak.lockhead.lifecycle.LifecycleAttributes.SPONSOR_REMINDED_FOR;

/**
 * The timed lifecycle rules, run by the cluster-aware scheduler every few minutes (FR-SSO-06.06, 06.07, MH-21):
 * <ul>
 * <li>expiry: an account is disabled once 23:59 of its {@code expires_at} date has passed in the realm time zone,
 * and its sessions are removed;</li>
 * <li>sponsor reminder: from 14 days before {@code expires_at}, the sponsor is emailed once per expiry date;</li>
 * <li>sponsor missing: when the sponsor is disabled or gone and no new sponsor is set for 7 days, the account is
 * locked;</li>
 * <li>archive: an account disabled for 90 days is marked archived; it is never deleted.</li>
 * </ul>
 * Built-in workflows were evaluated first (A01) and do not fit: they cannot trigger on a date held in a user
 * attribute, and their notify step mails the user, not the sponsor.
 */
public class LifecycleJobs implements ScheduledTask {

    public static final String TASK_NAME = "lockhead-lifecycle";
    public static final int REMINDER_DAYS = 14;
    public static final Duration SPONSOR_GRACE = Duration.ofDays(7);
    public static final Duration ARCHIVE_AFTER = Duration.ofDays(90);
    public static final String SPONSOR_REMINDER_TEMPLATE = "lockhead-sponsor-reminder";

    private static final Logger LOG = Logger.getLogger(LifecycleJobs.class);
    private static final int PAGE = 100;

    /** Emails the sponsor; returns whether the email was sent. */
    @FunctionalInterface
    public interface SponsorNotifier {
        boolean remind(KeycloakSession session, RealmModel realm, UserModel user, UserModel sponsor, LocalDate expiresAt);
    }

    /** What one run changed, for logs and tests. */
    public record Result(int disabled, int reminded, int locked, int archived) {
    }

    private final Clock clock;
    private final SponsorNotifier notifier;

    public LifecycleJobs() {
        this(LifecycleTime.serverClock(), LifecycleJobs::emailSponsor);
    }

    public LifecycleJobs(Clock clock, SponsorNotifier notifier) {
        this.clock = clock;
        this.notifier = notifier;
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
                    // user storage needs the realm in the context outside of a request
                    session.getContext().setRealm(realm);
                    Result result = run(session, realm);
                    if (!result.equals(new Result(0, 0, 0, 0))) {
                        LOG.infof("Lifecycle jobs in realm %s: %s", realm.getName(), result);
                    }
                });
    }

    public Result run(KeycloakSession session, RealmModel realm) {
        Counter counter = new Counter();
        Map<String, String> params = Map.of(UserModel.INCLUDE_SERVICE_ACCOUNT, "false");
        for (int first = 0;; first += PAGE) {
            List<UserModel> page = session.users().searchForUserStream(realm, params, first, PAGE).toList();
            for (UserModel user : page) {
                try {
                    process(session, realm, user, counter);
                } catch (RuntimeException e) {
                    LOG.warnf(e, "Lifecycle jobs failed for user %s", user.getId());
                }
            }
            if (page.size() < PAGE) {
                break;
            }
        }
        return counter.result();
    }

    void process(KeycloakSession session, RealmModel realm, UserModel user, Counter counter) {
        if (user.getFirstAttribute(ARCHIVED_AT) != null || user.getServiceAccountClientLink() != null) {
            return;
        }
        Instant now = clock.instant();
        if (!user.isEnabled()) {
            archiveIfDue(user, now, counter);
            return;
        }

        ZoneId zone = LifecycleTime.zone(realm);
        LocalDate today = LifecycleTime.today(clock, zone);
        LocalDate expiresAt = date(user.getFirstAttribute(EXPIRES_AT));
        if (expiresAt != null && !now.isBefore(LifecycleTime.expiryInstant(expiresAt, zone))) {
            user.setEnabled(false);
            user.setSingleAttribute(DISABLED_AT, now.toString());
            user.setSingleAttribute(DISABLED_REASON, REASON_EXPIRED);
            session.sessions().removeUserSessions(realm, user);
            counter.disabled++;
            return;
        }

        String sponsorId = user.getFirstAttribute(SPONSOR_EMPLOYEE_ID);
        if (sponsorId == null) {
            return;
        }
        Optional<UserModel> sponsor = new LifecycleService(session, realm, clock, null, null).findPerson(sponsorId)
                .filter(UserModel::isEnabled);
        if (sponsor.isPresent()) {
            user.removeAttribute(SPONSOR_MISSING_SINCE);
            if (expiresAt != null && !today.isBefore(expiresAt.minusDays(REMINDER_DAYS))
                    && !expiresAt.toString().equals(user.getFirstAttribute(SPONSOR_REMINDED_FOR))
                    && notifier.remind(session, realm, user, sponsor.get(), expiresAt)) {
                user.setSingleAttribute(SPONSOR_REMINDED_FOR, expiresAt.toString());
                counter.reminded++;
            }
            return;
        }
        Instant missingSince = instant(user.getFirstAttribute(SPONSOR_MISSING_SINCE));
        if (missingSince == null) {
            user.setSingleAttribute(SPONSOR_MISSING_SINCE, now.toString());
        } else if (!now.isBefore(missingSince.plus(SPONSOR_GRACE))) {
            user.setEnabled(false);
            user.setSingleAttribute(LOCKED_AT, now.toString());
            user.setSingleAttribute(LOCKED_REASON, REASON_SPONSOR_MISSING);
            session.sessions().removeUserSessions(realm, user);
            counter.locked++;
        }
    }

    /** Admin-locked accounts are not archived: their lock must be resolved first. */
    private static void archiveIfDue(UserModel user, Instant now, Counter counter) {
        if (user.getFirstAttribute(LOCKED_AT) != null) {
            return;
        }
        Instant disabledAt = instant(user.getFirstAttribute(DISABLED_AT));
        if (disabledAt == null) {
            // disabled outside the lifecycle (admin console, permanent brute-force lockout): start counting now
            user.setSingleAttribute(DISABLED_AT, now.toString());
            String reason = user.getFirstAttribute(UserModel.DISABLED_REASON);
            user.setSingleAttribute(DISABLED_REASON, reason == null ? REASON_ADMIN : reason);
        } else if (!now.isBefore(disabledAt.plus(ARCHIVE_AFTER))) {
            user.setSingleAttribute(ARCHIVED_AT, now.toString());
            counter.archived++;
        }
    }

    static boolean emailSponsor(KeycloakSession session, RealmModel realm, UserModel user, UserModel sponsor,
            LocalDate expiresAt) {
        if (sponsor.getEmail() == null) {
            return false;
        }
        Map<String, Object> attributes = new HashMap<>();
        attributes.put("username", user.getUsername());
        attributes.put("firstName", user.getFirstName());
        attributes.put("lastName", user.getLastName());
        attributes.put("expiresAt", expiresAt.toString());
        try {
            LockheadEmails.send(session, realm, sponsor, SPONSOR_REMINDER_TEMPLATE, attributes, sponsor.getEmail());
            return true;
        } catch (EmailException | RuntimeException e) {
            LOG.warnf("Sponsor reminder for user %s not sent: %s", user.getId(), e.getMessage());
            return false;
        }
    }

    private static LocalDate date(String value) {
        try {
            return value == null || value.isBlank() ? null : LocalDate.parse(value.strip());
        } catch (DateTimeParseException e) {
            return null;
        }
    }

    private static Instant instant(String value) {
        try {
            return value == null || value.isBlank() ? null : Instant.parse(value.strip());
        } catch (DateTimeParseException e) {
            return null;
        }
    }

    static final class Counter {
        int disabled;
        int reminded;
        int locked;
        int archived;

        Result result() {
            return new Result(disabled, reminded, locked, archived);
        }
    }
}
