package org.keycloak.lockhead.clients;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;

import org.keycloak.Config;
import org.keycloak.models.ClientModel;
import org.keycloak.models.KeycloakSession;
import org.keycloak.models.RealmModel;
import org.keycloak.timer.ScheduledTask;

import org.jboss.logging.Logger;

/**
 * Scheduled and on-demand health probe for registered back-channel logout URLs (FR-SSO-08.07, MH-34).
 * <p>
 * Runs every 15 minutes via the cluster-aware scheduler and stores the last HTTP status code
 * ({@code lockhead.backchannel.last_status}), the number of failed probes in the rolling 24-hour
 * window ({@code lockhead.backchannel.error_count}), and probe timestamps on each client.
 */
public class BackChannelLogoutProbe implements ScheduledTask {

    public static final String TASK_NAME = "lockhead-backchannel-probe";
    public static final long DEFAULT_INTERVAL_SECONDS = 900;
    /** Rolling window over which probe failures are counted for MH-34. */
    public static final Duration ERROR_WINDOW = Duration.ofHours(24);
    private static final Duration TIMEOUT = Duration.ofSeconds(5);
    private static final Logger LOG = Logger.getLogger(BackChannelLogoutProbe.class);

    /** Executes an HTTP health check against a back-channel logout URI and returns the HTTP status code. */
    @FunctionalInterface
    public interface UrlProber {
        int probe(URI uri) throws Exception;
    }

    public record ClientProbeResult(String clientId, String url, int statusCode, boolean healthy, int errorCount,
            String checkedAt) {
    }

    public record ProbeSummary(int checked, int healthy, int failed, List<ClientProbeResult> results) {
    }

    private final Clock clock;
    private final UrlProber prober;

    public BackChannelLogoutProbe() {
        this(Clock.systemUTC(), BackChannelLogoutProbe::defaultHttpProbe);
    }

    public BackChannelLogoutProbe(Clock clock, UrlProber prober) {
        this.clock = clock;
        this.prober = prober;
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
                    session.getContext().setRealm(realm);
                    ProbeSummary summary = run(realm);
                    if (summary.checked() > 0) {
                        LOG.debugf("Back-channel probe in realm %s: checked=%d healthy=%d failed=%d",
                                realm.getName(), summary.checked(), summary.healthy(), summary.failed());
                    }
                });
    }

    public ProbeSummary run(RealmModel realm) {
        List<ClientProbeResult> results = new ArrayList<>();
        int healthyCount = 0;
        int failedCount = 0;
        List<ClientModel> clients = realm.getClientsStream()
                .filter(c -> !ClientAttributes.SYSTEM_CLIENTS.contains(c.getClientId()))
                .toList();
        for (ClientModel client : clients) {
            String url = client.getAttribute(ClientAttributes.BACKCHANNEL_LOGOUT_URL);
            if (url == null || url.isBlank()) {
                continue;
            }
            ClientProbeResult result = probeClient(client);
            results.add(result);
            if (result.healthy()) {
                healthyCount++;
            } else {
                failedCount++;
            }
        }
        return new ProbeSummary(results.size(), healthyCount, failedCount, List.copyOf(results));
    }

    public ClientProbeResult probeClient(ClientModel client) {
        String url = client.getAttribute(ClientAttributes.BACKCHANNEL_LOGOUT_URL);
        Instant now = clock.instant();
        String nowStr = now.toString();
        int status;
        try {
            status = prober.probe(URI.create(url.strip()));
        } catch (Exception e) {
            status = 0;
        }
        boolean healthy = isHealthyStatus(status);
        List<Instant> errorTimes = errorTimes(client, now);
        if (!healthy) {
            errorTimes.add(now);
            client.setAttribute(ClientAttributes.BACKCHANNEL_LAST_ERROR_AT, nowStr);
        }
        client.setAttribute(ClientAttributes.BACKCHANNEL_ERROR_TIMES, joinTimes(errorTimes));
        client.setAttribute(ClientAttributes.BACKCHANNEL_LAST_STATUS, String.valueOf(status));
        client.setAttribute(ClientAttributes.BACKCHANNEL_ERROR_COUNT, String.valueOf(errorTimes.size()));
        client.setAttribute(ClientAttributes.BACKCHANNEL_LAST_CHECKED_AT, nowStr);
        return new ClientProbeResult(client.getClientId(), url.strip(), status, healthy, errorTimes.size(), nowStr);
    }

    public static boolean isHealthyStatus(int statusCode) {
        return statusCode >= 200 && statusCode < 400;
    }

    public static int parseErrorCount(String raw) {
        if (raw == null || raw.isBlank()) {
            return 0;
        }
        try {
            return Math.max(0, Integer.parseInt(raw.strip()));
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    /** Failed probe timestamps inside the rolling {@link #ERROR_WINDOW}; malformed entries are ignored. */
    public static List<Instant> errorTimes(ClientModel client, Instant now) {
        String raw = client == null ? null : client.getAttribute(ClientAttributes.BACKCHANNEL_ERROR_TIMES);
        if (raw == null || raw.isBlank()) {
            return new ArrayList<>();
        }
        Instant windowStart = now.minus(ERROR_WINDOW);
        List<Instant> times = new ArrayList<>();
        for (String part : raw.split(",")) {
            try {
                Instant time = Instant.parse(part.strip());
                if (!time.isBefore(windowStart) && !time.isAfter(now)) {
                    times.add(time);
                }
            } catch (DateTimeParseException ignored) {
            }
        }
        return times;
    }

    /** Number of failed probes inside the rolling 24-hour window recorded on the client. */
    public static int errorCount24h(ClientModel client, Instant now) {
        return errorTimes(client, now).size();
    }

    private static String joinTimes(List<Instant> times) {
        StringBuilder joined = new StringBuilder();
        for (Instant time : times) {
            if (joined.length() > 0) {
                joined.append(',');
            }
            joined.append(time.toString());
        }
        return joined.toString();
    }

    static int defaultHttpProbe(URI uri) throws Exception {
        HttpClient httpClient = HttpClient.newBuilder()
                .connectTimeout(TIMEOUT)
                .followRedirects(HttpClient.Redirect.NEVER)
                .build();
        HttpRequest request = HttpRequest.newBuilder(uri)
                .timeout(TIMEOUT)
                .method("HEAD", HttpRequest.BodyPublishers.noBody())
                .build();
        HttpResponse<Void> response = httpClient.send(request, HttpResponse.BodyHandlers.discarding());
        return response.statusCode();
    }
}
