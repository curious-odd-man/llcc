package com.github.curiousoddman.llc.core.policy;

import com.github.curiousoddman.llc.core.config.OverrideConfig;
import com.github.curiousoddman.llc.core.spdx.DefaultSpdxExpressionParser;
import com.github.curiousoddman.llc.core.spdx.SpdxExpressionParser;
import com.github.curiousoddman.llc.core.spdx.SpdxExpressionSyntaxException;
import org.yaml.snakeyaml.Yaml;
import org.yaml.snakeyaml.error.YAMLException;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * Parses a {@code licenses.yml} policy document (requirements.md §6.4,
 * §6.6; requirements-policy-packs.md §8 aliases) into a validated
 * {@link Policy}, using SnakeYAML (prompt1.md §4) for the YAML layer.
 *
 * <p>Recognized top-level keys — everything else is a validation error, to
 * catch typos (e.g. {@code denny:}) at load time rather than silently
 * ignoring them:
 * <pre>{@code
 * projectLicense: Apache-2.0
 *
 * allow:
 *   - Apache-2.0
 *   - MIT
 *
 * deny:
 *   - GPL-3.0
 *
 * warn:
 *   - LGPL-3.0
 *
 * unknown: fail
 *
 * overrides:
 *   org.foo:legacy-lib:
 *     license: Apache-2.0
 *   org.bar:broken-lib:
 *     ignore: true
 *
 * aliases:
 *   Apache License 2.0: Apache-2.0
 * }</pre>
 *
 * <p>Every entry in {@code projectLicense}, {@code allow}, {@code deny},
 * {@code warn}, and the {@code aliases} target is validated as a
 * syntactically valid SPDX expression via {@link SpdxExpressionParser} —
 * this reuses the Phase 2 parser purely for validation; {@link Policy}
 * still stores the raw strings, since matching them against a discovered
 * license is the Phase 4 evaluation engine's job.
 */
public final class YamlPolicyLoader implements PolicyLoader {

    private static final Set<String> ALLOWED_TOP_LEVEL_KEYS = new LinkedHashSet<>(Arrays.asList(
            "projectLicense", "allow", "deny", "warn", "unknown", "overrides", "aliases"
    ));

    private final SpdxExpressionParser spdxParser;

    public YamlPolicyLoader() {
        this(new DefaultSpdxExpressionParser());
    }

    public YamlPolicyLoader(SpdxExpressionParser spdxParser) {
        this.spdxParser = Objects.requireNonNull(spdxParser, "spdxParser must not be null");
    }

    @Override
    public Policy load(Path policyFile) {
        Objects.requireNonNull(policyFile, "policyFile must not be null");
        String content;
        try {
            content = Files.readString(policyFile);
        } catch (NoSuchFileException e) {
            throw new PolicyLoadException("Policy file does not exist: " + policyFile, e);
        } catch (IOException e) {
            throw new PolicyLoadException("Could not read policy file: " + policyFile, e);
        }
        return loadFromString(content, policyFile.toString());
    }

    @Override
    public Policy loadFromString(String yamlContent, String sourceDescription) {
        Objects.requireNonNull(yamlContent, "yamlContent must not be null");
        Objects.requireNonNull(sourceDescription, "sourceDescription must not be null");

        Object root;
        try {
            root = new Yaml().load(yamlContent);
        } catch (YAMLException e) {
            throw new PolicyLoadException("Malformed YAML in " + sourceDescription + ": " + e.getMessage(), e);
        }

        if (root == null) {
            // An empty document is a legitimate, if unusual, empty policy:
            // everything falls through to the default unknown action.
            return Policy.builder()
                         .build();
        }
        if (!(root instanceof Map)) {
            throw new PolicyValidationException(sourceDescription, List.of(
                    "The policy document must be a YAML mapping at the top level, but was " + describeType(root)));
        }

        List<String>   errors   = new ArrayList<>();
        Map<?, ?>      document = (Map<?, ?>) root;
        Policy.Builder builder  = Policy.builder();

        checkForUnknownKeys(document, errors);
        readProjectLicense(document, errors, builder);
        readLicenseList(document, "allow", errors, builder::allow);
        readLicenseList(document, "deny", errors, builder::deny);
        readLicenseList(document, "warn", errors, builder::warn);
        readUnknownAction(document, errors, builder);
        readOverrides(document, errors, builder);
        readAliases(document, errors, builder);

        if (!errors.isEmpty()) {
            throw new PolicyValidationException(sourceDescription, errors);
        }
        return builder.build();
    }

    private void checkForUnknownKeys(Map<?, ?> document, List<String> errors) {
        for (Object key : document.keySet()) {
            if (!(key instanceof String)) {
                errors.add("Top-level policy keys must be strings, but found " + describeType(key));
            } else if (!ALLOWED_TOP_LEVEL_KEYS.contains(key)) {
                errors.add("Unknown policy key '" + key + "'. Supported keys: " + String.join(", ", ALLOWED_TOP_LEVEL_KEYS));
            }
        }
    }

    private void readProjectLicense(Map<?, ?> document, List<String> errors, Policy.Builder builder) {
        if (!document.containsKey("projectLicense")) {
            return;
        }
        Object value = document.get("projectLicense");
        if (!(value instanceof String) || ((String) value).trim()
                                                          .isEmpty()) {
            errors.add("'projectLicense' must be a non-empty string, but was " + describeType(value));
            return;
        }
        String license = ((String) value).trim();
        validateSpdxSyntax(license, "projectLicense", errors);
        builder.projectLicense(license);
    }

    private void readLicenseList(Map<?, ?> document, String key, List<String> errors, java.util.function.Consumer<List<String>> setter) {
        if (!document.containsKey(key)) {
            return;
        }
        Object value = document.get(key);
        if (!(value instanceof List)) {
            errors.add("'" + key + "' must be a list of license identifiers, but was " + describeType(value));
            return;
        }
        List<?>      rawList = (List<?>) value;
        List<String> entries = new ArrayList<>();
        for (int i = 0; i < rawList.size(); i++) {
            Object entry = rawList.get(i);
            if (!(entry instanceof String) || ((String) entry).trim()
                                                              .isEmpty()) {
                errors.add("'" + key + "[" + i + "]' must be a non-empty string, but was " + describeType(entry));
                continue;
            }
            String identifier = ((String) entry).trim();
            validateSpdxSyntax(identifier, key + "[" + i + "]", errors);
            entries.add(identifier);
        }
        setter.accept(entries);
    }

    private void readUnknownAction(Map<?, ?> document, List<String> errors, Policy.Builder builder) {
        if (!document.containsKey("unknown")) {
            return;
        }
        Object value = document.get("unknown");
        if (!(value instanceof String)) {
            errors.add("'unknown' must be a plain string (e.g. 'unknown: fail'), but was " + describeType(value));
            return;
        }
        try {
            builder.unknownAction(UnknownLicenseAction.fromYaml((String) value));
        } catch (IllegalArgumentException e) {
            errors.add("'unknown' " + e.getMessage());
        }
    }

    private void readOverrides(Map<?, ?> document, List<String> errors, Policy.Builder builder) {
        if (!document.containsKey("overrides")) {
            return;
        }
        Object value = document.get("overrides");
        if (!(value instanceof Map)) {
            errors.add("'overrides' must be a mapping keyed by 'group:artifact', but was " + describeType(value));
            return;
        }
        Map<String, OverrideConfig> overrides = new LinkedHashMap<>();
        for (Map.Entry<?, ?> entry : ((Map<?, ?>) value).entrySet()) {
            Object rawKey = entry.getKey();
            if (!(rawKey instanceof String) || !isValidGroupArtifactKey((String) rawKey)) {
                errors.add("Override key '" + rawKey + "' must be in 'group:artifact' form (e.g. 'org.foo:legacy-lib')");
                continue;
            }
            String ga         = (String) rawKey;
            Object entryValue = entry.getValue();
            if (!(entryValue instanceof Map)) {
                errors.add("Override for '" + ga + "' must be a mapping with 'license' or 'ignore', but was " + describeType(entryValue));
                continue;
            }
            OverrideConfig override = readOverrideEntry(ga, (Map<?, ?>) entryValue, errors);
            if (override != null) {
                overrides.put(ga, override);
            }
        }
        builder.overrides(overrides);
    }

    private OverrideConfig readOverrideEntry(String ga, Map<?, ?> entryMap, List<String> errors) {
        Object  licenseValue = entryMap.get("license");
        Object  ignoreValue  = entryMap.get("ignore");
        boolean ignore       = Boolean.TRUE.equals(ignoreValue);

        if (licenseValue != null && ignore) {
            errors.add("Override for '" + ga + "' cannot set both 'license' and 'ignore: true'");
            return null;
        }
        if (licenseValue != null) {
            if (!(licenseValue instanceof String) || ((String) licenseValue).trim()
                                                                            .isEmpty()) {
                errors.add("Override 'license' for '" + ga + "' must be a non-empty string, but was " + describeType(licenseValue));
                return null;
            }
            return OverrideConfig.license(((String) licenseValue).trim());
        }
        if (ignore) {
            return OverrideConfig.ignore();
        }
        errors.add("Override for '" + ga + "' must set either 'license: <id>' or 'ignore: true'");
        return null;
    }

    private void readAliases(Map<?, ?> document, List<String> errors, Policy.Builder builder) {
        if (!document.containsKey("aliases")) {
            return;
        }
        Object value = document.get("aliases");
        if (!(value instanceof Map)) {
            errors.add("'aliases' must be a mapping of label to SPDX identifier, but was " + describeType(value));
            return;
        }
        Map<String, String> aliases = new LinkedHashMap<>();
        for (Map.Entry<?, ?> entry : ((Map<?, ?>) value).entrySet()) {
            Object rawKey   = entry.getKey();
            Object rawValue = entry.getValue();
            if (!(rawKey instanceof String) || ((String) rawKey).trim()
                                                                .isEmpty()) {
                errors.add("Alias key '" + rawKey + "' must be a non-empty string");
                continue;
            }
            if (!(rawValue instanceof String) || ((String) rawValue).trim()
                                                                    .isEmpty()) {
                errors.add("Alias target for '" + rawKey + "' must be a non-empty string, but was " + describeType(rawValue));
                continue;
            }
            String label  = (String) rawKey;
            String target = ((String) rawValue).trim();
            validateSpdxSyntax(target, "aliases['" + label + "']", errors);
            aliases.put(label, target);
        }
        builder.aliases(aliases);
    }

    private void validateSpdxSyntax(String expression, String context, List<String> errors) {
        try {
            spdxParser.parse(expression);
        } catch (SpdxExpressionSyntaxException e) {
            errors.add("'" + context + "' ('" + expression + "') is not a valid SPDX license expression: " + e.getMessage());
        }
    }

    private static boolean isValidGroupArtifactKey(String key) {
        int colon = key.indexOf(':');
        if (colon <= 0 || colon != key.lastIndexOf(':') || colon == key.length() - 1) {
            return false;
        }
        return !key.substring(0, colon)
                   .trim()
                   .isEmpty() && !key.substring(colon + 1)
                                     .trim()
                                     .isEmpty();
    }

    private static String describeType(Object value) {
        if (value == null) {
            return "null";
        }
        if (value instanceof List) {
            return "a list";
        }
        if (value instanceof Map) {
            return "a mapping";
        }
        if (value instanceof Boolean) {
            return "a boolean";
        }
        if (value instanceof Number) {
            return "a number";
        }
        return "'" + value + "'";
    }
}
