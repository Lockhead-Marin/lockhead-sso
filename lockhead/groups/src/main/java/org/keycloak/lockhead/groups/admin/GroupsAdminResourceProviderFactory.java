package org.keycloak.lockhead.groups.admin;

import org.keycloak.Config;
import org.keycloak.lockhead.common.admin.LockheadAdminContext;
import org.keycloak.lockhead.common.admin.LockheadAdminResourceProviderFactory;
import org.keycloak.lockhead.groups.GroupExpiryJob;
import org.keycloak.models.KeycloakSession;
import org.keycloak.models.KeycloakSessionFactory;
import org.keycloak.models.utils.PostMigrationEvent;
import org.keycloak.services.scheduled.ClusterAwareScheduledTaskRunner;
import org.keycloak.timer.TimerProvider;

import org.jboss.logging.Logger;

/**
 * Mounts {@link GroupsResource} at {@code /admin/realms/{realm}/lockhead-groups} and schedules
 * {@link GroupExpiryJob} once the database is migrated.
 * <p>
 * SPI option {@code --spi-admin-realm-restapi-extension--lockhead-groups--job-interval} sets the job interval in
 * seconds (default 300); 0 turns the job off.
 */
public class GroupsAdminResourceProviderFactory extends LockheadAdminResourceProviderFactory {

    public static final String ID = "lockhead-groups";
    public static final long DEFAULT_INTERVAL_SECONDS = 300;

    private static final Logger LOG = Logger.getLogger(GroupsAdminResourceProviderFactory.class);

    private long intervalMillis = DEFAULT_INTERVAL_SECONDS * 1000;

    @Override
    public String getId() {
        return ID;
    }

    @Override
    protected Object createResource(LockheadAdminContext context) {
        return new GroupsResource(context);
    }

    @Override
    public void init(Config.Scope config) {
        intervalMillis = config.getLong("job-interval", DEFAULT_INTERVAL_SECONDS) * 1000;
    }

    @Override
    public void postInit(KeycloakSessionFactory factory) {
        if (intervalMillis <= 0) {
            LOG.info("Lockhead groups expiry job is off");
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
                GroupExpiryJob job = new GroupExpiryJob();
                timer.schedule(new ClusterAwareScheduledTaskRunner(factory, job, intervalMillis), intervalMillis);
                LOG.debugf("Scheduled %s every %d ms", job.getTaskName(), intervalMillis);
            }
        }
    }
}
