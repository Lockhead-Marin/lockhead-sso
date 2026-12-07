package org.keycloak.lockhead.clients.admin;

import org.keycloak.Config;
import org.keycloak.lockhead.clients.BackChannelLogoutProbe;
import org.keycloak.lockhead.common.admin.LockheadAdminContext;
import org.keycloak.lockhead.common.admin.LockheadAdminResourceProviderFactory;
import org.keycloak.models.KeycloakSession;
import org.keycloak.models.KeycloakSessionFactory;
import org.keycloak.models.utils.PostMigrationEvent;
import org.keycloak.services.scheduled.ClusterAwareScheduledTaskRunner;
import org.keycloak.timer.TimerProvider;

import org.jboss.logging.Logger;

/**
 * Mounts {@link ClientsResource} at {@code /admin/realms/{realm}/lockhead-clients} and schedules
 * {@link BackChannelLogoutProbe} every 15 minutes once the database is migrated.
 * <p>
 * SPI option {@code --spi-admin-realm-restapi-extension--lockhead-clients--probe-interval} sets the probe interval in
 * seconds (default 900); 0 turns the scheduled probe off.
 */
public class ClientsAdminResourceProviderFactory extends LockheadAdminResourceProviderFactory {

    public static final String ID = "lockhead-clients";
    public static final long DEFAULT_INTERVAL_SECONDS = BackChannelLogoutProbe.DEFAULT_INTERVAL_SECONDS;

    private static final Logger LOG = Logger.getLogger(ClientsAdminResourceProviderFactory.class);

    private long intervalMillis = DEFAULT_INTERVAL_SECONDS * 1000;

    @Override
    public String getId() {
        return ID;
    }

    @Override
    protected Object createResource(LockheadAdminContext context) {
        return new ClientsResource(context);
    }

    @Override
    public void init(Config.Scope config) {
        intervalMillis = config.getLong("probe-interval", DEFAULT_INTERVAL_SECONDS) * 1000;
    }

    @Override
    public void postInit(KeycloakSessionFactory factory) {
        if (intervalMillis <= 0) {
            LOG.info("Lockhead back-channel logout probe is off");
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
                BackChannelLogoutProbe probe = new BackChannelLogoutProbe();
                timer.schedule(new ClusterAwareScheduledTaskRunner(factory, probe, intervalMillis), intervalMillis);
                LOG.debugf("Scheduled %s every %d ms", probe.getTaskName(), intervalMillis);
            }
        }
    }
}
