package org.keycloak.lockhead.events.jpa;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/**
 * One row of {@code LOCKHEAD_AUTH_EVENT}: a user or admin event with geo enrichment and risk (data-model.md).
 * Created by {@code META-INF/lockhead-events-changelog.xml}.
 */
@Entity
@Table(name = "LOCKHEAD_AUTH_EVENT")
public class AuthEventEntity {

    public static final String CATEGORY_USER = "USER";
    public static final String CATEGORY_ADMIN = "ADMIN";
    public static final String RESULT_SUCCESS = "SUCCESS";
    public static final String RESULT_FAILURE = "FAILURE";
    public static final String RISK_NONE = "none";

    @Id
    @Column(name = "ID", length = 36)
    private String id;

    @Column(name = "REALM_ID", length = 36, nullable = false)
    private String realmId;

    @Column(name = "EVENT_TIME", nullable = false)
    private long time;

    @Column(name = "CATEGORY", length = 16, nullable = false)
    private String category;

    @Column(name = "TYPE", length = 64, nullable = false)
    private String type;

    @Column(name = "USER_ID")
    private String userId;

    @Column(name = "CLIENT_ID")
    private String clientId;

    @Column(name = "SESSION_ID")
    private String sessionId;

    @Column(name = "IP_ADDRESS")
    private String ipAddress;

    @Column(name = "GEO_COUNTRY", length = 2)
    private String geoCountry;

    @Column(name = "GEO_CITY")
    private String geoCity;

    @Column(name = "USER_AGENT", length = 512)
    private String userAgent;

    @Column(name = "DEVICE_FINGERPRINT", length = 64)
    private String deviceFingerprint;

    @Column(name = "RESULT", length = 16, nullable = false)
    private String result;

    @Column(name = "ERROR")
    private String error;

    @Column(name = "DETAILS_JSON")
    private String detailsJson;

    @Column(name = "RISK", length = 16, nullable = false)
    private String risk = RISK_NONE;

    public String getId() {
        return id;
    }

    public void setId(String id) {
        this.id = id;
    }

    public String getRealmId() {
        return realmId;
    }

    public void setRealmId(String realmId) {
        this.realmId = realmId;
    }

    public long getTime() {
        return time;
    }

    public void setTime(long time) {
        this.time = time;
    }

    public String getCategory() {
        return category;
    }

    public void setCategory(String category) {
        this.category = category;
    }

    public String getType() {
        return type;
    }

    public void setType(String type) {
        this.type = type;
    }

    public String getUserId() {
        return userId;
    }

    public void setUserId(String userId) {
        this.userId = userId;
    }

    public String getClientId() {
        return clientId;
    }

    public void setClientId(String clientId) {
        this.clientId = clientId;
    }

    public String getSessionId() {
        return sessionId;
    }

    public void setSessionId(String sessionId) {
        this.sessionId = sessionId;
    }

    public String getIpAddress() {
        return ipAddress;
    }

    public void setIpAddress(String ipAddress) {
        this.ipAddress = ipAddress;
    }

    public String getGeoCountry() {
        return geoCountry;
    }

    public void setGeoCountry(String geoCountry) {
        this.geoCountry = geoCountry;
    }

    public String getGeoCity() {
        return geoCity;
    }

    public void setGeoCity(String geoCity) {
        this.geoCity = geoCity;
    }

    public String getUserAgent() {
        return userAgent;
    }

    public void setUserAgent(String userAgent) {
        this.userAgent = userAgent;
    }

    public String getDeviceFingerprint() {
        return deviceFingerprint;
    }

    public void setDeviceFingerprint(String deviceFingerprint) {
        this.deviceFingerprint = deviceFingerprint;
    }

    public String getResult() {
        return result;
    }

    public void setResult(String result) {
        this.result = result;
    }

    public String getError() {
        return error;
    }

    public void setError(String error) {
        this.error = error;
    }

    public String getDetailsJson() {
        return detailsJson;
    }

    public void setDetailsJson(String detailsJson) {
        this.detailsJson = detailsJson;
    }

    public String getRisk() {
        return risk;
    }

    public void setRisk(String risk) {
        this.risk = risk;
    }
}
