package com.github.curiousoddman.llc.core.policypack;

import com.github.curiousoddman.llc.core.policy.UnknownLicenseAction;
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
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * Parses a Policy Pack YAML document (requirements-policy-packs.md §5, §7,
 * §9, §10, §11) into a validated, as-yet-unresolved {@link PolicyPack},
 * using SnakeYAML for the YAML layer — same tooling and validation style as
 * {@code core.policy.YamlPolicyLoader} and
 * {@code core.knowledgepack.YamlKnowledgePackLoader}.
 *
 * <p>Recognized top-level keys — everything else is a validation error, to
 * catch typos at load time rather than silently ignoring them:
 * <pre>{@code
 * id: apache-2.0
 *
 * name: Apache License 2.0
 *
 * version: 1
 *
 * description: Default compatibility policy for Apache-2.0 projects.
 *
 * extends: some-parent-pack
 *
 * licenses:
 *   Apache-2.0:
 *     action: allow
 *     reason: >
 *       Apache-2.0 is classified as compatible by this policy.
 *
 *   GPL-3.0:
 *     action: deny
 *     reason: >
 *       GPL-3.0 is prohibited by this policy because distribution
 *       requirements conflict with organization guidelines.
 *
 * unknown:
 *   action: warn
 *
 * aliases:
 *   Apache License 2.0: Apache-2.0
 * }</pre>
 *
 * <p>Every SPDX-shaped identifier this loader encounters — {@code licenses}
 * keys, the {@code extends} value, and {@code aliases} targets — is
 * validated for syntax via the existing {@link SpdxExpressionParser}
 * (reusing the Phase 2 parser, not reimplementing it). For {@code extends},
 * this is purely a generic "is this a well-formed identifier" check reused
 * for convenience — a pack id like {@code apache-2.0} isn't actually an
 * SPDX license, but it's shaped like one, and the parser doesn't validate
 * against a known-license whitelist (so custom labels like the §11 example's
 * {@code Internal-Approved} licenses key still pass, too).
 *
 * <p>Only the flat {@code licenses: {ID: {action, reason}}} rule form is
 * implemented here — see {@link PolicyPack}'s javadoc for the deferred
 * "advanced policies" conditional-rules scope note.
 */
public final class YamlPolicyPackLoader implements PolicyPackLoader {

    private static final Set<String> ALLOWED_TOP_LEVEL_KEYS = new LinkedHashSet<>(Arrays.asList(
            "id", "name", "version", "description", "extends", "licenses", "unknown", "aliases"
    ));

    private static final Set<String> ALLOWED_RULE_KEYS = new LinkedHashSet<>(Arrays.asList(
            "action", "reason"
    ));

    private final SpdxExpressionParser spdxParser;

    public YamlPolicyPackLoader() {
        this(new DefaultSpdxExpressionParser());
    }

    public YamlPolicyPackLoader(SpdxExpressionParser spdxParser) {
        this.spdxParser = Objects.requireNonNull(spdxParser, "spdxParser must not be null");
    }

    @Override
    public PolicyPack load(Path packFile) {
        Objects.requireNonNull(packFile, "packFile must not be null");
        String content;
        try {
            content = Files.readString(packFile);
        } catch (NoSuchFileException e) {
            throw new PolicyPackLoadException("Policy pack file does not exist: " + packFile, e);
        } catch (IOException e) {
            throw new PolicyPackLoadException("Could not read policy pack file: " + packFile, e);
        }
        return loadFromString(content, packFile.toString());
    }

    @Override
    public PolicyPack loadFromString(String yamlContent, String sourceDescription) {
        Objects.requireNonNull(yamlContent, "yamlContent must not be null");
        Objects.requireNonNull(sourceDescription, "sourceDescription must not be null");

        Object root;
        try {
            root = new Yaml().load(yamlContent);
        } catch (YAMLException e) {
            throw new PolicyPackLoadException("Malformed YAML in " + sourceDescription + ": " + e.getMessage(), e);
        }

        if (root == null) {
            // An empty document is a legitimate, if unusual, empty pack.
            return PolicyPack.builder()
                             .build();
        }
        if (!(root instanceof Map)) {
            throw new PolicyPackValidationException(sourceDescription, List.of(
                    "The policy pack document must be a YAML mapping at the top level, but was " + describeType(root)));
        }

        List<String>       errors   = new ArrayList<>();
        Map<?, ?>          document = (Map<?, ?>) root;
        PolicyPack.Builder builder  = PolicyPack.builder();

        checkForUnknownKeys(document, errors);
        readId(document, errors, builder);
        readName(document, errors, builder);
        readVersion(document, errors, builder);
        readDescription(document, errors, builder);
        readExtends(document, errors, builder);
        readLicenses(document, errors, builder);
        readUnknown(document, errors, builder);
        readAliases(document, errors, builder);

        if (!errors.isEmpty()) {
            throw new PolicyPackValidationException(sourceDescription, errors);
        }
        return builder.build();
    }

    private void checkForUnknownKeys(Map<?, ?> document, List<String> errors) {
        for (Object key : document.keySet()) {
            if (!(key instanceof String)) {
                errors.add("Top-level policy pack keys must be strings, but found " + describeType(key));
            } else if (!ALLOWED_TOP_LEVEL_KEYS.contains(key)) {
                errors.add("Unknown policy pack key '" + key + "'. Supported keys: " + String.join(", ", ALLOWED_TOP_LEVEL_KEYS));
            }
        }
    }

    private void readId(Map<?, ?> document, List<String> errors, PolicyPack.Builder builder) {
        if (!document.containsKey("id")) {
            return;
        }
        Object value = document.get("id");
        if (!(value instanceof String) || ((String) value).trim()
                                                          .isEmpty()) {
            errors.add("'id' must be a non-empty string, but was " + describeType(value));
            return;
        }
        builder.id(((String) value).trim());
    }

    private void readName(Map<?, ?> document, List<String> errors, PolicyPack.Builder builder) {
        if (!document.containsKey("name")) {
            return;
        }
        Object value = document.get("name");
        if (!(value instanceof String) || ((String) value).trim()
                                                          .isEmpty()) {
            errors.add("'name' must be a non-empty string, but was " + describeType(value));
            return;
        }
        builder.name(((String) value).trim());
    }

    private void readVersion(Map<?, ?> document, List<String> errors, PolicyPack.Builder builder) {
        if (!document.containsKey("version")) {
            return;
        }
        Object value = document.get("version");
        // Deliberately strict: only a whole number (SnakeYAML surfaces
        // `version: 1` as a Long/Integer), never a String, never a
        // fractional Double/Float — semver-shaped values like "1.0.0"
        // belong in the distribution path (Phase 19), not this field.
        if (!(value instanceof Integer) && !(value instanceof Long)) {
            errors.add("'version' must be a plain integer (e.g. 'version: 1'), not semver — semver identifies a "
                    + "distribution of a pack and belongs in its distribution path/coordinates instead, but was "
                    + describeType(value));
            return;
        }
        long asLong = ((Number) value).longValue();
        if (asLong < Integer.MIN_VALUE || asLong > Integer.MAX_VALUE) {
            errors.add("'version' must fit in a 32-bit integer, but was " + value);
            return;
        }
        builder.version((int) asLong);
    }

    private void readDescription(Map<?, ?> document, List<String> errors, PolicyPack.Builder builder) {
        if (!document.containsKey("description")) {
            return;
        }
        Object value = document.get("description");
        if (!(value instanceof String) || ((String) value).trim()
                                                          .isEmpty()) {
            errors.add("'description' must be a non-empty string, but was " + describeType(value));
            return;
        }
        builder.description(((String) value).trim());
    }

    private void readExtends(Map<?, ?> document, List<String> errors, PolicyPack.Builder builder) {
        if (!document.containsKey("extends")) {
            return;
        }
        Object value = document.get("extends");
        if (!(value instanceof String) || ((String) value).trim()
                                                          .isEmpty()) {
            errors.add("'extends' must be a non-empty string naming a parent policy pack id, but was " + describeType(value));
            return;
        }
        String parentId = ((String) value).trim();
        validateSpdxSyntax(parentId, "extends", errors);
        builder.extendsId(parentId);
    }

    private void readLicenses(Map<?, ?> document, List<String> errors, PolicyPack.Builder builder) {
        if (!document.containsKey("licenses")) {
            return;
        }
        Object value = document.get("licenses");
        if (!(value instanceof Map)) {
            errors.add("'licenses' must be a mapping keyed by license identifier, but was " + describeType(value));
            return;
        }
        Map<String, LicenseRule> licenses = new LinkedHashMap<>();
        for (Map.Entry<?, ?> entry : ((Map<?, ?>) value).entrySet()) {
            Object rawKey = entry.getKey();
            if (!(rawKey instanceof String) || ((String) rawKey).trim()
                                                                .isEmpty()) {
                errors.add("License key '" + rawKey + "' must be a non-empty string");
                continue;
            }
            String licenseId = (String) rawKey;
            validateSpdxSyntax(licenseId, "licenses['" + licenseId + "']", errors);

            Object entryValue = entry.getValue();
            if (!(entryValue instanceof Map)) {
                errors.add("'licenses['" + licenseId + "']' must be a mapping with 'action' and 'reason' keys, but was " + describeType(entryValue));
                continue;
            }
            LicenseRule rule = readLicenseRule(licenseId, (Map<?, ?>) entryValue, errors);
            if (rule != null) {
                licenses.put(licenseId, rule);
            }
        }
        builder.licenses(licenses);
    }

    private LicenseRule readLicenseRule(String licenseId, Map<?, ?> ruleMap, List<String> errors) {
        for (Object key : ruleMap.keySet()) {
            if (!(key instanceof String) || !ALLOWED_RULE_KEYS.contains(key)) {
                errors.add("Unknown key '" + key + "' in 'licenses['" + licenseId + "']'. Supported keys: "
                        + String.join(", ", ALLOWED_RULE_KEYS));
            }
        }

        Decision action = null;
        boolean  ok     = true;

        Object actionValue = ruleMap.get("action");
        if (actionValue == null) {
            errors.add("'licenses['" + licenseId + "'].action' is required");
            ok = false;
        } else if (!(actionValue instanceof String)) {
            errors.add("'licenses['" + licenseId + "'].action' must be a string, but was " + describeType(actionValue));
            ok = false;
        } else {
            try {
                action = Decision.fromYaml((String) actionValue);
            } catch (IllegalArgumentException e) {
                errors.add("'licenses['" + licenseId + "'].action' " + e.getMessage());
                ok = false;
            }
        }

        String reason      = null;
        Object reasonValue = ruleMap.get("reason");
        if (reasonValue == null) {
            errors.add("'licenses['" + licenseId + "'].reason' is required — each rule must explain its decision "
                    + "(requirements-policy-packs.md §7)");
            ok = false;
        } else if (!(reasonValue instanceof String) || ((String) reasonValue).trim()
                                                                             .isEmpty()) {
            errors.add("'licenses['" + licenseId + "'].reason' must be a non-empty string, but was " + describeType(reasonValue));
            ok = false;
        } else {
            reason = ((String) reasonValue).trim();
        }

        return ok ? LicenseRule.of(action, reason) : null;
    }

    private void readUnknown(Map<?, ?> document, List<String> errors, PolicyPack.Builder builder) {
        if (!document.containsKey("unknown")) {
            return;
        }
        Object value = document.get("unknown");
        if (!(value instanceof Map)) {
            errors.add("'unknown' must be a mapping with an 'action' key (e.g. 'unknown: {action: warn}'), but was " + describeType(value));
            return;
        }
        Object actionValue = ((Map<?, ?>) value).get("action");
        if (!(actionValue instanceof String)) {
            errors.add("'unknown.action' must be a string, but was " + describeType(actionValue));
            return;
        }
        try {
            builder.unknown(parseUnknownAction((String) actionValue));
        } catch (IllegalArgumentException e) {
            errors.add("'unknown.action' " + e.getMessage());
        }
    }

    /**
     * Parses the Policy Pack {@code unknown.action} vocabulary — deliberately
     * distinct from {@code UnknownLicenseAction.fromYaml}, which uses flat
     * {@code core.policy.Policy}'s {@code fail}/{@code warn}/{@code allow}/
     * {@code unknown} vocabulary. requirements-policy-packs.md §9 only lists
     * {@code allow}, {@code warn}, {@code deny} as possible actions here, and
     * {@code deny} maps to {@link UnknownLicenseAction#FAIL} for build-outcome
     * consistency with {@link Decision#DENY}.
     */
    private static UnknownLicenseAction parseUnknownAction(String raw) {
        String normalized = raw == null ? "" : raw.trim()
                                                  .toLowerCase(Locale.ROOT);
        switch (normalized) {
            case "allow":
                return UnknownLicenseAction.ALLOW;
            case "warn":
                return UnknownLicenseAction.WARN;
            case "deny":
                return UnknownLicenseAction.FAIL;
            default:
                throw new IllegalArgumentException("must be one of: allow, warn, deny (got '" + raw + "')");
        }
    }

    private void readAliases(Map<?, ?> document, List<String> errors, PolicyPack.Builder builder) {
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
