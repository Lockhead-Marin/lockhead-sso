package org.keycloak.lockhead.passwordpolicy;

import java.util.Map;

import jakarta.ws.rs.core.Response;

import org.keycloak.lockhead.passwordpolicy.Fakes.FakeEnv;
import org.keycloak.lockhead.passwordpolicy.Fakes.FakeUser;
import org.keycloak.lockhead.passwordpolicy.LockheadPasswordPolicyResource.CheckResponse;
import org.keycloak.models.KeycloakContext;
import org.keycloak.models.KeycloakSession;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class LockheadPasswordPolicyResourceTest {

    private static final String SECRET = "Zq9-So-Secret-Kestrel-2026";

    private static FakeEnv loggedInEnv() {
        FakeEnv env = new FakeEnv();
        env.user("ngocnb", "Bảo Ngọc", "Trần").email = "ngocnb@example.org";
        env.loginAs(env.users.get(0));
        return env;
    }

    private static Response check(LockheadPasswordPolicyResource resource, String password) {
        return resource.check(new LockheadPasswordPolicyResource.CheckRequest(password));
    }

    @Test
    void checkWithoutRealmIsUnauthorized() {
        KeycloakContext contextWithoutRealm = Fakes.proxy(KeycloakContext.class, (p, m, a) -> switch (m.getName()) {
            case "getRealm" -> null;
            default -> throw Fakes.unsupported(m);
        });
        KeycloakSession noRealm = Fakes.proxy(KeycloakSession.class, (p, m, a) -> switch (m.getName()) {
            case "getContext" -> contextWithoutRealm;
            default -> throw Fakes.unsupported(m);
        });
        Response rejected = check(new LockheadPasswordPolicyResource(noRealm, new PasswordCheckRateLimiter()), SECRET);
        assertEquals(401, rejected.getStatus());
        assertEquals("no-store", rejected.getHeaderString("Cache-Control"));
        assertEquals("unauthorized", ((Map<?, ?>) rejected.getEntity()).get("error"));
        assertFalse(String.valueOf(rejected.getEntity()).contains(SECRET));
    }

    @Test
    void checkWithoutLoginOrActionSessionIsUnauthorized() {
        FakeEnv env = new FakeEnv();
        env.user("ngocnb", "Bảo Ngọc", "Trần");
        LockheadPasswordPolicyResource resource = new LockheadPasswordPolicyResource(env.session,
                new PasswordCheckRateLimiter());

        Response rejected = check(resource, SECRET);

        assertEquals(401, rejected.getStatus());
        assertEquals("unauthorized", ((Map<?, ?>) rejected.getEntity()).get("error"));
        assertFalse(String.valueOf(rejected.getEntity()).contains(SECRET));
    }

    @Test
    void checkWithAuthenticationSessionEvaluatesRules() {
        FakeEnv env = loggedInEnv();
        LockheadPasswordPolicyResource resource = new LockheadPasswordPolicyResource(env.session,
                new PasswordCheckRateLimiter());

        Response nameRejected = check(resource, "Ngoc2024!!xyz");
        assertEquals(200, nameRejected.getStatus());
        assertEquals("no-store", nameRejected.getHeaderString("Cache-Control"));
        CheckResponse body = (CheckResponse) nameRejected.getEntity();
        assertFalse(body.valid());
        assertTrue(body.containsName());
        assertFalse(body.breached());
        assertTrue(body.lengthValid());
        assertTrue(body.failedRules().contains(NotNamePasswordPolicyProviderFactory.ID));

        Response accepted = check(resource, SECRET);
        assertEquals(200, accepted.getStatus());
        CheckResponse ok = (CheckResponse) accepted.getEntity();
        assertTrue(ok.valid());
        assertTrue(ok.failedRules().isEmpty());
    }

    @Test
    void checkWithUserSessionEvaluatesRules() {
        FakeEnv env = new FakeEnv();
        FakeUser user = env.user("ngocnb", "Bảo Ngọc", "Trần");
        env.userSessionAs(user);
        LockheadPasswordPolicyResource resource = new LockheadPasswordPolicyResource(env.session,
                new PasswordCheckRateLimiter());

        Response rejected = check(resource, "123456");

        assertEquals(200, rejected.getStatus());
        CheckResponse body = (CheckResponse) rejected.getEntity();
        assertFalse(body.valid());
        assertTrue(body.breached());
        assertFalse(body.lengthValid());
        assertTrue(body.failedRules().contains(BreachedPasswordPolicyProviderFactory.ID));
        assertTrue(body.failedRules().contains("length"));
    }

    @Test
    void checkEnforcesRateLimitPerSessionAndIp() {
        FakeEnv env = loggedInEnv();
        long[] clock = { 0L };
        PasswordCheckRateLimiter limiter = new PasswordCheckRateLimiter(2, 60_000L, () -> clock[0]);
        LockheadPasswordPolicyResource resource = new LockheadPasswordPolicyResource(env.session, limiter);

        assertEquals(200, check(resource, SECRET).getStatus());
        assertEquals(200, check(resource, SECRET).getStatus());

        Response limited = check(resource, SECRET);
        assertEquals(429, limited.getStatus());
        assertEquals("60", limited.getHeaderString("Retry-After"));
        assertEquals("no-store", limited.getHeaderString("Cache-Control"));
        assertEquals("rate_limit_exceeded", ((Map<?, ?>) limited.getEntity()).get("error"));
        assertFalse(String.valueOf(limited.getEntity()).contains(SECRET));

        clock[0] += 60_001L;
        assertEquals(200, check(resource, SECRET).getStatus());
    }

    @Test
    void rateLimitKeySeparatesIpAddresses() {
        FakeEnv env = loggedInEnv();
        long[] clock = { 0L };
        PasswordCheckRateLimiter limiter = new PasswordCheckRateLimiter(1, 60_000L, () -> clock[0]);
        LockheadPasswordPolicyResource resource = new LockheadPasswordPolicyResource(env.session, limiter);

        assertEquals(200, check(resource, SECRET).getStatus());
        assertEquals(429, check(resource, SECRET).getStatus());

        env.remoteAddr = "198.51.100.9";
        assertEquals(200, check(resource, SECRET).getStatus());
    }

    @Test
    void checkNeverEchoesOrLogsTheCandidatePassword() {
        FakeEnv env = loggedInEnv();
        LockheadPasswordPolicyResource resource = new LockheadPasswordPolicyResource(env.session,
                new PasswordCheckRateLimiter());
        String distinctive = "Zq9-So-Secret-Kestrel-2026";

        Response accepted = check(resource, distinctive);

        assertEquals(200, accepted.getStatus());
        assertNotNull(accepted.getEntity());
        assertFalse(String.valueOf(accepted.getEntity()).contains("So-Secret-Kestrel"));
        assertFalse(String.valueOf(accepted.getEntity()).contains(distinctive));
        assertEquals("CheckRequest[password=<redacted>]",
                new LockheadPasswordPolicyResource.CheckRequest(distinctive).toString());
    }
}
