package org.keycloak.lockhead.tests.authenticators;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.keycloak.representations.idm.RealmRepresentation;
import org.keycloak.util.JsonSerialization;

import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.yaml.snakeyaml.Yaml;

/**
 * Reads files of lockhead/realm-config the way keycloak-config-cli does, so the tests run the flow as configured there.
 */
final class RealmConfigFiles {

    private static final Pattern ENV = Pattern.compile("\\$\\(env:([A-Za-z0-9_]+)(?::-([^)]*))?\\)");
    private static final Path ROOT = Path.of(System.getProperty("lockhead.realmConfig", "../realm-config"));
    private static final ObjectMapper MAPPER = JsonSerialization.mapper.copy().configure(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES, false);

    private RealmConfigFiles() {
    }

    /**
     * @param file path below lockhead/realm-config, for example {@code flows/10-browser-lockhead.yaml}
     * @param env values for {@code $(env:NAME)}; a missing value falls back to the default in the file
     */
    static RealmRepresentation load(String file, Map<String, String> env) {
        try {
            String yaml = substitute(Files.readString(ROOT.resolve(file)), env);
            Object tree = new Yaml().load(yaml);
            return MAPPER.convertValue(tree, RealmRepresentation.class);
        } catch (IOException e) {
            throw new IllegalStateException("Cannot read realm-config file " + ROOT.resolve(file).toAbsolutePath(), e);
        }
    }

    private static String substitute(String text, Map<String, String> env) {
        Matcher m = ENV.matcher(text);
        StringBuilder out = new StringBuilder();
        while (m.find()) {
            String value = env.containsKey(m.group(1)) ? env.get(m.group(1)) : m.group(2);
            if (value == null) {
                throw new IllegalStateException("No value for $(env:" + m.group(1) + ")");
            }
            m.appendReplacement(out, Matcher.quoteReplacement(value));
        }
        m.appendTail(out);
        return out.toString();
    }
}
