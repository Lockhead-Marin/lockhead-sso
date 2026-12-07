package org.keycloak.lockhead.events;

import java.io.Closeable;
import java.io.File;
import java.io.IOException;
import java.net.InetAddress;
import java.util.Map;

import com.maxmind.db.CHMCache;
import com.maxmind.db.Reader;
import org.jboss.logging.Logger;

/**
 * Country and city of an IP address from a local MaxMind DB file (GeoLite2 City or a compatible database),
 * configured by path. Download, licence and updates of the file are an ops task (ops.md).
 * Without a file, or for private and unknown addresses, every lookup returns {@link Location#UNKNOWN}.
 */
public class GeoIpLookup implements Closeable {

    private static final Logger LOG = Logger.getLogger(GeoIpLookup.class);

    /** Country ISO code and English city name; either may be null. */
    public record Location(String country, String city) {
        public static final Location UNKNOWN = new Location(null, null);
    }

    private final Reader reader;

    private GeoIpLookup(Reader reader) {
        this.reader = reader;
    }

    /** A lookup that knows nothing. */
    public static GeoIpLookup disabled() {
        return new GeoIpLookup(null);
    }

    /** Opens the database at the path, or returns {@link #disabled()} with a warning if it is missing or unreadable. */
    public static GeoIpLookup open(String path) {
        if (path == null || path.isBlank()) {
            return disabled();
        }
        try {
            return new GeoIpLookup(new Reader(new File(path), new CHMCache()));
        } catch (IOException | RuntimeException e) {
            LOG.warnf(e, "GeoIP database %s cannot be read; events are stored without location", path);
            return disabled();
        }
    }

    public boolean isEnabled() {
        return reader != null;
    }

    /** Never throws. */
    public Location lookup(String ipAddress) {
        if (reader == null || ipAddress == null || ipAddress.isBlank() || !looksLikeIp(ipAddress)) {
            return Location.UNKNOWN;
        }
        try {
            InetAddress address = InetAddress.getByName(ipAddress);
            if (address.isLoopbackAddress() || address.isSiteLocalAddress() || address.isLinkLocalAddress()
                    || address.isAnyLocalAddress()) {
                return Location.UNKNOWN;
            }
            @SuppressWarnings("unchecked")
            Map<String, Object> record = reader.get(address, Map.class);
            if (record == null) {
                return Location.UNKNOWN;
            }
            return new Location(string(record, "country", "iso_code"), string(record, "city", "names", "en"));
        } catch (IOException | RuntimeException e) {
            LOG.debugf(e, "GeoIP lookup failed for %s", ipAddress);
            return Location.UNKNOWN;
        }
    }

    /** Only literal addresses: never let a lookup trigger DNS. */
    private static boolean looksLikeIp(String value) {
        return value.chars().allMatch(c -> Character.digit(c, 16) >= 0 || c == '.' || c == ':');
    }

    private static String string(Map<String, Object> map, String... path) {
        Object current = map;
        for (String key : path) {
            if (!(current instanceof Map<?, ?> m)) {
                return null;
            }
            current = m.get(key);
        }
        return current instanceof String s ? s : null;
    }

    @Override
    public void close() throws IOException {
        if (reader != null) {
            reader.close();
        }
    }
}
