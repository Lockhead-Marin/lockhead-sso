package org.keycloak.lockhead.events;

import java.util.Map;

import jakarta.ws.rs.core.Cookie;
import jakarta.ws.rs.core.HttpHeaders;

import org.keycloak.events.Event;
import org.keycloak.events.EventListenerProvider;
import org.keycloak.events.admin.AdminEvent;
import org.keycloak.http.HttpRequest;
import org.keycloak.lockhead.events.jpa.AuthEventEntity;
import org.keycloak.models.AbstractKeycloakTransaction;
import org.keycloak.models.KeycloakSession;

import org.jboss.logging.Logger;

/**
 * Event listener {@code lockhead-events}: maps each user and admin event to a {@code LOCKHEAD_AUTH_EVENT} row
 * while the request is still available (user agent, device cookie), and queues the write once the transaction
 * that produced the event has committed. Nothing here throws into the caller.
 */
public class LockheadEventsListenerProvider implements EventListenerProvider {

    private static final Logger LOG = Logger.getLogger(LockheadEventsListenerProvider.class);

    private final KeycloakSession session;
    private final AuthEventMapper mapper;
    private final EventRecorder recorder;
    private final String deviceCookieName;

    public LockheadEventsListenerProvider(KeycloakSession session, AuthEventMapper mapper, EventRecorder recorder,
            String deviceCookieName) {
        this.session = session;
        this.mapper = mapper;
        this.recorder = recorder;
        this.deviceCookieName = deviceCookieName;
    }

    @Override
    public void onEvent(Event event) {
        try {
            afterCommit(mapper.fromUserEvent(event, requestInfo()));
        } catch (Throwable t) {
            LOG.errorf(t, "Failed to record Lockhead event %s", event.getType());
        }
    }

    @Override
    public void onEvent(AdminEvent event, boolean includeRepresentation) {
        try {
            afterCommit(mapper.fromAdminEvent(event, requestInfo()));
        } catch (Throwable t) {
            LOG.errorf(t, "Failed to record Lockhead admin event %s", event.getOperationType());
        }
    }

    /**
     * Error events arrive in their own, always committed transaction (EventBuilder stores them immediately);
     * success events arrive in the request transaction and are dropped if it rolls back, like Keycloak's store.
     */
    private void afterCommit(AuthEventEntity entity) {
        session.getTransactionManager().enlistAfterCompletion(new AbstractKeycloakTransaction() {
            @Override
            protected void commitImpl() {
                recorder.submit(entity);
            }

            @Override
            protected void rollbackImpl() {
            }
        });
    }

    private AuthEventMapper.RequestInfo requestInfo() {
        try {
            HttpRequest request = session.getContext().getHttpRequest();
            HttpHeaders headers = request == null ? null : request.getHttpHeaders();
            if (headers == null) {
                return AuthEventMapper.RequestInfo.NONE;
            }
            Map<String, Cookie> cookies = headers.getCookies();
            Cookie device = cookies == null || deviceCookieName == null ? null : cookies.get(deviceCookieName);
            return new AuthEventMapper.RequestInfo(headers.getHeaderString(HttpHeaders.USER_AGENT),
                    device == null ? null : device.getValue());
        } catch (RuntimeException e) {
            // No HTTP request in this context, for example a background job.
            return AuthEventMapper.RequestInfo.NONE;
        }
    }

    @Override
    public void close() {
    }
}
