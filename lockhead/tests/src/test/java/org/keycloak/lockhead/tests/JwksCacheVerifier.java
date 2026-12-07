package org.keycloak.lockhead.tests;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.security.PublicKey;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Supplier;

import org.keycloak.common.VerificationException;
import org.keycloak.common.crypto.CryptoIntegration;
import org.keycloak.crypto.Algorithm;
import org.keycloak.crypto.AsymmetricSignatureVerifierContext;
import org.keycloak.crypto.ECDSASignatureVerifierContext;
import org.keycloak.crypto.KeyType;
import org.keycloak.crypto.KeyUse;
import org.keycloak.crypto.KeyWrapper;
import org.keycloak.crypto.SignatureVerifierContext;
import org.keycloak.jose.jwk.JSONWebKeySet;
import org.keycloak.jose.jwk.JWK;
import org.keycloak.jose.jwk.JWKParser;
import org.keycloak.jose.jws.JWSHeader;
import org.keycloak.jose.jws.JWSInput;
import org.keycloak.jose.jws.JWSInputException;
import org.keycloak.representations.AccessToken;
import org.keycloak.representations.IDToken;
import org.keycloak.representations.JsonWebToken;
import org.keycloak.representations.LogoutToken;
import org.keycloak.util.JsonSerialization;

/**
 * Client-side JWKS verifier with a 10-minute cache TTL and automatic single reload on an unknown {@code kid}
 * (FR-SSO-13.02, SRS §3.4).
 */
public final class JwksCacheVerifier {

    public static final Duration DEFAULT_CACHE_TTL = Duration.ofMinutes(10);
    public static final String BACKCHANNEL_LOGOUT_EVENT = "http://schemas.openid.net/event/backchannel-logout";

    static {
        try {
            CryptoIntegration.init(JwksCacheVerifier.class.getClassLoader());
        } catch (Throwable brokenProviderDetection) {
            // The test classpath can expose the FIPS crypto provider service without its bc-fips runtime jars;
            // fall back to the default provider (bcprov-jdk18on) so RS/PS/ES verification keeps working.
            CryptoIntegration.setProvider(new org.keycloak.crypto.def.DefaultCryptoProvider());
        }
    }

    private final Supplier<JSONWebKeySet> jwksSupplier;
    private final Duration cacheTtl;
    private final Clock clock;
    private final AtomicInteger fetchCount = new AtomicInteger();

    private Map<String, KeyWrapper> cachedKeys = Map.of();
    private Instant cacheLoadedAt;

    public JwksCacheVerifier(Supplier<JSONWebKeySet> jwksSupplier) {
        this(jwksSupplier, DEFAULT_CACHE_TTL, Clock.systemUTC());
    }

    public JwksCacheVerifier(Supplier<JSONWebKeySet> jwksSupplier, Duration cacheTtl, Clock clock) {
        this.jwksSupplier = Objects.requireNonNull(jwksSupplier, "jwksSupplier");
        this.cacheTtl = Objects.requireNonNull(cacheTtl, "cacheTtl");
        this.clock = Objects.requireNonNull(clock, "clock");
    }

    /**
     * Creates a verifier that fetches the realm JWKS document from an HTTP {@code /certs} URI.
     */
    public static JwksCacheVerifier forJwksUri(URI jwksUri, HttpClient httpClient, Clock clock) {
        Objects.requireNonNull(jwksUri, "jwksUri");
        Objects.requireNonNull(httpClient, "httpClient");
        return new JwksCacheVerifier(() -> {
            try {
                HttpRequest request = HttpRequest.newBuilder(jwksUri).GET().build();
                HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
                if (response.statusCode() != 200) {
                    throw new IllegalStateException("JWKS endpoint returned HTTP " + response.statusCode());
                }
                return JsonSerialization.readValue(response.body(), JSONWebKeySet.class);
            } catch (IOException | InterruptedException e) {
                if (e instanceof InterruptedException) {
                    Thread.currentThread().interrupt();
                }
                throw new IllegalStateException("Failed to fetch JWKS from " + jwksUri, e);
            }
        }, DEFAULT_CACHE_TTL, clock);
    }

    /**
     * Returns the number of times the underlying JWKS source has been fetched.
     */
    public int fetchCount() {
        return fetchCount.get();
    }

    /**
     * Resolves a signing key by {@code kid}, reloading the JWKS cache if expired (10 min TTL) or once if the
     * {@code kid} is unknown in the current cache (FR-SSO-13.02).
     */
    public synchronized KeyWrapper resolveKey(String kid, String fallbackAlg) throws VerificationException {
        if (kid == null || kid.isBlank()) {
            throw new VerificationException("JWT header is missing required kid");
        }

        boolean reloadedNow = false;
        Instant now = clock.instant();
        if (cacheLoadedAt == null || Duration.between(cacheLoadedAt, now).compareTo(cacheTtl) >= 0) {
            reloadInternal(now);
            reloadedNow = true;
        }

        KeyWrapper key = cachedKeys.get(kid);
        if (key == null && !reloadedNow) {
            // FR-SSO-13.02: single reload when encountering an unknown kid
            reloadInternal(now);
            key = cachedKeys.get(kid);
        }

        if (key == null) {
            throw new VerificationException("Unknown signing key kid: " + kid);
        }

        if (key.getAlgorithm() == null && fallbackAlg != null) {
            key.setAlgorithm(fallbackAlg);
        }
        return key;
    }

    /**
     * Verifies an OIDC ID token's signature, issuer, audience, expiration, nonce, and optional minimum ACR.
     */
    public IDToken verifyIdToken(
            String rawJwt,
            String expectedIssuer,
            String expectedClientId,
            String expectedNonce,
            String requiredAcr) throws VerificationException {
        JWSInput jws = verifySignature(rawJwt);
        IDToken token;
        try {
            token = jws.readJsonContent(IDToken.class);
        } catch (JWSInputException e) {
            throw new VerificationException("Malformed ID token payload", e);
        }

        verifyStandardClaims(token, expectedIssuer, expectedClientId, true);
        if (expectedNonce != null && !expectedNonce.equals(token.getNonce())) {
            throw new VerificationException("ID token nonce mismatch");
        }
        if (requiredAcr != null && !requiredAcr.equals(token.getAcr())) {
            throw new VerificationException("ID token ACR '" + token.getAcr() + "' does not match required '" + requiredAcr + "'");
        }
        return token;
    }

    /**
     * Verifies an OAuth 2.0 / OIDC access token's signature, issuer, and expiration.
     */
    public AccessToken verifyAccessToken(String rawJwt, String expectedIssuer) throws VerificationException {
        JWSInput jws = verifySignature(rawJwt);
        AccessToken token;
        try {
            token = jws.readJsonContent(AccessToken.class);
        } catch (JWSInputException e) {
            throw new VerificationException("Malformed access token payload", e);
        }
        if (expectedIssuer != null && !expectedIssuer.equals(token.getIssuer())) {
            throw new VerificationException("Access token issuer mismatch: " + token.getIssuer());
        }
        long nowEpochSeconds = clock.instant().getEpochSecond();
        if (token.getExp() == null || token.getExp() <= nowEpochSeconds) {
            throw new VerificationException("Access token has expired");
        }
        return token;
    }

    /**
     * Verifies an OIDC Back-Channel Logout 1.0 logout token (signature, issuer, audience, {@code events} claim,
     * {@code sid}/{@code sub} presence, and absence of {@code nonce}).
     */
    @SuppressWarnings("unchecked")
    public LogoutToken verifyLogoutToken(String rawJwt, String expectedIssuer, String expectedClientId)
            throws VerificationException {
        JWSInput jws = verifySignature(rawJwt);
        LogoutToken token;
        Map<String, Object> rawClaims;
        try {
            token = jws.readJsonContent(LogoutToken.class);
            rawClaims = jws.readJsonContent(Map.class);
        } catch (JWSInputException e) {
            throw new VerificationException("Malformed logout token payload", e);
        }

        verifyStandardClaims(token, expectedIssuer, expectedClientId, false);

        if (rawClaims.containsKey("nonce")) {
            throw new VerificationException("Logout token must not contain a nonce claim");
        }
        if (token.getId() == null || token.getId().isBlank()) {
            throw new VerificationException("Logout token is missing jti");
        }
        boolean hasSid = token.getSid() != null && !token.getSid().isBlank();
        boolean hasSub = token.getSubject() != null && !token.getSubject().isBlank();
        if (!hasSid && !hasSub) {
            throw new VerificationException("Logout token must contain sid or sub");
        }
        Map<String, Object> events = token.getEvents();
        if (events == null || !(events.get(BACKCHANNEL_LOGOUT_EVENT) instanceof Map)) {
            throw new VerificationException("Logout token is missing required backchannel-logout events claim");
        }
        return token;
    }

    /**
     * Parses and verifies the cryptographic JWS signature against the cached JWKS.
     */
    public JWSInput verifySignature(String rawJwt) throws VerificationException {
        if (rawJwt == null || rawJwt.isBlank()) {
            throw new VerificationException("Empty JWT");
        }
        JWSInput jws;
        try {
            jws = new JWSInput(rawJwt);
        } catch (JWSInputException e) {
            throw new VerificationException("Cannot parse JWS", e);
        }

        JWSHeader header = jws.getHeader();
        String alg = header.getRawAlgorithm();
        if (alg == null || "none".equalsIgnoreCase(alg)) {
            throw new VerificationException("Unsupported or unsigned JWS algorithm: " + alg);
        }

        KeyWrapper key = resolveKey(header.getKeyId(), alg);
        KeyWrapper verifyCopy = key.cloneKey();
        verifyCopy.setAlgorithm(alg);

        SignatureVerifierContext verifier = switch (alg) {
            case Algorithm.ES256, Algorithm.ES384, Algorithm.ES512 -> new ECDSASignatureVerifierContext(verifyCopy);
            case Algorithm.RS256, Algorithm.RS384, Algorithm.RS512,
                    Algorithm.PS256, Algorithm.PS384, Algorithm.PS512 -> new AsymmetricSignatureVerifierContext(verifyCopy);
            default -> throw new VerificationException("Unsupported signature algorithm: " + alg);
        };

        if (!verifier.verify(jws.getEncodedSignatureInput().getBytes(java.nio.charset.StandardCharsets.UTF_8), jws.getSignature())) {
            throw new VerificationException("Invalid JWT signature for kid " + header.getKeyId());
        }
        return jws;
    }

    private void verifyStandardClaims(
            JsonWebToken token,
            String expectedIssuer,
            String expectedClientId,
            boolean requireExp) throws VerificationException {
        if (expectedIssuer != null && !expectedIssuer.equals(token.getIssuer())) {
            throw new VerificationException("Issuer mismatch: expected '" + expectedIssuer + "' but got '" + token.getIssuer() + "'");
        }
        if (expectedClientId != null && ! token.hasAudience(expectedClientId)) {
            throw new VerificationException("Audience " + Arrays.toString(token.getAudience())
                    + " does not include client '" + expectedClientId + "'");
        }
        long nowEpochSeconds = clock.instant().getEpochSecond();
        if (requireExp && (token.getExp() == null || token.getExp() <= nowEpochSeconds)) {
            throw new VerificationException("Token has expired");
        }
        if (token.getExp() != null && token.getExp() <= nowEpochSeconds) {
            throw new VerificationException("Token has expired");
        }
    }

    private void reloadInternal(Instant now) throws VerificationException {
        JSONWebKeySet jwks = jwksSupplier.get();
        fetchCount.incrementAndGet();
        if (jwks == null || jwks.getKeys() == null) {
            cachedKeys = Map.of();
            cacheLoadedAt = now;
            return;
        }

        Map<String, KeyWrapper> parsed = new LinkedHashMap<>();
        for (JWK jwk : jwks.getKeys()) {
            if (jwk == null || jwk.getKeyId() == null) {
                continue;
            }
            if (jwk.getPublicKeyUse() != null && !KeyUse.SIG.getSpecName().equalsIgnoreCase(jwk.getPublicKeyUse())) {
                continue;
            }
            PublicKey publicKey = JWKParser.create(jwk).toPublicKey();
            KeyWrapper wrapper = new KeyWrapper();
            wrapper.setKid(jwk.getKeyId());
            wrapper.setPublicKey(publicKey);
            wrapper.setUse(KeyUse.SIG);
            wrapper.setType(jwk.getKeyType());
            if (jwk.getAlgorithm() != null) {
                wrapper.setAlgorithm(jwk.getAlgorithm());
            } else if (KeyType.EC.equals(jwk.getKeyType())) {
                wrapper.setAlgorithm(Algorithm.ES256);
            } else if (KeyType.RSA.equals(jwk.getKeyType())) {
                wrapper.setAlgorithm(Algorithm.RS256);
            }
            parsed.put(jwk.getKeyId(), wrapper);
        }
        cachedKeys = Map.copyOf(parsed);
        cacheLoadedAt = now;
    }
}
