package org.keycloak.lockhead.passwordpolicy;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;

import org.keycloak.common.ClientConnection;
import org.keycloak.cookie.CookieProvider;
import org.keycloak.cookie.CookieType;
import org.keycloak.models.KeycloakContext;
import org.keycloak.models.KeycloakSession;
import org.keycloak.models.PasswordPolicy;
import org.keycloak.models.RealmModel;
import org.keycloak.models.UserModel;
import org.keycloak.models.UserSessionModel;
import org.keycloak.policy.PasswordPolicyProvider;
import org.keycloak.policy.PolicyError;
import org.keycloak.services.managers.AuthenticationSessionManager;
import org.keycloak.sessions.AuthenticationSessionModel;
import org.keycloak.sessions.RootAuthenticationSessionModel;

/**
 * Session-scoped JAX-RS resource mounted at {@code /realms/{realm}/lockhead-password-policy}
 * that evaluates live password checklist rules (MH-08, MH-15) without ever logging or echoing
 * the candidate password.
 */
public class LockheadPasswordPolicyResource {

    public static final int MIN_PASSWORD_LENGTH = 12;
    public static final int MAX_PASSWORD_LENGTH = 128;

    private final KeycloakSession session;
    private final PasswordCheckRateLimiter rateLimiter;

    public LockheadPasswordPolicyResource(KeycloakSession session, PasswordCheckRateLimiter rateLimiter) {
        this.session = session;
        this.rateLimiter = rateLimiter;
    }

    @POST
    @Path("check")
    @Consumes(MediaType.APPLICATION_JSON)
    @Produces(MediaType.APPLICATION_JSON)
    public Response check(CheckRequest request) {
        SessionResolution resolved = resolveActiveSession();
        if (resolved == null) {
            return Response.status(Response.Status.UNAUTHORIZED)
                    .header("Cache-Control", "no-store")
                    .entity(Map.of("error", "unauthorized"))
                    .build();
        }

        String rateLimitKey = buildRateLimitKey(resolved.sessionKey());
        if (!rateLimiter.tryAcquire(rateLimitKey)) {
            return Response.status(Response.Status.TOO_MANY_REQUESTS)
                    .header("Cache-Control", "no-store")
                    .header("Retry-After", "60")
                    .entity(Map.of("error", "rate_limit_exceeded"))
                    .build();
        }

        String candidate = request != null && request.getPassword() != null ? request.getPassword() : "";
        int codePoints = candidate.codePointCount(0, candidate.length());
        boolean lengthValid = codePoints >= MIN_PASSWORD_LENGTH && codePoints <= MAX_PASSWORD_LENGTH;
        boolean breached = !candidate.isEmpty() && BreachedPasswordPolicyProviderFactory.isBreachedPassword(candidate);

        UserModel user = resolved.user();
        boolean containsName = !candidate.isEmpty() && user != null
                && NotNamePasswordPolicyProvider.containsName(candidate, user);
        boolean containsUsername = !candidate.isEmpty() && user != null && user.getUsername() != null
                && !user.getUsername().isEmpty()
                && candidate.toLowerCase(Locale.ROOT).contains(user.getUsername().toLowerCase(Locale.ROOT));
        boolean containsEmail = !candidate.isEmpty() && user != null && user.getEmail() != null
                && !user.getEmail().isEmpty()
                && candidate.toLowerCase(Locale.ROOT).contains(user.getEmail().toLowerCase(Locale.ROOT));
        boolean historyMatch = !candidate.isEmpty() && checkHistory(resolved.realm(), user, candidate);

        List<String> failedRules = new ArrayList<>();
        if (!lengthValid) {
            failedRules.add("length");
        }
        if (containsUsername) {
            failedRules.add("notUsername");
        }
        if (containsEmail) {
            failedRules.add("notEmail");
        }
        if (containsName) {
            failedRules.add(NotNamePasswordPolicyProviderFactory.ID);
        }
        if (breached) {
            failedRules.add(BreachedPasswordPolicyProviderFactory.ID);
        }
        if (historyMatch) {
            failedRules.add(PasswordPolicy.PASSWORD_HISTORY_ID);
        }

        boolean valid = failedRules.isEmpty();
        CheckResponse response = new CheckResponse(
                valid,
                breached,
                containsName,
                containsUsername,
                containsEmail,
                lengthValid,
                historyMatch,
                List.copyOf(failedRules));

        return Response.ok(response)
                .header("Cache-Control", "no-store")
                .build();
    }

    private boolean checkHistory(RealmModel realm, UserModel user, String candidate) {
        if (realm == null || user == null || session == null) {
            return false;
        }
        PasswordPolicy policy = realm.getPasswordPolicy();
        if (policy == null || !policy.getPolicies().contains(PasswordPolicy.PASSWORD_HISTORY_ID)) {
            return false;
        }
        PasswordPolicyProvider historyProvider = session.getProvider(
                PasswordPolicyProvider.class, PasswordPolicy.PASSWORD_HISTORY_ID);
        if (historyProvider == null) {
            return false;
        }
        PolicyError error = historyProvider.validate(realm, user, candidate);
        return error != null;
    }

    private String buildRateLimitKey(String sessionKey) {
        String remoteAddr = "unknown-ip";
        if (session != null && session.getContext() != null) {
            ClientConnection conn = session.getContext().getConnection();
            if (conn != null && conn.getRemoteAddr() != null && !conn.getRemoteAddr().isBlank()) {
                remoteAddr = conn.getRemoteAddr();
            }
        }
        return sessionKey + "|" + remoteAddr;
    }

    private SessionResolution resolveActiveSession() {
        if (session == null || session.getContext() == null) {
            return null;
        }
        KeycloakContext context = session.getContext();
        RealmModel realm = context.getRealm();
        if (realm == null) {
            return null;
        }

        AuthenticationSessionModel contextAuthSession = context.getAuthenticationSession();
        if (contextAuthSession != null
                && (contextAuthSession.getRealm() == null || realm.equals(contextAuthSession.getRealm()))) {
            String key = contextAuthSession.getParentSession() != null
                    ? contextAuthSession.getParentSession().getId()
                    : "auth-session";
            return new SessionResolution(realm, key, contextAuthSession.getAuthenticatedUser());
        }

        UserSessionModel contextUserSession = context.getUserSession();
        if (contextUserSession != null
                && (contextUserSession.getRealm() == null || realm.equals(contextUserSession.getRealm()))) {
            return new SessionResolution(realm, contextUserSession.getId(), contextUserSession.getUser());
        }

        RootAuthenticationSessionModel rootAuthSession = resolveRootAuthSession(realm);
        if (rootAuthSession != null && rootAuthSession.getAuthenticationSessions() != null
                && !rootAuthSession.getAuthenticationSessions().isEmpty()) {
            AuthenticationSessionModel authSession = rootAuthSession.getAuthenticationSessions().values().iterator().next();
            return new SessionResolution(realm, rootAuthSession.getId(), authSession.getAuthenticatedUser());
        }

        UserSessionModel cookieUserSession = resolveCookieUserSession(realm);
        if (cookieUserSession != null) {
            return new SessionResolution(realm, cookieUserSession.getId(), cookieUserSession.getUser());
        }

        return null;
    }

    private RootAuthenticationSessionModel resolveRootAuthSession(RealmModel realm) {
        try {
            AuthenticationSessionManager asm = new AuthenticationSessionManager(session);
            RootAuthenticationSessionModel root = asm.getCurrentRootAuthenticationSession(realm);
            if (root != null) {
                return root;
            }
        } catch (RuntimeException ignored) {
            // Fall through to direct cookie lookup when full runtime providers are not wired.
        }
        try {
            CookieProvider cookies = session.getProvider(CookieProvider.class);
            if (cookies != null && session.authenticationSessions() != null) {
                String cookieId = cookies.get(CookieType.AUTH_SESSION_ID);
                if (cookieId != null && !cookieId.isBlank()) {
                    return session.authenticationSessions().getRootAuthenticationSession(realm, cookieId);
                }
            }
        } catch (RuntimeException ignored) {
            // Unavailable.
        }
        return null;
    }

    private UserSessionModel resolveCookieUserSession(RealmModel realm) {
        try {
            AuthenticationSessionManager asm = new AuthenticationSessionManager(session);
            return asm.getUserSessionFromAuthenticationCookie(realm);
        } catch (RuntimeException ignored) {
            return null;
        }
    }

    private record SessionResolution(RealmModel realm, String sessionKey, UserModel user) {
    }

    /**
     * Request payload for the live password rule check.
     * {@link #toString()} intentionally redacts the password so it can never be logged.
     */
    public static class CheckRequest {

        private String password;

        public CheckRequest() {
        }

        public CheckRequest(String password) {
            this.password = password;
        }

        public String getPassword() {
            return password;
        }

        public void setPassword(String password) {
            this.password = password;
        }

        @Override
        public String toString() {
            return "CheckRequest[password=<redacted>]";
        }
    }

    /**
     * Response payload for the live password rule check.
     * Never contains or echoes the candidate password.
     */
    public record CheckResponse(
            boolean valid,
            boolean breached,
            boolean containsName,
            boolean containsUsername,
            boolean containsEmail,
            boolean lengthValid,
            boolean historyMatch,
            List<String> failedRules) {
    }
}
