package org.keycloak.lockhead.events;

import java.util.concurrent.Executor;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Supplier;

import org.keycloak.lockhead.events.jpa.AuthEventEntity;

import org.jboss.logging.Logger;

/**
 * Writes event rows asynchronously so that storage never blocks or fails a login.
 * <p>
 * {@link #submit(AuthEventEntity)} hands the row to an executor and returns at once; the write runs in its own
 * transaction. Any failure (executor rejected, database down, constraint violation) is logged and the row is
 * dropped. At most {@code maxPending} rows wait at a time; more are dropped with a warning, so a slow database
 * cannot exhaust memory.
 */
public class EventRecorder {

    private static final Logger LOG = Logger.getLogger(EventRecorder.class);

    /** Persists one row in a fresh transaction. */
    @FunctionalInterface
    public interface Sink {
        void write(AuthEventEntity entity);
    }

    private final Supplier<Executor> executor;
    private final Sink sink;
    private final int maxPending;
    private final AtomicInteger pending = new AtomicInteger();

    public EventRecorder(Supplier<Executor> executor, Sink sink, int maxPending) {
        this.executor = executor;
        this.sink = sink;
        this.maxPending = maxPending;
    }

    /** Never throws. */
    public void submit(AuthEventEntity entity) {
        if (pending.incrementAndGet() > maxPending) {
            pending.decrementAndGet();
            LOG.warnf("Lockhead event %s %s dropped: %d writes pending", entity.getType(), entity.getId(), maxPending);
            return;
        }
        try {
            executor.get().execute(() -> {
                try {
                    sink.write(entity);
                } catch (Throwable t) {
                    LOG.errorf(t, "Failed to store Lockhead event %s %s", entity.getType(), entity.getId());
                } finally {
                    pending.decrementAndGet();
                }
            });
        } catch (Throwable t) {
            pending.decrementAndGet();
            LOG.errorf(t, "Failed to queue Lockhead event %s %s", entity.getType(), entity.getId());
        }
    }

    int pending() {
        return pending.get();
    }
}
