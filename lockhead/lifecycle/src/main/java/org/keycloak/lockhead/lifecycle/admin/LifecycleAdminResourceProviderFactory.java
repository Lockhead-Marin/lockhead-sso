package org.keycloak.lockhead.lifecycle.admin;

import org.keycloak.Config;
import org.keycloak.lockhead.common.admin.LockheadAdminContext;
import org.keycloak.lockhead.common.admin.LockheadAdminResourceProviderFactory;
import org.keycloak.lockhead.lifecycle.LifecycleJobs;
import org.keycloak.models.KeycloakSession;
import org.keycloak.models.KeycloakSessionFactory;
import org.keycloak.models.utils.PostMigrationEvent;
import org.keycloak.services.scheduled.ClusterAwareScheduledTaskRunner;
import org.keycloak.timer.TimerProvider;

import org.jboss.logging.Logger;

/**
 * Mounts {@link LifecycleResource} at {@code /admin/realms/{realm}/lockhead-lifecycle} and schedules
 * {@link LifecycleJobs} once the database is migrated.
 * <p>
 * SPI option {@code --spi-admin-realm-restapi-extension--lockhead-lifecycle--job-interval} sets the job interval in
 * seconds (default 300); 0 turns the jobs off.
 */
public class LifecycleAdminResourceProviderFactory extends LockheadAdminResourceProviderFactory {

    public static final String ID = "lockhead-lifecycle";
    public static final long DEFAULT_INTERVAL_SECONDS = 300;

    private static final Logger LOG = Logger.getLogger(LifecycleAdminResourceProviderFactory.class);

    private long intervalMillis = DEFAULT_INTERVAL_SECONDS * 1000;

    @Override
    public String getId() {
        return ID;
    }

    @Override
    protected Object createResource(LockheadAdminContext context) {
        return new LifecycleResource(context);
    }

    @Override
    public void init(Config.Scope config) {
        intervalMillis = config.getLong("job-interval", DEFAULT_INTERVAL_SECONDS) * 1000;
    }

    @Override
    public void postInit(KeycloakSessionFactory factory) {
        if (intervalMillis <= 0) {
            LOG.info("Lockhead lifecycle jobs are off");
            return;
        }
        factory.register(event -> {
            if (event instanceof PostMigrationEvent migrated) {
                schedule(migrated.getFactory());
            }
        });
    }

    private void schedule(KeycloakSessionFactory factory) {
        try (KeycloakSession session = factory.create()) {
            TimerProvider timer = session.getProvider(TimerProvider.class);
            if (timer != null) {
                LifecycleJobs jobs = new LifecycleJobs();
                timer.schedule(new ClusterAwareScheduledTaskRunner(factory, jobs, intervalMillis), intervalMillis);
                LOG.debugf("Scheduled %s every %d ms", jobs.getTaskName(), intervalMillis);
            }
        }
    }
}
