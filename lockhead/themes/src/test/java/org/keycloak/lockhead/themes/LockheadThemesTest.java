package org.keycloak.lockhead.themes;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.StringWriter;
import java.net.URI;
import java.net.URISyntaxException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Properties;
import java.util.ServiceLoader;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import org.keycloak.lockhead.common.email.LockheadEmails;
import org.keycloak.theme.KeycloakSanitizerMethod;
import org.keycloak.theme.ThemeResourceProviderFactory;
import org.keycloak.theme.beans.LinkExpirationFormatterMethod;
import org.keycloak.theme.beans.MessageFormatterMethod;

import freemarker.cache.ClassTemplateLoader;
import freemarker.core.HTMLOutputFormat;
import freemarker.core.TemplateClassResolver;
import freemarker.template.Configuration;
import freemarker.template.Template;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class LockheadThemesTest {

    private static final String LOGIN_BASE = "theme/lockhead/login/";
    private static final String EMAIL_BASE = "theme/lockhead/email/";
    private static final Pattern CUSTOMER_BRAND_PATTERN = Pattern.compile(
            "(?i)(\\bmrc\\b|miracle|miraclegroup)");

    @Test
    void registersThemeProviderAndThemeDescriptor() throws IOException {
        LockheadThemeResourceProviderFactory factory = new LockheadThemeResourceProviderFactory();
        assertEquals("lockhead-themes", factory.getId());

        boolean discovered = Stream.of(ServiceLoader.load(ThemeResourceProviderFactory.class))
                .flatMap(Loader -> Loader.stream().map(ServiceLoader.Provider::get))
                .anyMatch(p -> "lockhead-themes".equals(p.getId()));
        assertTrue(discovered, "LockheadThemeResourceProviderFactory must be registered in META-INF/services");

        String themesJson = readResource("META-INF/keycloak-themes.json");
        assertTrue(themesJson.contains("\"lockhead\""));
        assertTrue(themesJson.contains("\"login\""));
        assertTrue(themesJson.contains("\"email\""));
    }

    @Test
    void loginThemeConfiguresLayoutBrandTokensAndAccessibility() throws IOException {
        Properties loginProps = loadProperties(LOGIN_BASE + "theme.properties");
        assertEquals("keycloak.v3", loginProps.getProperty("parent"));
        assertEquals("vi,en,km", loginProps.getProperty("locales"));
        assertTrue(loginProps.getProperty("styles", "").contains("css/lockhead.css"));
        assertNotNull(loginProps.getProperty("lockheadBrandName"));
        assertNotNull(loginProps.getProperty("lockheadBrandLogoUrl"));
        assertNotNull(loginProps.getProperty("lockheadPrimaryColor"));
        assertNotNull(loginProps.getProperty("lockheadFocusColor"));

        String css = readResource(LOGIN_BASE + "resources/css/lockhead.css");
        assertTrue(css.contains("--lockhead-brand-primary"), "CSS must define configurable brand primary token");
        assertTrue(css.contains("--lockhead-form-min-width: 26.25rem"), "Desktop form min-width must be 420px (26.25rem)");
        assertTrue(css.contains("--lockhead-form-max-width: 28.75rem"), "Desktop form max-width must be 460px (28.75rem)");
        assertTrue(css.contains("\"aside main\""), "Desktop layout must have left intro aside and right form main");
        assertTrue(css.contains(":focus-visible"), "CSS must provide keyboard focus-visible styles");
    }

    @Test
    void localeUrlBuilderPreservesAllRequestParametersAndReplacesLocale() {
        String initialUrl = "https://sso.example.org/realms/lockhead/protocol/openid-connect/auth"
                + "?response_type=code"
                + "&client_id=portal-web"
                + "&redirect_uri=https%3A%2F%2Fportal.example.org%2Fcallback"
                + "&state=st-98765"
                + "&code_challenge=E9Melhoa2OwvFrGMTJguCHaoeK1t8URWbuGJSstw-cM"
                + "&code_challenge_method=S256"
                + "#section";

        Map<String, String> switched = LockheadLocaleUrls.switchUrls(initialUrl);
        assertEquals(List.of("vi", "en", "km"), List.copyOf(switched.keySet()));

        for (String locale : LockheadThemes.SUPPORTED_LOCALES) {
            String url = switched.get(locale);
            assertTrue(url.contains("client_id=portal-web"), locale);
            assertTrue(url.contains("redirect_uri=https%3A%2F%2Fportal.example.org%2Fcallback"), locale);
            assertTrue(url.contains("state=st-98765"), locale);
            assertTrue(url.contains("code_challenge=E9Melhoa2OwvFrGMTJguCHaoeK1t8URWbuGJSstw-cM"), locale);
            assertTrue(url.contains("code_challenge_method=S256"), locale);
            assertTrue(url.contains("kc_locale=" + locale), locale);
            assertTrue(url.endsWith("#section"), locale);
        }

        // Replacing an existing kc_locale parameter keeps all other parameters and does not duplicate kc_locale
        String withVi = switched.get("vi");
        URI withKm = LockheadLocaleUrls.withLocale(URI.create(withVi), "km");
        String query = withKm.getRawQuery();
        assertTrue(query.contains("kc_locale=km"));
        assertFalse(query.contains("kc_locale=vi"));
        assertTrue(query.contains("client_id=portal-web"));
        assertTrue(query.contains("redirect_uri=https%3A%2F%2Fportal.example.org%2Fcallback"));
        assertTrue(query.contains("state=st-98765"));
        assertTrue(query.contains("code_challenge=E9Melhoa2OwvFrGMTJguCHaoeK1t8URWbuGJSstw-cM"));

        assertThrows(IllegalArgumentException.class, () -> LockheadLocaleUrls.withLocale(initialUrl, " "));
    }

    @Test
    void loginLayoutMacrosAndLanguageSelectorRenderInAllThreeLocales() throws Exception {
        Configuration cfg = createFreeMarkerConfig("/" + LOGIN_BASE);
        String requestUri = "/realms/lockhead/login-actions/authenticate"
                + "?client_id=app-client"
                + "&redirect_uri=https%3A%2F%2Fapp.example.org%2Fcb"
                + "&state=xyz123"
                + "&code_challenge=pkce-challenge-abc";

        Properties kmRawTextCheck = loadProperties(LOGIN_BASE + "messages/messages_km.properties");
        assertTrue(readResource(LOGIN_BASE + "messages/messages_km.properties").contains("review"),
                "Khmer login bundle must be marked for review");
        assertFalse(kmRawTextCheck.isEmpty());

        for (String langTag : LockheadThemes.SUPPORTED_LOCALES) {
            Locale locale = Locale.forLanguageTag(langTag);
            Properties messages = loadProperties(LOGIN_BASE + "messages/messages_" + langTag + ".properties");
            assertEquals("Tiếng Việt", messages.getProperty("locale_vi"));
            assertEquals("English", messages.getProperty("locale_en"));
            assertEquals("ភាសាខ្មែរ", messages.getProperty("locale_km"));

            Map<String, Object> model = new HashMap<>();
            model.put("msg", new MessageFormatterMethod(locale, messages));
            model.put("kcSanitize", new KeycloakSanitizerMethod());
            model.put("properties", loadProperties(LOGIN_BASE + "theme.properties"));
            model.put("realm", Map.of("displayNameHtml", "Lockhead SSO", "internationalizationEnabled", true));
            model.put("lang", langTag);
            model.put("requestUri", requestUri);
            model.put("locale", Map.of(
                    "currentLanguageTag", langTag,
                    "supported", List.of(
                            Map.of("languageTag", "vi", "label", messages.getProperty("locale_vi"),
                                    "url", LockheadLocaleUrls.withLocale(requestUri, "vi")),
                            Map.of("languageTag", "en", "label", messages.getProperty("locale_en"),
                                    "url", LockheadLocaleUrls.withLocale(requestUri, "en")),
                            Map.of("languageTag", "km", "label", messages.getProperty("locale_km"),
                                    "url", LockheadLocaleUrls.withLocale(requestUri, "km"))
                    )
            ));

            String rendered = renderInlineTemplate(cfg,
                    "<#import 'header.ftl' as h><#import 'aside.ftl' as a><#import 'footer.ftl' as f><#import 'language-selector.ftl' as ls>"
                            + "<@h.content/><@a.content/><@f.content/><@ls.select/>",
                    model);

            assertTrue(rendered.contains(HTMLOutputFormat.INSTANCE.escapePlainText(
                    messages.getProperty("lockheadIntroTitle"))), langTag);
            assertTrue(rendered.contains(HTMLOutputFormat.INSTANCE.escapePlainText(
                    messages.getProperty("lockheadMfaPolicyNotice"))), langTag);
            assertTrue(rendered.contains(HTMLOutputFormat.INSTANCE.escapePlainText(
                    messages.getProperty("lockheadFooterSecurityNote"))), langTag);
            assertTrue(rendered.contains("client_id=app-client"), langTag);
            assertTrue(rendered.contains("redirect_uri=https%3A%2F%2Fapp.example.org%2Fcb"), langTag);
            assertTrue(rendered.contains("state=xyz123"), langTag);
            assertTrue(rendered.contains("code_challenge=pkce-challenge-abc"), langTag);
            assertTrue(rendered.contains("kc_locale=vi"), langTag);
            assertTrue(rendered.contains("kc_locale=en"), langTag);
            assertTrue(rendered.contains("kc_locale=km"), langTag);
        }
    }

    @Test
    void everyNotificationEmailTemplateRendersInHtmlAndTextAcrossAllLocales() throws Exception {
        assertEquals(13, LockheadThemes.EMAIL_TEMPLATE_IDS.size());
        assertTrue(readResource(EMAIL_BASE + "messages/messages_km.properties").contains("review"),
                "Khmer email bundle must be marked for review");

        Configuration cfg = createFreeMarkerConfig("/" + EMAIL_BASE);

        for (String langTag : LockheadThemes.SUPPORTED_LOCALES) {
            Locale locale = Locale.forLanguageTag(langTag);
            Properties messages = loadProperties(EMAIL_BASE + "messages/messages_" + langTag + ".properties");

            for (String templateId : LockheadThemes.EMAIL_TEMPLATE_IDS) {
                String subjectKey = LockheadEmails.subjectKey(templateId);
                String bodyFile = LockheadEmails.bodyTemplate(templateId);

                String subjectPattern = messages.getProperty(subjectKey);
                assertNotNull(subjectPattern,
                        () -> "Missing subject key " + subjectKey + " in locale " + langTag);
                assertFalse(subjectPattern.isBlank(),
                        () -> "Blank subject key " + subjectKey + " in locale " + langTag);

                Map<String, Object> attrs = sampleEmailAttributes(locale, messages);
                String htmlOut = renderTemplateFile(cfg, "html/" + bodyFile, attrs);
                String textOut = renderTemplateFile(cfg, "text/" + bodyFile, attrs);

                assertFalse(htmlOut.isBlank(), "Empty HTML output for " + templateId + " (" + langTag + ")");
                assertFalse(textOut.isBlank(), "Empty text output for " + templateId + " (" + langTag + ")");
                assertTrue(htmlOut.contains("<html"), "HTML layout missing for " + templateId + " (" + langTag + ")");
                assertTrue(htmlOut.contains("Lockhead Enterprise"),
                        "Realm name missing in HTML for " + templateId + " (" + langTag + ")");
                assertTrue(textOut.contains("Lockhead Enterprise"),
                        "Realm name missing in text for " + templateId + " (" + langTag + ")");

                String unresolvedPrefix = subjectKey.substring(0, subjectKey.length() - "Subject".length());
                assertFalse(htmlOut.contains(unresolvedPrefix + "Body"),
                        "Unresolved message key in HTML for " + templateId + " (" + langTag + ")");
                assertFalse(textOut.contains(unresolvedPrefix + "Body"),
                        "Unresolved message key in text for " + templateId + " (" + langTag + ")");
            }
        }
    }

    @Test
    void noCustomerNamesOrDomainsInThemeFiles() throws IOException, URISyntaxException {
        Path themeRoot = Path.of(getClass().getClassLoader().getResource("theme/lockhead").toURI());
        Set<String> textExtensions = Set.of(".properties", ".ftl", ".css", ".js", ".svg", ".html", ".json");

        try (Stream<Path> walk = Files.walk(themeRoot)) {
            List<Path> files = walk.filter(Files::isRegularFile).toList();
            assertFalse(files.isEmpty(), "Expected theme files under theme/lockhead");

            for (Path file : files) {
                String fileName = file.getFileName().toString();
                if (textExtensions.stream().anyMatch(fileName::endsWith)) {
                    String content = Files.readString(file, StandardCharsets.UTF_8);
                    assertFalse(CUSTOMER_BRAND_PATTERN.matcher(content).find(),
                            () -> "Customer branding found in theme file: " + themeRoot.relativize(file));
                }
            }
        }
    }

    private static Map<String, Object> sampleEmailAttributes(Locale locale, Properties messages) throws IOException {
        Map<String, Object> attrs = new HashMap<>();
        attrs.put("locale", locale);
        attrs.put("ltr", true);
        attrs.put("msg", new MessageFormatterMethod(locale, messages));
        attrs.put("kcSanitize", new KeycloakSanitizerMethod());
        attrs.put("properties", loadProperties(EMAIL_BASE + "theme.properties"));
        attrs.put("realmName", "Lockhead Enterprise");
        attrs.put("subject", "Lockhead Notification");
        attrs.put("user", Map.of("username", "staff.user", "email", "staff.user@example.org"));
        attrs.put("username", "staff.user");
        attrs.put("link", "https://sso.example.org/realms/lockhead/action-link");
        attrs.put("activationLink", "https://sso.example.org/realms/lockhead/activate");
        attrs.put("protectLink", "https://sso.example.org/realms/lockhead/protect");
        attrs.put("resetLink", "https://sso.example.org/realms/lockhead/reset");
        attrs.put("alertLink", "https://sso.example.org/admin/lockhead/alerts/1");
        attrs.put("adminLink", "https://sso.example.org/admin/lockhead/users/1");
        attrs.put("rotateLink", "https://sso.example.org/admin/lockhead/clients/1");
        attrs.put("accountLink", "https://sso.example.org/realms/lockhead/account");
        attrs.put("approvalLink", "https://sso.example.org/admin/lockhead/approvals/1");
        attrs.put("linkExpiration", 15L);
        attrs.put("linkExpirationFormatter", new LinkExpirationFormatterMethod(messages, locale));
        attrs.put("expirationHours", 72);
        attrs.put("timestamp", "07/12/2026 10:15");
        attrs.put("ipAddress", "203.0.xxx.xxx");
        attrs.put("device", "Chrome on macOS");
        attrs.put("location", "Ho Chi Minh City, VN");
        attrs.put("credentialType", "Passkey");
        attrs.put("action", "registered");
        attrs.put("unlockTime", "07/12/2026 10:30");
        attrs.put("referenceCode", "LK-1015-4821");
        attrs.put("rule", "R-01 Impossible travel");
        attrs.put("severity", "HIGH");
        attrs.put("targetUser", "staff.user");
        attrs.put("reason", "Mandatory security verification");
        attrs.put("contractorUsername", "ctv.nguyenan");
        attrs.put("expiryDate", "21/12/2026");
        attrs.put("clientId", "svc-billing");
        attrs.put("requestType", "Client registration");
        attrs.put("status", "PENDING");
        attrs.put("requester", "admin.one");
        return attrs;
    }

    private static Configuration createFreeMarkerConfig(String basePackagePath) {
        Configuration cfg = new Configuration(Configuration.VERSION_2_3_32);
        cfg.setDefaultEncoding("UTF-8");
        cfg.setOutputFormat(HTMLOutputFormat.INSTANCE);
        cfg.setNewBuiltinClassResolver(TemplateClassResolver.ALLOWS_NOTHING_RESOLVER);
        cfg.setTemplateLoader(new ClassTemplateLoader(LockheadThemesTest.class, basePackagePath));
        return cfg;
    }

    private static String renderTemplateFile(Configuration cfg, String templatePath, Map<String, Object> model)
            throws Exception {
        Template template = cfg.getTemplate(templatePath, "UTF-8");
        StringWriter out = new StringWriter();
        template.process(model, out);
        return out.toString();
    }

    private static String renderInlineTemplate(Configuration cfg, String source, Map<String, Object> model)
            throws Exception {
        Template template = new Template("inline.ftl", source, cfg);
        StringWriter out = new StringWriter();
        template.process(model, out);
        return out.toString();
    }

    private static Properties loadProperties(String resourcePath) throws IOException {
        Properties props = new Properties();
        try (InputStream is = LockheadThemesTest.class.getClassLoader().getResourceAsStream(resourcePath)) {
            assertNotNull(is, "Missing classpath resource: " + resourcePath);
            try (InputStreamReader reader = new InputStreamReader(is, StandardCharsets.UTF_8)) {
                props.load(reader);
            }
        }
        return props;
    }

    private static String readResource(String resourcePath) throws IOException {
        try (InputStream is = LockheadThemesTest.class.getClassLoader().getResourceAsStream(resourcePath)) {
            assertNotNull(is, "Missing classpath resource: " + resourcePath);
            return new String(is.readAllBytes(), StandardCharsets.UTF_8);
        }
    }
}
