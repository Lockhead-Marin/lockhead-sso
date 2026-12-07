package org.keycloak.lockhead.events.jpa;

import java.util.List;

import org.keycloak.Config;
import org.keycloak.connections.jpa.entityprovider.JpaEntityProvider;
import org.keycloak.connections.jpa.entityprovider.JpaEntityProviderFactory;
import org.keycloak.models.KeycloakSession;
import org.keycloak.models.KeycloakSessionFactory;

/**
 * Registers {@link AuthEventEntity} and runs this module's Liquibase changelog.
 * <p>
 * The id is {@code lh-events}, not {@code lockhead-events}: Keycloak keeps only the first ten characters of the
 * id for the changelog table name ({@code DATABASECHANGELOG_LH_EVENTS}), so every {@code lockhead-*} id would
 * share one table.
 */
public class LockheadEventsJpaEntityProviderFactory implements JpaEntityProviderFactory, JpaEntityProvider {

    public static final String ID = "lh-events";
    public static final String CHANGELOG = "META-INF/lockhead-events-changelog.xml";

    @Override
    public JpaEntityProvider create(KeycloakSession session) {
        return this;
    }

    @Override
    public String getId() {
        return ID;
    }

    @Override
    @SuppressWarnings("removal")
    public List<Class<?>> getEntities() {
        return List.of(AuthEventEntity.class);
    }

    @Override
    public String getChangelogLocation() {
        return CHANGELOG;
    }

    @Override
    public String getFactoryId() {
        return ID;
    }

    @Override
    public void init(Config.Scope config) {
    }

    @Override
    public void postInit(KeycloakSessionFactory factory) {
    }

    @Override
    public void close() {
    }
}
