package org.keycloak.lockhead.clients;

import java.util.List;

/**
 * Payload for validating, registering, or updating a Lockhead connected application (MH-27, MH-28, MH-34).
 */
public class ClientRegistrationRequest {

    /** Optional wizard step (1 = general metadata, 2 = URIs/flows/scopes, null = full validation). */
    public Integer step;
    public String clientId;
    public String name;
    public String description;
    /** Protocol: {@code openid-connect} (default) or {@code saml}. */
    public String protocol;
    /** Connected app type: {@code server_web}, {@code spa_mobile}, {@code third_party}, or {@code saml}. */
    public String appType;
    public Boolean publicClient;
    /** Environment: {@code development}, {@code uat}, or {@code production}. */
    public String environment;
    public String homeUrl;
    public String rootUrl;
    public String baseUrl;
    public String ownerBusiness;
    public String ownerTech;
    /** Minimum ACR: {@code lockhead-aal1}, {@code lockhead-aal2}, {@code lockhead-phr} (or {@code lockhead-pwd}, {@code lockhead-mfa}). */
    public String minAcr;
    public List<String> redirectUris;
    public List<String> postLogoutRedirectUris;
    public List<String> webOrigins;
    public String backchannelLogoutUrl;
    public List<String> scopes;
    /** Confidential client authenticator: {@code private_key_jwt} (default) or {@code client-secret}. */
    public String clientAuthenticatorType;
    public Boolean standardFlowEnabled;
    public Boolean implicitFlowEnabled;
    public Boolean directAccessGrantsEnabled;
    public String pkceCodeChallengeMethod;
    public Integer accessTokenLifespan;
    /** SAML metadata XML and signature/certificate settings for SAML client registration (FR-SSO-08.06). */
    public String samlMetadataXml;
    public Boolean samlSignatureRequired;
    public String samlSigningCertificate;
    /** Optional justification or change ticket for production client changes. */
    public String reason;
    /** Optional distinct approver identifier if already approved via LH-009. */
    public String approvedBy;

    public String effectiveHomeUrl() {
        if (homeUrl != null && !homeUrl.isBlank()) {
            return homeUrl.strip();
        }
        if (rootUrl != null && !rootUrl.isBlank()) {
            return rootUrl.strip();
        }
        if (baseUrl != null && !baseUrl.isBlank()) {
            return baseUrl.strip();
        }
        return null;
    }

    public String effectiveHomeUrlField() {
        if (homeUrl != null && !homeUrl.isBlank()) {
            return "homeUrl";
        }
        if (rootUrl != null && !rootUrl.isBlank()) {
            return "rootUrl";
        }
        if (baseUrl != null && !baseUrl.isBlank()) {
            return "baseUrl";
        }
        return "homeUrl";
    }

    public boolean isSaml() {
        return "saml".equalsIgnoreCase(protocol) || "saml".equalsIgnoreCase(appType)
                || (samlMetadataXml != null && !samlMetadataXml.isBlank());
    }

    public boolean isConfidentialWeb() {
        if (isSaml()) {
            return false;
        }
        if (Boolean.TRUE.equals(publicClient) || "spa_mobile".equalsIgnoreCase(appType)
                || "public".equalsIgnoreCase(appType)) {
            return false;
        }
        return !Boolean.FALSE.equals(standardFlowEnabled);
    }
}
