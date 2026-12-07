package org.keycloak.lockhead.events;

import java.io.IOException;
import java.util.List;
import java.util.concurrent.Executor;

import org.keycloak.Config;
import org.keycloak.connections.jpa.JpaConnectionProvider;
import org.keycloak.events.EventListenerProvider;
import org.keycloak.events.EventListenerProviderFactory;
import org.keycloak.executors.ExecutorsProvider;
import org.keycloak.lockhead.events.jpa.AuthEventEntity;
import org.keycloak.models.KeycloakSession;
import org.keycloak.models.KeycloakSessionFactory;
import org.keycloak.models.utils.KeycloakModelUtils;
import org.keycloak.provider.ProviderConfigProperty;
import org.keycloak.provider.ProviderConfigurationBuilder;

/**
 * Event listener {@code lockhead-events} (FR-SSO-12.01). Enabled per realm through the realm's event listeners
 * ({@code lockhead/realm-config/base/00-realm.yaml}).
 * <p>
 * Options, for example {@code --spi-events-listener--lockhead-events--geoip-database=/opt/geoip/GeoLite2-City.mmdb}:
 * <ul>
 * <li>{@code geoip-database}: path of a MaxMind DB City file; without it events have no location.</li>
 * <li>{@code device-cookie}: cookie whose value goes into the device fingerprint, default {@value #DEFAULT_DEVICE_COOKIE}.</li>
 * <li>{@code max-pending}: writes allowed to wait before new events are dropped, default {@value #DEFAULT_MAX_PENDING}.</li>
 * </ul>
 */
public class LockheadEventsListenerProviderFactory implements EventListenerProviderFactory {

    public static final String ID = "lockhead-events";
    public static final String EXECUTOR = "lockhead-events";
    public static final String DEFAULT_DEVICE_COOKIE = "LOCKHEAD_DEVICE";
    public static final int DEFAULT_MAX_PENDING = 10000;

    private GeoIpLookup geoIp = GeoIpLookup.disabled();
    private AuthEventMapper mapper = new AuthEventMapper(geoIp);
    private String deviceCookie = DEFAULT_DEVICE_COOKIE;
    private int maxPending = DEFAULT_MAX_PENDING;
    private volatile Executor executor;
    private EventRecorder recorder;

    @Override
    public EventListenerProvider create(KeycloakSession session) {
        return new LockheadEventsListenerProvider(session, mapper, recorder, deviceCookie);
    }

    @Override
    public void init(Config.Scope config) {
        geoIp = GeoIpLookup.open(config.get("geoip-database"));
        mapper = new AuthEventMapper(geoIp);
        deviceCookie = config.get("device-cookie", DEFAULT_DEVICE_COOKIE);
        maxPending = config.getInt("max-pending", DEFAULT_MAX_PENDING);
    }

    @Override
    public void postInit(KeycloakSessionFactory factory) {
        recorder = new EventRecorder(() -> executor(factory), entity -> write(factory, entity), maxPending);
    }

    private Executor executor(KeycloakSessionFactory factory) {
        Executor current = executor;
        if (current == null) {
            synchronized (this) {
                if (executor == null) {
                    executor = KeycloakModelUtils.runJobInTransactionWithResult(factory,
                            session -> session.getProvider(ExecutorsProvider.class).getExecutor(EXECUTOR));
                }
                current = executor;
            }
        }
        return current;
    }

    private static void write(KeycloakSessionFactory factory, AuthEventEntity entity) {
        KeycloakModelUtils.runJobInTransaction(factory,
                session -> session.getProvider(JpaConnectionProvider.class).getEntityManager().persist(entity));
    }

    @Override
    public List<ProviderConfigProperty> getConfigMetadata() {
        return ProviderConfigurationBuilder.create()
                .property().name("geoip-database").type("string")
                .helpText("Path of a MaxMind DB (GeoLite2 City compatible) file used to add country and city to events.")
                .add()
                .property().name("device-cookie").type("string")
                .helpText("Cookie whose value is hashed with the user agent into the device fingerprint.")
                .defaultValue(DEFAULT_DEVICE_COOKIE)
                .add()
                .property().name("max-pending").type("int")
                .helpText("Event writes allowed to wait; further events are dropped with a warning.")
                .defaultValue(DEFAULT_MAX_PENDING)
                .add()
                .build();
    }

    @Override
    public void close() {
        try {
            geoIp.close();
        } catch (IOException e) {
            // closing a read-only file
        }
    }

    @Override
    public String getId() {
        return ID;
    }
}
