package org.keycloak.lockhead.lifecycle;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

import org.keycloak.lockhead.lifecycle.Fakes.FakeUser;
import org.keycloak.lockhead.lifecycle.Fakes.MutableClock;
import org.keycloak.lockhead.lifecycle.Fakes.World;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Expiry, sponsor reminder, sponsor-missing lock and archive, driven by a test clock. */
class LifecycleJobsTest {

    // Realm time zone UTC+7: 23:59 local on 2027-03-31 is 16:59Z.
    private static final Instant EXPIRY = Instant.parse("2027-03-31T16:59:00Z");

    private final World world = new World();
    private final MutableClock clock = new MutableClock(Instant.parse("2027-03-01T03:00:00Z"));
    private final List<String> reminders = new ArrayList<>();
    private final LifecycleJobs jobs = new LifecycleJobs(clock, (session, realm, user, sponsor, expiresAt) -> {
        reminders.add(sponsor.getUsername() + ":" + user.getUsername() + ":" + expiresAt);
        return true;
    });
    private FakeUser sponsor;
    private FakeUser contractor;

    @BeforeEach
    void setUp() {
        world.realmAttributes.put(LifecycleTime.REALM_ATTRIBUTE, "Asia/Ho_Chi_Minh");
        sponsor = world.user("binh.tran")
                .attribute(LifecycleAttributes.EMPLOYEE_ID, "E100")
                .attribute(LifecycleAttributes.ACCOUNT_TYPE, "employee");
        contractor = world.user("anh.le")
                .attribute(LifecycleAttributes.EMPLOYEE_ID, "C200")
                .attribute(LifecycleAttributes.ACCOUNT_TYPE, "contractor")
                .attribute(LifecycleAttributes.SPONSOR_EMPLOYEE_ID, "E100")
                .attribute(LifecycleAttributes.EXPIRES_AT, "2027-03-31");
    }

    private LifecycleJobs.Result run() {
        return jobs.run(world.session, world.realm);
    }

    @Test
    void disablesAt2359OnTheExpiryDateInTheRealmTimeZone() {
        clock.now = EXPIRY.minusSeconds(60);
        run();
        assertTrue(contractor.enabled, "still enabled at 23:58");

        clock.now = EXPIRY;
        assertEquals(1, run().disabled());

        assertFalse(contractor.enabled);
        assertEquals(LifecycleAttributes.REASON_EXPIRED,
                Fakes.first(contractor.attributes, LifecycleAttributes.DISABLED_REASON));
        assertEquals(EXPIRY.toString(), Fakes.first(contractor.attributes, LifecycleAttributes.DISABLED_AT));
        assertEquals(List.of(contractor.id), world.sessionsRemovedFor);
        assertTrue(sponsor.enabled);
    }

    @Test
    void remindsTheSponsorOnce14DaysBeforeExpiry() {
        clock.now = Instant.parse("2027-03-16T16:00:00Z"); // 2027-03-16 23:00 local, 15 days before
        run();
        assertTrue(reminders.isEmpty());

        clock.now = Instant.parse("2027-03-16T17:00:00Z"); // 2027-03-17 00:00 local, 14 days before
        assertEquals(1, run().reminded());
        clock.plus(Duration.ofHours(1));
        run();

        assertEquals(List.of("binh.tran:anh.le:2027-03-31"), reminders);

        // a changed expiry date gets its own reminder
        contractor.attribute(LifecycleAttributes.EXPIRES_AT, "2027-03-30");
        run();
        assertEquals(2, reminders.size());
    }

    @Test
    void failedReminderIsRetried() {
        LifecycleJobs failing = new LifecycleJobs(clock, (session, realm, user, s, expiresAt) -> false);
        clock.now = Instant.parse("2027-03-20T03:00:00Z");

        failing.run(world.session, world.realm);

        assertNull(Fakes.first(contractor.attributes, LifecycleAttributes.SPONSOR_REMINDED_FOR));
    }

    @Test
    void locksSevenDaysAfterTheSponsorIsDisabledWithoutANewSponsor() {
        sponsor.enabled = false;
        run();
        assertNotNull(Fakes.first(contractor.attributes, LifecycleAttributes.SPONSOR_MISSING_SINCE));

        clock.plus(Duration.ofDays(7).minusMinutes(1));
        run();
        assertTrue(contractor.enabled);

        clock.plus(Duration.ofMinutes(1));
        assertEquals(1, run().locked());
        assertFalse(contractor.enabled);
        assertEquals(LifecycleAttributes.REASON_SPONSOR_MISSING,
                Fakes.first(contractor.attributes, LifecycleAttributes.LOCKED_REASON));
        assertEquals(UserStatus.ADMIN_LOCKED, UserStatus.of(contractor.model, java.util.Set.of(), null, clock.now));
    }

    @Test
    void newSponsorClearsTheMissingSponsorState() {
        sponsor.enabled = false;
        run();
        world.user("chi.pham")
                .attribute(LifecycleAttributes.EMPLOYEE_ID, "E101")
                .attribute(LifecycleAttributes.ACCOUNT_TYPE, "employee");
        contractor.attribute(LifecycleAttributes.SPONSOR_EMPLOYEE_ID, "E101");

        clock.plus(Duration.ofDays(8));
        run();

        assertTrue(contractor.enabled);
        assertNull(Fakes.first(contractor.attributes, LifecycleAttributes.SPONSOR_MISSING_SINCE));
    }

    @Test
    void archivesNinetyDaysAfterDisableAndNeverDeletes() {
        clock.now = EXPIRY;
        run();

        clock.plus(Duration.ofDays(90).minusMinutes(1));
        run();
        assertNull(Fakes.first(contractor.attributes, LifecycleAttributes.ARCHIVED_AT));

        clock.plus(Duration.ofMinutes(1));
        assertEquals(1, run().archived());
        assertNotNull(Fakes.first(contractor.attributes, LifecycleAttributes.ARCHIVED_AT));
        assertTrue(world.users.contains(contractor));
        assertEquals(UserStatus.ARCHIVED, UserStatus.of(contractor.model, java.util.Set.of(), null, clock.now));
    }

    @Test
    void accountsDisabledOutsideTheLifecycleStartCountingWhenSeen() {
        sponsor.enabled = false;
        sponsor.attribute(org.keycloak.models.UserModel.DISABLED_REASON, "permanentLockout");
        run();
        assertEquals(clock.now.toString(), Fakes.first(sponsor.attributes, LifecycleAttributes.DISABLED_AT));
        assertEquals("permanentLockout", Fakes.first(sponsor.attributes, LifecycleAttributes.DISABLED_REASON));

        clock.plus(Duration.ofDays(90));
        run();
        assertNotNull(Fakes.first(sponsor.attributes, LifecycleAttributes.ARCHIVED_AT));
    }

    @Test
    void lockedAccountsAreNotArchived() {
        contractor.enabled = false;
        contractor.attribute(LifecycleAttributes.LOCKED_AT, clock.now.toString());

        clock.plus(Duration.ofDays(365));
        run();

        assertNull(Fakes.first(contractor.attributes, LifecycleAttributes.ARCHIVED_AT));
    }

    @Test
    void pagesThroughAllUsers() {
        for (int i = 0; i < 250; i++) {
            world.user(String.format("x%03d", i)).attribute(LifecycleAttributes.EXPIRES_AT, "2027-02-01");
        }

        assertEquals(250, run().disabled());
    }
}
