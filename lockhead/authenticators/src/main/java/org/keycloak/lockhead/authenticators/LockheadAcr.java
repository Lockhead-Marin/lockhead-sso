package org.keycloak.lockhead.authenticators;

import java.util.Map;

import org.keycloak.models.ClientModel;
import org.keycloak.models.RealmModel;
import org.keycloak.protocol.oidc.utils.AcrUtils;

/**
 * Lockhead authentication levels (lockhead/wiki/realm-design.md, "Authentication levels").
 * The realm attribute {@code acr.loa.map} maps them to Keycloak levels of authentication.
 */
public final class LockheadAcr {

    /** Password only; internal intermediate step, never enough for a client. */
    public static final String PWD = "lockhead-pwd";
    /** Password plus a second factor. */
    public static final String MFA = "lockhead-mfa";
    /** Passkey or FIDO2 security key (phishing-resistant). */
    public static final String PHR = "lockhead-phr";

    private LockheadAcr() {
    }

    /**
     * Level of authentication of an ACR value: from the client's or realm's ACR-to-LoA map, or the value itself if it is a number.
     *
     * @return the level, or {@code null} if the value is neither mapped nor a number
     */
    public static Integer levelOf(String acr, ClientModel client, RealmModel realm) {
        if (acr == null || acr.isBlank()) {
            return null;
        }
        Map<String, Integer> map = client != null ? AcrUtils.getAcrLoaMap(client) : AcrUtils.getAcrLoaMap(realm);
        Integer level = map.get(acr.trim());
        if (level != null) {
            return level;
        }
        try {
            return Integer.valueOf(acr.trim());
        } catch (NumberFormatException e) {
            return null;
        }
    }
}
