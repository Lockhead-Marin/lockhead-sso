package org.keycloak.lockhead.themes;

import java.net.URI;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Builds locale-switching URLs that preserve all existing OIDC and login request query parameters
 * ({@code client_id}, {@code redirect_uri}, {@code state}, {@code code_challenge}, etc., FR-SSO-01.10)
 * while setting or replacing {@code kc_locale}.
 */
public final class LockheadLocaleUrls {

    public static final String LOCALE_PARAM = "kc_locale";

    private LockheadLocaleUrls() {
    }

    /**
     * Returns a copy of {@code requestUri} with {@code kc_locale} set to {@code locale}, preserving
     * every other query parameter and its raw URL encoding in order.
     */
    public static String withLocale(String requestUri, String locale) {
        Objects.requireNonNull(requestUri, "requestUri must not be null");
        String checkedLocale = checkedLocale(locale);

        int fragmentIdx = requestUri.indexOf('#');
        String fragment = fragmentIdx >= 0 ? requestUri.substring(fragmentIdx) : "";
        String withoutFragment = fragmentIdx >= 0 ? requestUri.substring(0, fragmentIdx) : requestUri;

        int queryIdx = withoutFragment.indexOf('?');
        String basePath = queryIdx >= 0 ? withoutFragment.substring(0, queryIdx) : withoutFragment;
        String rawQuery = queryIdx >= 0 ? withoutFragment.substring(queryIdx + 1) : "";

        List<String> updatedParams = new ArrayList<>();
        boolean replaced = false;
        String encodedLocaleParam = LOCALE_PARAM + "=" + URLEncoder.encode(checkedLocale, StandardCharsets.UTF_8);

        if (!rawQuery.isEmpty()) {
            for (String pair : rawQuery.split("&", -1)) {
                if (pair.isEmpty()) {
                    continue;
                }
                int eqIdx = pair.indexOf('=');
                String name = eqIdx >= 0 ? pair.substring(0, eqIdx) : pair;
                if (LOCALE_PARAM.equals(name)) {
                    if (!replaced) {
                        updatedParams.add(encodedLocaleParam);
                        replaced = true;
                    }
                } else {
                    updatedParams.add(pair);
                }
            }
        }

        if (!replaced) {
            updatedParams.add(encodedLocaleParam);
        }

        return basePath + "?" + String.join("&", updatedParams) + fragment;
    }

    /**
     * Returns a copy of {@code requestUri} with {@code kc_locale} set to {@code locale}, preserving
     * every other query parameter in order.
     */
    public static URI withLocale(URI requestUri, String locale) {
        Objects.requireNonNull(requestUri, "requestUri must not be null");
        return URI.create(withLocale(requestUri.toString(), locale));
    }

    /**
     * Builds locale-switching URLs for all supported Lockhead locales ({@code vi}, {@code en}, {@code km})
     * in order, preserving all request query parameters.
     */
    public static Map<String, String> switchUrls(String requestUri) {
        Map<String, String> urls = new LinkedHashMap<>();
        for (String locale : LockheadThemes.SUPPORTED_LOCALES) {
            urls.put(locale, withLocale(requestUri, locale));
        }
        return Collections.unmodifiableMap(urls);
    }

    private static String checkedLocale(String locale) {
        if (locale == null || locale.isBlank()) {
            throw new IllegalArgumentException("Locale must not be blank");
        }
        return locale.trim();
    }
}
