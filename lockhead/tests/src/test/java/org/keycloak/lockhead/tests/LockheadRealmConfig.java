package org.keycloak.lockhead.tests;

import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.keycloak.events.EventType;
import org.keycloak.protocol.oidc.OIDCConfigAttributes;
import org.keycloak.representations.idm.ClientRepresentation;
import org.keycloak.representations.idm.RealmRepresentation;
import org.keycloak.representations.idm.RoleRepresentation;
import org.keycloak.representations.idm.RolesRepresentation;
import org.keycloak.representations.idm.UserRepresentation;
import org.keycloak.testframework.realm.ClientBuilder;
import org.keycloak.testframework.realm.RealmBuilder;
import org.keycloak.testframework.realm.RealmConfig;
import org.keycloak.util.JsonSerialization;

import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.yaml.snakeyaml.Yaml;

/**
 * Reusable Lockhead realm configuration and {@code lockhead/realm-config} loader for integration tests (LH-012).
 *
 * <p>Reads the YAML files in {@code lockhead/realm-config/base} (and optional area files when present) using the same
 * {@code $(env:NAME:-default)} variable substitution as {@code keycloak-config-cli}, merges the synthetic group tree
 * and cohort from {@link SyntheticDirectoryGenerator}, and registers the two sample BFF clients ({@code app-portal}
 * and {@code app-docs}).
 */
public class LockheadRealmConfig implements RealmConfig {

    public static final String DEFAULT_REALM_NAME = "lockhead";

    public static final String APP_PORTAL_CLIENT_ID = "app-portal";
    public static final String APP_PORTAL_SECRET = "app-portal-secret";
    public static final String APP_PORTAL_DEFAULT_BASE_URL = "http://localhost:8581/app-portal";

    public static final String APP_DOCS_CLIENT_ID = "app-docs";
    public static final String APP_DOCS_SECRET = "app-docs-secret";
    public static final String APP_DOCS_DEFAULT_BASE_URL = "http://localhost:8582/app-docs";

    /** Default deployment environment variables for test realms (matching {@code lockhead/realm-config/dev}). */
    public static final Map<String, String> DEFAULT_ENV = Map.of(
            "LOCKHEAD_REALM", DEFAULT_REALM_NAME,
            "LOCKHEAD_WEBAUTHN_RP_ID", "localhost",
            "LOCKHEAD_WEBAUTHN_RP_NAME", "Lockhead",
            "LOCKHEAD_ALLOW_HTTP_REDIRECT_URIS", "true",
            "LOCKHEAD_SMTP_HOST", "localhost",
            "LOCKHEAD_SMTP_PORT", "3025",
            "LOCKHEAD_SMTP_FROM", "no-reply@synthetic.example.test",
            "LOCKHEAD_SMTP_STARTTLS", "false",
            "LOCKHEAD_SMTP_AUTH", "false",
            "LOCKHEAD_SAMPLE_CLIENT_SECRET", "dev-sample-secret");

    private static final Pattern ENV_PATTERN = Pattern.compile("\\$\\(env:([A-Za-z0-9_]+)(?::-([^)]*))?\\)");
    private static final ObjectMapper MAPPER = JsonSerialization.mapper.copy()
            .configure(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES, false);

    /**
     * Resolves the root directory of {@code lockhead/realm-config}.
     */
    public static Path realmConfigRoot() {
        String configured = System.getProperty("lockhead.realmConfig");
        if (configured != null && !configured.isBlank()) {
            Path path = Path.of(configured);
            if (Files.isDirectory(path)) {
                return path;
            }
        }
        Path relativeFromModule = Path.of("../realm-config");
        if (Files.isDirectory(relativeFromModule)) {
            return relativeFromModule;
        }
        Path relativeFromRepoRoot = Path.of("lockhead/realm-config");
        if (Files.isDirectory(relativeFromRepoRoot)) {
            return relativeFromRepoRoot;
        }
        return relativeFromModule;
    }

    /**
     * Loads a partial {@link RealmRepresentation} from a YAML file below {@code lockhead/realm-config} using
     * {@link #DEFAULT_ENV}.
     */
    public static RealmRepresentation loadYaml(String relativeFile) {
        return loadYaml(relativeFile, DEFAULT_ENV);
    }

    /**
     * Loads a partial {@link RealmRepresentation} from a YAML file below {@code lockhead/realm-config}.
     */
    public static RealmRepresentation loadYaml(String relativeFile, Map<String, String> env) {
        Objects.requireNonNull(relativeFile, "relativeFile");
        Objects.requireNonNull(env, "env");
        Path file = realmConfigRoot().resolve(relativeFile);
        try {
            String raw = Files.readString(file);
            String substituted = substituteEnv(raw, env);
            Object tree = new Yaml().load(substituted);
            return MAPPER.convertValue(tree, RealmRepresentation.class);
        } catch (IOException e) {
            throw new IllegalStateException("Cannot read realm-config file " + file.toAbsolutePath(), e);
        }
    }

    /**
     * Performs {@code $(env:NAME:-default)} variable substitution on raw YAML text.
     */
    public static String substituteEnv(String text, Map<String, String> env) {
        Matcher matcher = ENV_PATTERN.matcher(text);
        StringBuilder out = new StringBuilder();
        while (matcher.find()) {
            String varName = matcher.group(1);
            String defaultValue = matcher.group(2);
            String value = env.containsKey(varName) ? env.get(varName) : defaultValue;
            if (value == null) {
                throw new IllegalStateException("Missing required deployment variable $(env:" + varName + ")");
            }
            matcher.appendReplacement(out, Matcher.quoteReplacement(value));
        }
        matcher.appendTail(out);
        return out.toString();
    }

    /**
     * Builds a merged baseline {@link RealmRepresentation} from {@code base/00-realm.yaml},
     * {@code base/10-user-profile.yaml}, {@code base/20-roles-groups.yaml}, and {@code base/30-client-policies.yaml}.
     */
    public static RealmRepresentation loadBaselineRealm() {
        return loadBaselineRealm(DEFAULT_ENV);
    }

    /**
     * Builds a merged baseline {@link RealmRepresentation} with custom deployment variables.
     */
    public static RealmRepresentation loadBaselineRealm(Map<String, String> env) {
        RealmBuilder builder = RealmBuilder.create();
        applyBaseline(builder, env);
        return builder.build();
    }

    /**
     * Applies the {@code lockhead/realm-config/base} files, synthetic group tree, synthetic users, and sample BFF
     * clients to a {@link RealmBuilder}.
     */
    public static RealmBuilder applyBaseline(RealmBuilder builder, Map<String, String> env) {
        RealmRepresentation base = loadYaml("base/00-realm.yaml", env);
        RealmRepresentation userProfile = loadYaml("base/10-user-profile.yaml", env);
        RealmRepresentation rolesGroups = loadYaml("base/20-roles-groups.yaml", env);
        RealmRepresentation clientPolicies = loadYaml("base/30-client-policies.yaml", env);

        builder.name(base.getRealm() != null ? base.getRealm() : DEFAULT_REALM_NAME)
                .eventsEnabled(true)
                .adminEventsEnabled(true)
                .adminEventsDetailsEnabled(true)
                .enabledEventTypes(
                        EventType.LOGIN.name(),
                        EventType.LOGIN_ERROR.name(),
                        EventType.LOGOUT.name(),
                        EventType.LOGOUT_ERROR.name(),
                        EventType.CODE_TO_TOKEN.name(),
                        EventType.CODE_TO_TOKEN_ERROR.name(),
                        EventType.REFRESH_TOKEN.name(),
                        EventType.REFRESH_TOKEN_ERROR.name())
                .otpLookAheadWindow(base.getOtpPolicyLookAheadWindow())
                .webAuthnPolicyPasswordlessRpEntityName(base.getWebAuthnPolicyPasswordlessRpEntityName())
                .webAuthnPolicyPasswordlessRpId(base.getWebAuthnPolicyPasswordlessRpId())
                .webAuthnPolicyPasswordlessUserVerificationRequirement(
                        base.getWebAuthnPolicyPasswordlessUserVerificationRequirement())
                .webAuthnPolicyPasswordlessResidentKey(base.getWebAuthnPolicyPasswordlessResidentKey());

        RealmRepresentation rep = builder.build();
        rep.setDisplayName(base.getDisplayName());
        rep.setSslRequired(base.getSslRequired());
        rep.setLoginWithEmailAllowed(base.isLoginWithEmailAllowed());
        rep.setDuplicateEmailsAllowed(base.isDuplicateEmailsAllowed());
        rep.setRegistrationEmailAsUsername(base.isRegistrationEmailAsUsername());
        rep.setEditUsernameAllowed(base.isEditUsernameAllowed());
        rep.setRegistrationAllowed(base.isRegistrationAllowed());
        rep.setRememberMe(base.isRememberMe());
        rep.setInternationalizationEnabled(base.isInternationalizationEnabled());
        rep.setSupportedLocales(base.getSupportedLocales());
        rep.setDefaultLocale(base.getDefaultLocale());
        rep.setSsoSessionIdleTimeout(base.getSsoSessionIdleTimeout());
        rep.setSsoSessionMaxLifespan(base.getSsoSessionMaxLifespan());
        rep.setRevokeRefreshToken(base.getRevokeRefreshToken());
        rep.setRefreshTokenMaxReuse(base.getRefreshTokenMaxReuse());
        rep.setAccessTokenLifespan(base.getAccessTokenLifespan());
        rep.setAccessCodeLifespan(base.getAccessCodeLifespan());
        rep.setPasswordPolicy(base.getPasswordPolicy());
        rep.setOtpPolicyType(base.getOtpPolicyType());
        rep.setOtpPolicyAlgorithm(base.getOtpPolicyAlgorithm());
        rep.setOtpPolicyDigits(base.getOtpPolicyDigits());
        rep.setOtpPolicyPeriod(base.getOtpPolicyPeriod());
        rep.setBrowserSecurityHeaders(base.getBrowserSecurityHeaders());
        rep.setSmtpServer(base.getSmtpServer());

        Map<String, String> mergedAttributes = new LinkedHashMap<>();
        if (rep.getAttributes() != null) {
            mergedAttributes.putAll(rep.getAttributes());
        }
        if (userProfile.getAttributes() != null) {
            mergedAttributes.putAll(userProfile.getAttributes());
        }
        rep.setAttributes(mergedAttributes);

        // Merge coarse realm roles from 20-roles-groups.yaml
        RolesRepresentation roles = rep.getRoles() != null ? rep.getRoles() : new RolesRepresentation();
        List<RoleRepresentation> realmRoles = roles.getRealm() != null
                ? new ArrayList<>(roles.getRealm())
                : new ArrayList<>();
        if (rolesGroups.getRoles() != null && rolesGroups.getRoles().getRealm() != null) {
            realmRoles.addAll(rolesGroups.getRoles().getRealm());
        }
        roles.setRealm(realmRoles);
        rep.setRoles(roles);

        // Set synthetic /org and /func group tree (extends 20-roles-groups.yaml with 5-level /org hierarchy)
        rep.setGroups(SyntheticDirectoryGenerator.generateGroupTree());

        // Set client profiles and policies from 30-client-policies.yaml
        rep.setParsedClientProfiles(clientPolicies.getParsedClientProfiles());
        rep.setParsedClientPolicies(clientPolicies.getParsedClientPolicies());

        // Seed synthetic users
        List<UserRepresentation> users = rep.getUsers() != null ? new ArrayList<>(rep.getUsers()) : new ArrayList<>();
        for (SyntheticDirectoryGenerator.SyntheticUserSpec spec
                : SyntheticDirectoryGenerator.generateCohort(3, 2, 1, LocalDate.of(2026, 12, 7))) {
            users.add(spec.toUserRepresentation());
        }
        rep.setUsers(users);

        // Register sample BFF clients (app-portal and app-docs)
        List<ClientRepresentation> clients = rep.getClients() != null
                ? new ArrayList<>(rep.getClients())
                : new ArrayList<>();
        clients.add(createSampleBffClientRepresentation(
                APP_PORTAL_CLIENT_ID, "Lockhead Portal Sample App", APP_PORTAL_SECRET, APP_PORTAL_DEFAULT_BASE_URL));
        clients.add(createSampleBffClientRepresentation(
                APP_DOCS_CLIENT_ID, "Lockhead Docs Sample App", APP_DOCS_SECRET, APP_DOCS_DEFAULT_BASE_URL));
        rep.setClients(clients);

        return builder;
    }

    /**
     * Builds a confidential OIDC BFF client representation compliant with {@code lockhead-baseline} client policy
     * (PKCE S256, exact redirect URIs, back-channel logout enabled) and mapped to the {@code employee_id} claim.
     */
    public static ClientRepresentation createSampleBffClientRepresentation(
            String clientId, String displayName, String secret, String appBaseUrl) {
        String normalizedBase = appBaseUrl.endsWith("/")
                ? appBaseUrl.substring(0, appBaseUrl.length() - 1)
                : appBaseUrl;
        String callbackUri = normalizedBase + SampleBffApp.CALLBACK_PATH;
        String postLogoutUri = normalizedBase + SampleBffApp.LOGGED_OUT_PATH;
        String backchannelLogoutUri = normalizedBase + SampleBffApp.BACKCHANNEL_LOGOUT_PATH;

        ClientRepresentation rep = ClientBuilder.create()
                .clientId(clientId)
                .name(displayName)
                .enabled(true)
                .protocol("openid-connect")
                .publicClient(false)
                .authenticatorType("client-secret")
                .secret(secret)
                .implicitFlowEnabled(false)
                .directAccessGrantsEnabled(false)
                .serviceAccountsEnabled(false)
                .redirectUris(callbackUri)
                .webOrigins(normalizedBase)
                .attribute(OIDCConfigAttributes.PKCE_CODE_CHALLENGE_METHOD, "S256")
                .attribute(OIDCConfigAttributes.POST_LOGOUT_REDIRECT_URIS, postLogoutUri)
                .attribute(OIDCConfigAttributes.BACKCHANNEL_LOGOUT_URL, backchannelLogoutUri)
                .attribute(OIDCConfigAttributes.BACKCHANNEL_LOGOUT_SESSION_REQUIRED, "true")
                .protocolMappers(employeeIdClaimMapper())
                .build();
        return rep;
    }

    private static org.keycloak.representations.idm.ProtocolMapperRepresentation employeeIdClaimMapper() {
        org.keycloak.representations.idm.ProtocolMapperRepresentation mapper =
                new org.keycloak.representations.idm.ProtocolMapperRepresentation();
        mapper.setName("employee_id");
        mapper.setProtocol("openid-connect");
        mapper.setProtocolMapper("oidc-usermodel-attribute-mapper");
        mapper.setConfig(Map.of(
                "user.attribute", "employee_id",
                "claim.name", "employee_id",
                "jsonType.label", "String",
                "id.token.claim", "true",
                "access.token.claim", "false",
                "userinfo.token.claim", "false"));
        return mapper;
    }

    /**
     * Checks whether loopback TCP socket connections are permitted in the current execution environment.
     */
    public static boolean isLoopbackNetworkingAvailable() {
        try (ServerSocket server = new ServerSocket()) {
            server.bind(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0));
            try (Socket client = new Socket()) {
                client.connect(server.getLocalSocketAddress(), 500);
                return true;
            }
        } catch (IOException | SecurityException e) {
            return false;
        }
    }

    @Override
    public RealmBuilder configure(RealmBuilder builder) {
        return applyBaseline(builder, DEFAULT_ENV);
    }
}
