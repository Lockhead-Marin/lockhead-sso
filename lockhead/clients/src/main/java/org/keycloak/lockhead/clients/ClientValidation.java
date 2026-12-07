package org.keycloak.lockhead.clients;

import java.io.ByteArrayInputStream;
import java.io.StringReader;
import java.net.URI;
import java.net.URISyntaxException;
import java.nio.charset.StandardCharsets;
import java.security.cert.CertificateException;
import java.security.cert.CertificateExpiredException;
import java.security.cert.CertificateFactory;
import java.security.cert.CertificateNotYetValidException;
import java.security.cert.X509Certificate;
import java.time.Clock;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Base64;
import java.util.Collections;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Pattern;
import javax.xml.XMLConstants;
import javax.xml.parsers.DocumentBuilderFactory;

import org.keycloak.models.ClientModel;
import org.keycloak.models.KeycloakSession;
import org.keycloak.models.RealmModel;
import org.keycloak.models.UserModel;

import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.NodeList;
import org.xml.sax.InputSource;

/**
 * Strict Lockhead client validation rules (FR-SSO-08.02, 08.03, 08.04, 08.06, TC-SSO-16):
 * <ul>
 * <li>exact HTTPS redirect URIs, rejecting wildcards ({@code *}), fragments ({@code #}), and raw IP literals;</li>
 * <li>{@code http://localhost} and {@code http://127.0.0.1} allowed only when {@code environment=development};</li>
 * <li>{@code uat} clients may not use production URIs (realm production domains or existing production client URIs);</li>
 * <li>home URL ({@code homeUrl}/{@code rootUrl}/{@code baseUrl}) must belong to {@code lockhead.allowed.domains} when set;</li>
 * <li>HTTPS {@code backchannel.logout.url} required for confidential web clients ({@code https://localhost}
 * allowed only in {@code development});</li>
 * <li>SAML metadata/registration requires signature verification enabled and a valid, non-expired X.509 certificate.</li>
 * </ul>
 */
public final class ClientValidation {

    private static final Pattern CLIENT_ID_PATTERN = Pattern.compile("^[a-z0-9][a-z0-9-]{1,38}[a-z0-9]$");
    private static final Pattern IPV4_PATTERN = Pattern.compile("^\\d{1,3}(\\.\\d{1,3}){3}$");
    private static final String SAML_NS = "urn:oasis:names:tc:SAML:2.0:metadata";
    private static final String XMLDSIG_NS = "http://www.w3.org/2000/09/xmldsig#";

    public record ValidationResult(boolean valid, Map<String, String> errors) {
        public void throwIfInvalid() {
            if (!valid) {
                throw ClientProblem.invalid(errors);
            }
        }
    }

    public record ParsedSamlMetadata(String entityId, List<String> acsUrls, boolean signatureRequired,
            String signingCertificate) {
    }

    private final KeycloakSession session;
    private final RealmModel realm;
    private final Clock clock;

    public ClientValidation(KeycloakSession session, RealmModel realm, Clock clock) {
        this.session = session;
        this.realm = realm;
        this.clock = clock;
    }

    public ValidationResult validateForCreate(ClientRegistrationRequest request) {
        return validate(request, null);
    }

    public ValidationResult validateForUpdate(ClientRegistrationRequest request, ClientModel existingClient) {
        return validate(request, existingClient);
    }

    public ValidationResult validate(ClientRegistrationRequest request, ClientModel existingClient) {
        if (request == null) {
            return new ValidationResult(false, Map.of("request", "Request body is required"));
        }
        Map<String, String> errors = new LinkedHashMap<>();
        Integer step = request.step;
        boolean checkStep1 = step == null || step == 1;
        boolean checkStep2 = step == null || step == 2;

        ParsedSamlMetadata parsedSaml = null;
        if (request.samlMetadataXml != null && !request.samlMetadataXml.isBlank()) {
            try {
                parsedSaml = parseSamlMetadata(request.samlMetadataXml);
                if ((request.clientId == null || request.clientId.isBlank()) && parsedSaml.entityId() != null) {
                    request.clientId = sanitizeClientId(parsedSaml.entityId());
                }
            } catch (IllegalArgumentException e) {
                errors.put("samlMetadataXml", e.getMessage());
            }
        }

        ClientEnvironment env = ClientEnvironment.parse(request.environment).orElse(null);
        if (checkStep1) {
            validateGeneral(request, existingClient, env, errors);
        }
        if (checkStep2) {
            if (env == null && existingClient != null) {
                env = ClientEnvironment.parse(existingClient.getAttribute(ClientAttributes.ENVIRONMENT)).orElse(null);
            }
            if (request.isSaml()) {
                validateSaml(request, parsedSaml, env == null ? ClientEnvironment.PRODUCTION : env, existingClient, errors);
            } else {
                validateOidcSettings(request, env == null ? ClientEnvironment.PRODUCTION : env, existingClient, errors);
            }
        }

        return new ValidationResult(errors.isEmpty(), Collections.unmodifiableMap(errors));
    }

    private void validateGeneral(ClientRegistrationRequest request, ClientModel existingClient,
            ClientEnvironment env, Map<String, String> errors) {
        if (existingClient == null) {
            if (request.clientId == null || request.clientId.isBlank()) {
                errors.put("clientId", "clientId is required");
            } else {
                String cid = request.clientId.strip();
                if (!CLIENT_ID_PATTERN.matcher(cid).matches()) {
                    errors.put("clientId",
                            "clientId must be 3-40 characters of lowercase letters, digits, or hyphens");
                }
            }
        } else if (request.clientId != null && !request.clientId.isBlank()
                && !request.clientId.strip().equals(existingClient.getClientId())) {
            errors.put("clientId", "clientId is immutable and cannot be changed");
        }

        if (request.name == null || request.name.isBlank()) {
            errors.put("name", "Display name is required");
        } else {
            int len = request.name.strip().length();
            if (len < 3 || len > 60) {
                errors.put("name", "Display name must be between 3 and 60 characters");
            }
        }

        if (request.description != null && request.description.length() > 500) {
            errors.put("description", "Description must not exceed 500 characters");
        }

        if (env == null) {
            errors.put(ClientAttributes.ENVIRONMENT,
                    "environment must be one of: development, uat, production");
        }

        validateOwner(request.ownerBusiness, ClientAttributes.OWNER_BUSINESS, errors);
        validateOwner(request.ownerTech, ClientAttributes.OWNER_TECH, errors);

        if (request.minAcr != null) {
            String acr = request.minAcr.strip();
            if (acr.isEmpty() || !ClientAttributes.ALLOWED_MIN_ACR.contains(acr)) {
                errors.put(ClientAttributes.MIN_ACR,
                        "min_acr must be one of: " + String.join(", ", ClientAttributes.ALLOWED_MIN_ACR));
            }
        }

        String homeUrl = request.effectiveHomeUrl();
        if (homeUrl != null) {
            String field = request.effectiveHomeUrlField();
            Optional<String> homeError = validateHomeUrl(homeUrl, env == null ? ClientEnvironment.PRODUCTION : env);
            homeError.ifPresent(msg -> errors.put(field, msg));
        }
    }

    private void validateOwner(String ownerValue, String fieldName, Map<String, String> errors) {
        if (ownerValue == null || ownerValue.isBlank()) {
            errors.put(fieldName, fieldName + " is required");
            return;
        }
        String owner = ownerValue.strip();
        if (session != null && realm != null) {
            try {
                if (session.users() != null) {
                    UserModel user = session.users().getUserByUsername(realm, owner);
                    if (user != null && !user.isEnabled()) {
                        errors.put(fieldName, fieldName + " must refer to an active user");
                    }
                }
            } catch (UnsupportedOperationException ignored) {
                // Fakes that do not stub user lookup skip active-user check
            }
        }
    }

    public Optional<String> validateHomeUrl(String homeUrl, ClientEnvironment env) {
        Optional<URI> parsed = parseStrictUri(homeUrl, "Home URL");
        if (parsed.isEmpty()) {
            return Optional.of("Home URL is not a valid absolute URI");
        }
        Optional<String> uriCheck = checkSchemeAndHost(homeUrl, parsed.get(), env, false);
        if (uriCheck.isPresent()) {
            return uriCheck;
        }
        URI uri = parsed.get();
        String host = uri.getHost().toLowerCase(Locale.ROOT);
        Set<String> allowedDomains = configuredDomains(ClientAttributes.REALM_ALLOWED_DOMAINS);
        if (!allowedDomains.isEmpty()) {
            boolean isDevLoopback = env == ClientEnvironment.DEVELOPMENT
                    && ("localhost".equals(host) || "127.0.0.1".equals(host));
            if (!isDevLoopback && !matchesAnyDomain(host, allowedDomains)) {
                return Optional.of("Home URL host '" + host + "' is not in the realm's allowed domains: "
                        + String.join(", ", allowedDomains));
            }
        }
        return Optional.empty();
    }

    private void validateOidcSettings(ClientRegistrationRequest request, ClientEnvironment env,
            ClientModel existingClient, Map<String, String> errors) {
        if (request.redirectUris == null || request.redirectUris.isEmpty()) {
            errors.put("redirectUris", "At least one redirect URI is required");
        } else {
            for (String uri : request.redirectUris) {
                Optional<String> err = validateRedirectUri(uri, env, existingClient);
                if (err.isPresent()) {
                    errors.put("redirectUris", err.get());
                    break;
                }
            }
        }

        if (request.postLogoutRedirectUris != null) {
            for (String uri : request.postLogoutRedirectUris) {
                if (uri == null || uri.isBlank()) {
                    continue;
                }
                Optional<String> err = validateRedirectUri(uri, env, existingClient);
                if (err.isPresent()) {
                    errors.put("postLogoutRedirectUris", err.get());
                    break;
                }
            }
        }

        String backchannelUrl = request.backchannelLogoutUrl == null ? null : request.backchannelLogoutUrl.strip();
        if (request.isConfidentialWeb() && (backchannelUrl == null || backchannelUrl.isEmpty())) {
            errors.put("backchannelLogoutUrl",
                    "Back-channel logout URL (HTTPS) is required for confidential web clients");
        } else if (backchannelUrl != null && !backchannelUrl.isEmpty()) {
            Optional<String> err = validateBackchannelLogoutUrl(backchannelUrl, env);
            err.ifPresent(msg -> errors.put("backchannelLogoutUrl", msg));
        }

        if (Boolean.TRUE.equals(request.implicitFlowEnabled)) {
            errors.put("implicitFlowEnabled", "Implicit flow is forbidden by Lockhead policy");
        }
        if (Boolean.TRUE.equals(request.directAccessGrantsEnabled)) {
            errors.put("directAccessGrantsEnabled",
                    "Resource Owner Password Credentials (ROPC) grant is forbidden by Lockhead policy");
        }
        if (request.pkceCodeChallengeMethod != null && !request.pkceCodeChallengeMethod.isBlank()
                && !"S256".equals(request.pkceCodeChallengeMethod.strip())) {
            errors.put("pkceCodeChallengeMethod", "PKCE S256 is mandatory");
        }
        if (request.accessTokenLifespan != null
                && (request.accessTokenLifespan < 60 || request.accessTokenLifespan > 900)) {
            errors.put("accessTokenLifespan", "Access token lifespan must be between 60 and 900 seconds");
        }
    }

    public Optional<String> validateRedirectUri(String rawUri, ClientEnvironment env, ClientModel currentClient) {
        if (rawUri == null || rawUri.isBlank()) {
            return Optional.of("Redirect URI must not be blank");
        }
        String trimmed = rawUri.strip();
        if (trimmed.contains("*")) {
            return Optional.of("Wildcard (*) is not allowed in redirect URIs: " + trimmed);
        }
        if (trimmed.contains("#")) {
            return Optional.of("Fragment (#) is not allowed in redirect URIs: " + trimmed);
        }
        Optional<URI> parsed = parseStrictUri(trimmed, "Redirect URI");
        if (parsed.isEmpty()) {
            return Optional.of("Redirect URI is not a valid absolute URI: " + trimmed);
        }
        URI uri = parsed.get();
        Optional<String> schemeHostErr = checkSchemeAndHost(trimmed, uri, env, false);
        if (schemeHostErr.isPresent()) {
            return schemeHostErr;
        }
        if (env == ClientEnvironment.UAT) {
            String host = uri.getHost().toLowerCase(Locale.ROOT);
            Set<String> prodDomains = configuredProductionDomains();
            if (!prodDomains.isEmpty() && matchesAnyDomain(host, prodDomains)) {
                return Optional.of("UAT clients may not use production domain '" + host + "'");
            }
            if (isUsedByProductionClient(trimmed, host, currentClient)) {
                return Optional.of("UAT clients may not use production redirect URIs: " + trimmed);
            }
        }
        return Optional.empty();
    }

    public Optional<String> validateBackchannelLogoutUrl(String rawUrl, ClientEnvironment env) {
        if (rawUrl == null || rawUrl.isBlank()) {
            return Optional.of("Back-channel logout URL must not be blank");
        }
        String trimmed = rawUrl.strip();
        if (trimmed.contains("*")) {
            return Optional.of("Wildcard (*) is not allowed in back-channel logout URL");
        }
        if (trimmed.contains("#")) {
            return Optional.of("Fragment (#) is not allowed in back-channel logout URL");
        }
        Optional<URI> parsed = parseStrictUri(trimmed, "Back-channel logout URL");
        if (parsed.isEmpty()) {
            return Optional.of("Back-channel logout URL is not a valid absolute URI");
        }
        URI uri = parsed.get();
        if ("localhost".equals(uri.getHost().toLowerCase(Locale.ROOT))) {
            if (env == ClientEnvironment.DEVELOPMENT && "https".equals(uri.getScheme().toLowerCase(Locale.ROOT))) {
                return Optional.empty();
            }
            return Optional.of("Back-channel logout URL must be HTTPS, and localhost is allowed only in "
                    + "development: " + trimmed);
        }
        return checkSchemeAndHost(trimmed, uri, ClientEnvironment.PRODUCTION, true);
    }

    private static Optional<URI> parseStrictUri(String raw, String label) {
        if (raw == null || raw.isBlank() || raw.contains("*") || raw.contains("#")) {
            return Optional.empty();
        }
        try {
            URI uri = new URI(raw);
            if (!uri.isAbsolute() || uri.getScheme() == null || uri.getHost() == null || uri.getHost().isBlank()) {
                return Optional.empty();
            }
            if (uri.getRawUserInfo() != null) {
                return Optional.empty();
            }
            String path = uri.getRawPath();
            if (path != null && (path.contains("/../") || path.endsWith("/..") || path.startsWith("../"))) {
                return Optional.empty();
            }
            return Optional.of(uri);
        } catch (URISyntaxException e) {
            return Optional.empty();
        }
    }

    private static Optional<String> checkSchemeAndHost(String raw, URI uri, ClientEnvironment env,
            boolean strictHttpsOnly) {
        String scheme = uri.getScheme().toLowerCase(Locale.ROOT);
        String host = uri.getHost().toLowerCase(Locale.ROOT);

        boolean ipv6Literal = host.startsWith("[") || host.contains(":");
        boolean ipv4Literal = IPV4_PATTERN.matcher(host).matches();

        if (ipv6Literal) {
            return Optional.of("Raw IP literals are not allowed in URIs: " + raw);
        }
        if (ipv4Literal) {
            if (!strictHttpsOnly && env == ClientEnvironment.DEVELOPMENT && "127.0.0.1".equals(host)
                    && "http".equals(scheme)) {
                return Optional.empty();
            }
            return Optional.of("Raw IP literals are not allowed in URIs: " + raw);
        }

        if ("localhost".equals(host)) {
            if (strictHttpsOnly || env != ClientEnvironment.DEVELOPMENT) {
                return Optional.of("localhost URIs are only allowed in development: " + raw);
            }
            if ("http".equals(scheme) || "https".equals(scheme)) {
                return Optional.empty();
            }
            return Optional.of("URI must use HTTP or HTTPS: " + raw);
        }

        if (!"https".equals(scheme)) {
            return Optional.of("URI must use HTTPS: " + raw);
        }
        return Optional.empty();
    }

    private void validateSaml(ClientRegistrationRequest request, ParsedSamlMetadata parsedSaml, ClientEnvironment env,
            ClientModel existingClient, Map<String, String> errors) {
        boolean signatureEnabled = Boolean.TRUE.equals(request.samlSignatureRequired)
                || (parsedSaml != null && parsedSaml.signatureRequired());
        if (!signatureEnabled) {
            errors.put("samlSignatureRequired",
                    "SAML signature verification must be enabled for SAML client registration");
        }

        String certText = request.samlSigningCertificate;
        if ((certText == null || certText.isBlank()) && parsedSaml != null) {
            certText = parsedSaml.signingCertificate();
        }
        if (certText == null || certText.isBlank()) {
            errors.put("samlSigningCertificate", "A valid X.509 signing certificate is required for SAML clients");
        } else {
            Optional<String> certError = validateX509Certificate(certText);
            certError.ifPresent(msg -> errors.put("samlSigningCertificate", msg));
        }

        List<String> acsUrls = new ArrayList<>();
        if (request.redirectUris != null) {
            acsUrls.addAll(request.redirectUris);
        }
        if (parsedSaml != null && parsedSaml.acsUrls() != null) {
            for (String url : parsedSaml.acsUrls()) {
                if (!acsUrls.contains(url)) {
                    acsUrls.add(url);
                }
            }
        }
        if (acsUrls.isEmpty()) {
            errors.put("redirectUris", "At least one SAML Assertion Consumer Service (ACS) HTTPS URL is required");
        } else {
            for (String url : acsUrls) {
                Optional<String> err = validateRedirectUri(url, env, existingClient);
                if (err.isPresent()) {
                    errors.put("redirectUris", err.get());
                    break;
                }
            }
        }
    }

    public Optional<String> validateX509Certificate(String pemOrBase64) {
        if (pemOrBase64 == null || pemOrBase64.isBlank()) {
            return Optional.of("X.509 signing certificate is required");
        }
        try {
            String cleaned = pemOrBase64
                    .replace("-----BEGIN CERTIFICATE-----", "")
                    .replace("-----END CERTIFICATE-----", "")
                    .replaceAll("\\s+", "");
            byte[] der = Base64.getDecoder().decode(cleaned);
            CertificateFactory cf = CertificateFactory.getInstance("X.509");
            X509Certificate cert = (X509Certificate) cf.generateCertificate(new ByteArrayInputStream(der));
            Date now = Date.from(clock.instant());
            cert.checkValidity(now);
            return Optional.empty();
        } catch (CertificateExpiredException e) {
            return Optional.of("X.509 signing certificate has expired");
        } catch (CertificateNotYetValidException e) {
            return Optional.of("X.509 signing certificate is not yet valid");
        } catch (IllegalArgumentException | CertificateException e) {
            return Optional.of("Invalid X.509 signing certificate");
        }
    }

    public static ParsedSamlMetadata parseSamlMetadata(String xml) {
        try {
            DocumentBuilderFactory dbf = DocumentBuilderFactory.newInstance();
            dbf.setNamespaceAware(true);
            dbf.setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true);
            dbf.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
            dbf.setFeature("http://xml.org/sax/features/external-general-entities", false);
            dbf.setFeature("http://xml.org/sax/features/external-parameter-entities", false);
            Document doc = dbf.newDocumentBuilder()
                    .parse(new InputSource(new StringReader(new String(xml.getBytes(StandardCharsets.UTF_8), StandardCharsets.UTF_8))));
            Element root = doc.getDocumentElement();
            if (root == null || !"EntityDescriptor".equals(root.getLocalName())) {
                throw new IllegalArgumentException("SAML metadata root element must be EntityDescriptor");
            }
            String entityId = root.getAttribute("entityID");
            boolean sigRequired = false;
            List<String> acsUrls = new ArrayList<>();
            String signingCert = null;

            NodeList spList = root.getElementsByTagNameNS(SAML_NS, "SPSSODescriptor");
            if (spList.getLength() == 0) {
                spList = root.getElementsByTagName("SPSSODescriptor");
            }
            for (int i = 0; i < spList.getLength(); i++) {
                Element sp = (Element) spList.item(i);
                if ("true".equalsIgnoreCase(sp.getAttribute("AuthnRequestsSigned"))
                        || "true".equalsIgnoreCase(sp.getAttribute("WantAssertionsSigned"))) {
                    sigRequired = true;
                }
                NodeList acsList = sp.getElementsByTagNameNS(SAML_NS, "AssertionConsumerService");
                if (acsList.getLength() == 0) {
                    acsList = sp.getElementsByTagName("AssertionConsumerService");
                }
                for (int j = 0; j < acsList.getLength(); j++) {
                    Element acs = (Element) acsList.item(j);
                    String loc = acs.getAttribute("Location");
                    if (loc != null && !loc.isBlank()) {
                        acsUrls.add(loc.strip());
                    }
                }
            }

            NodeList certNodes = root.getElementsByTagNameNS(XMLDSIG_NS, "X509Certificate");
            if (certNodes.getLength() == 0) {
                certNodes = root.getElementsByTagName("X509Certificate");
            }
            if (certNodes.getLength() == 0) {
                certNodes = root.getElementsByTagName("ds:X509Certificate");
            }
            if (certNodes.getLength() > 0) {
                signingCert = certNodes.item(0).getTextContent().strip();
            }

            return new ParsedSamlMetadata(
                    entityId == null || entityId.isBlank() ? null : entityId.strip(),
                    acsUrls,
                    sigRequired,
                    signingCert);
        } catch (IllegalArgumentException e) {
            throw e;
        } catch (Exception e) {
            throw new IllegalArgumentException("Invalid SAML metadata XML: " + e.getMessage(), e);
        }
    }

    private static String sanitizeClientId(String entityId) {
        String lower = entityId.toLowerCase(Locale.ROOT)
                .replaceFirst("^https?://", "")
                .replaceAll("[^a-z0-9-]+", "-")
                .replaceAll("^-+|-+$", "");
        if (lower.length() > 40) {
            lower = lower.substring(0, 40).replaceAll("-+$", "");
        }
        return lower;
    }

    private Set<String> configuredDomains(String attributeName) {
        if (realm == null) {
            return Set.of();
        }
        try {
            String raw = realm.getAttribute(attributeName);
            if (raw == null || raw.isBlank()) {
                return Set.of();
            }
            return Set.copyOf(Arrays.stream(raw.split("[,\\s]+"))
                    .map(String::strip)
                    .filter(s -> !s.isEmpty())
                    .map(s -> s.toLowerCase(Locale.ROOT))
                    .toList());
        } catch (UnsupportedOperationException e) {
            return Set.of();
        }
    }

    private Set<String> configuredProductionDomains() {
        Set<String> primary = configuredDomains(ClientAttributes.REALM_PRODUCTION_DOMAINS);
        if (!primary.isEmpty()) {
            return primary;
        }
        return configuredDomains(ClientAttributes.REALM_PROD_DOMAINS_ALIAS);
    }

    private static boolean matchesAnyDomain(String host, Set<String> domains) {
        for (String domain : domains) {
            if (host.equals(domain) || host.endsWith("." + domain)) {
                return true;
            }
        }
        return false;
    }

    private boolean isUsedByProductionClient(String candidateUri, String candidateHost, ClientModel currentClient) {
        if (realm == null) {
            return false;
        }
        try {
            return realm.getClientsStream()
                    .filter(c -> currentClient == null || !c.getId().equals(currentClient.getId()))
                    .filter(c -> ClientEnvironment.PRODUCTION.value()
                            .equalsIgnoreCase(c.getAttribute(ClientAttributes.ENVIRONMENT)))
                    .anyMatch(c -> {
                        Set<String> uris = c.getRedirectUris();
                        if (uris == null) {
                            return false;
                        }
                        for (String u : uris) {
                            if (candidateUri.equalsIgnoreCase(u)) {
                                return true;
                            }
                            try {
                                URI parsed = new URI(u);
                                if (parsed.getHost() != null
                                        && candidateHost.equalsIgnoreCase(parsed.getHost())) {
                                    return true;
                                }
                            } catch (URISyntaxException ignored) {
                            }
                        }
                        return false;
                    });
        } catch (UnsupportedOperationException e) {
            return false;
        }
    }
}
