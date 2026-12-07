package org.keycloak.lockhead.events.admin;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * CSV for the event export: RFC 4180 quoting, and cells starting with {@code = + - @} or a control character are
 * prefixed with {@code '} so spreadsheets do not run them as formulas.
 */
final class EventsCsv {

    static final String HEADER = "id,time,category,type,result,error,user_id,client_id,session_id,ip_address,"
            + "geo_country,geo_city,user_agent,device_fingerprint,risk,details";

    private EventsCsv() {
    }

    static String write(List<AuthEventRepresentation> events) {
        StringBuilder csv = new StringBuilder(HEADER).append("\r\n");
        for (AuthEventRepresentation e : events) {
            csv.append(String.join(",", cell(e.id()), cell(Instant.ofEpochMilli(e.time()).toString()),
                    cell(e.category()), cell(e.type()), cell(e.result()), cell(e.error()), cell(e.userId()),
                    cell(e.clientId()), cell(e.sessionId()), cell(e.ipAddress()), cell(e.geoCountry()),
                    cell(e.geoCity()), cell(e.userAgent()), cell(e.deviceFingerprint()), cell(e.risk()),
                    cell(details(e.details())))).append("\r\n");
        }
        return csv.toString();
    }

    private static String details(Map<String, String> details) {
        return details == null ? "" : details.entrySet().stream()
                .map(d -> d.getKey() + "=" + d.getValue())
                .collect(Collectors.joining("; "));
    }

    static String cell(String value) {
        if (value == null || value.isEmpty()) {
            return "";
        }
        String v = value;
        char c = v.charAt(0);
        if (c == '=' || c == '+' || c == '-' || c == '@' || c == '\t' || c == '\r') {
            v = "'" + v;
        }
        return "\"" + v.replace("\"", "\"\"") + "\"";
    }
}
