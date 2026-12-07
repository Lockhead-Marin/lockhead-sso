package org.keycloak.lockhead.events;

import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.TimeUnit;

import org.keycloak.events.Event;
import org.keycloak.events.EventType;
import org.keycloak.lockhead.events.jpa.AuthEventEntity;
import org.keycloak.models.KeycloakSession;
import org.keycloak.models.KeycloakTransaction;
import org.keycloak.models.KeycloakTransactionManager;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** A failing event store never fails or blocks the login that produced the event. */
class LockheadEventsListenerProviderTest {

    private final ExecutorService executor = Executors.newSingleThreadExecutor();

    @AfterEach
    void stop() {
        executor.shutdownNow();
    }

    @Test
    void databaseFailureIsLoggedAndLoginContinues() throws Exception {
        CountDownLatch attempted = new CountDownLatch(1);
        EventRecorder recorder = new EventRecorder(() -> executor, entity -> {
            attempted.countDown();
            throw new IllegalStateException("database is down");
        }, 10);
        FakeSession session = new FakeSession();
        LockheadEventsListenerProvider listener = new LockheadEventsListenerProvider(session.proxy(),
                new AuthEventMapper(GeoIpLookup.disabled()), recorder, "LOCKHEAD_DEVICE");

        assertDoesNotThrow(() -> listener.onEvent(loginEvent()));
        assertDoesNotThrow(session::commit);

        assertTrue(attempted.await(5, TimeUnit.SECONDS), "write attempted");
        executor.shutdown();
        assertTrue(executor.awaitTermination(5, TimeUnit.SECONDS));
        assertEquals(0, recorder.pending());
    }

    @Test
    void writeHappensOnlyAfterCommitAndOffTheCallingThread() throws Exception {
        List<AuthEventEntity> written = new CopyOnWriteArrayList<>();
        List<Thread> threads = new CopyOnWriteArrayList<>();
        CountDownLatch done = new CountDownLatch(1);
        EventRecorder recorder = new EventRecorder(() -> executor, entity -> {
            threads.add(Thread.currentThread());
            written.add(entity);
            done.countDown();
        }, 10);
        FakeSession session = new FakeSession();
        LockheadEventsListenerProvider listener = new LockheadEventsListenerProvider(session.proxy(),
                new AuthEventMapper(GeoIpLookup.disabled()), recorder, "LOCKHEAD_DEVICE");

        listener.onEvent(loginEvent());
        assertTrue(written.isEmpty(), "nothing written before commit");
        session.commit();

        assertTrue(done.await(5, TimeUnit.SECONDS));
        assertEquals("LOGIN", written.get(0).getType());
        assertEquals("SUCCESS", written.get(0).getResult());
        assertTrue(threads.get(0) != Thread.currentThread());
    }

    @Test
    void rolledBackEventIsNotWritten() {
        List<AuthEventEntity> written = new ArrayList<>();
        EventRecorder recorder = new EventRecorder(() -> Runnable::run, written::add, 10);
        FakeSession session = new FakeSession();
        new LockheadEventsListenerProvider(session.proxy(), new AuthEventMapper(GeoIpLookup.disabled()), recorder,
                "LOCKHEAD_DEVICE").onEvent(loginEvent());
        session.rollback();
        assertTrue(written.isEmpty());
    }

    @Test
    void rejectedOrFullQueueDropsEventWithoutThrowing() {
        EventRecorder rejecting = new EventRecorder(() -> task -> {
            throw new RejectedExecutionException("shutting down");
        }, entity -> {
        }, 10);
        assertDoesNotThrow(() -> rejecting.submit(entity()));
        assertEquals(0, rejecting.pending());

        List<Runnable> queued = new ArrayList<>();
        EventRecorder full = new EventRecorder(() -> queued::add, entity -> {
        }, 2);
        full.submit(entity());
        full.submit(entity());
        full.submit(entity());
        assertEquals(2, queued.size());
        assertEquals(2, full.pending());
        queued.forEach(Runnable::run);
        assertEquals(0, full.pending());

        EventRecorder noExecutor = new EventRecorder(() -> {
            throw new IllegalStateException("no executor");
        }, entity -> {
        }, 10);
        assertDoesNotThrow(() -> noExecutor.submit(entity()));
    }

    private static AuthEventEntity entity() {
        AuthEventEntity entity = new AuthEventEntity();
        entity.setId("x");
        entity.setType("LOGIN");
        return entity;
    }

    private static Event loginEvent() {
        Event event = new Event();
        event.setId("e1");
        event.setTime(System.currentTimeMillis());
        event.setType(EventType.LOGIN);
        event.setRealmId("realm");
        event.setUserId("user");
        event.setClientId("portal");
        event.setIpAddress("203.0.113.7");
        return event;
    }

    /**
     * Just enough of a session: a transaction manager that collects after-completion transactions,
     * and a context that throws, as outside an HTTP request.
     */
    private static final class FakeSession {

        private final List<KeycloakTransaction> afterCompletion = new ArrayList<>();

        KeycloakSession proxy() {
            KeycloakTransactionManager tm = (KeycloakTransactionManager) Proxy.newProxyInstance(
                    getClass().getClassLoader(), new Class<?>[] { KeycloakTransactionManager.class },
                    (p, method, args) -> {
                        if (method.getName().equals("enlistAfterCompletion")) {
                            afterCompletion.add((KeycloakTransaction) args[0]);
                            return null;
                        }
                        throw new UnsupportedOperationException(method.getName());
                    });
            return (KeycloakSession) Proxy.newProxyInstance(getClass().getClassLoader(),
                    new Class<?>[] { KeycloakSession.class }, (p, method, args) -> {
                        if (method.getName().equals("getTransactionManager")) {
                            return tm;
                        }
                        throw new UnsupportedOperationException(method.getName());
                    });
        }

        void commit() {
            afterCompletion.forEach(t -> {
                t.begin();
                t.commit();
            });
        }

        void rollback() {
            afterCompletion.forEach(t -> {
                t.begin();
                t.rollback();
            });
        }
    }
}
