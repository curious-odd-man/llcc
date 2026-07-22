package com.github.curiousoddman.llc.core.knowledgepack;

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
 * Parses a Knowledge Pack YAML document (docs/knowledge-packs.md) into a
 * validated {@link KnowledgePack}, using SnakeYAML for the YAML layer —
 * same tooling and validation style as {@code core.policy.YamlPolicyLoader}.
 *
 * <p>Recognized top-level keys — everything else is a validation error, to
 * catch typos at load time rather than silently ignoring them:
 * <pre>{@code
 * id: spdx-core
 *
 * version: 1.0.0
 *
 * licenses:
 *   Apache-2.0:
 *     name: Apache License 2.0
 *     spdx: Apache-2.0
 *     aliases:
 *       - Apache License Version 2.0
 *       - Apache 2
 *     family: Apache
 *     osiApproved: true
 *     fsfApproved: true
 *     copyleft: none
 *     patentGrant: true
 *     reciprocal: none
 *     allowsCommercialUse: true
 *     obligations:
 *       - include-license
 *       - include-notice
 *     references:
 *       spdx: https://spdx.org/licenses/Apache-2.0.html
 *
 * aliases:
 *   Apache License 2.0: Apache-2.0
 *
 * expressions:
 *   MIT OR Apache-2.0:
 *     kind: or
 *
 * detection:
 *   MIT:
 *     contains:
 *       - Permission is hereby granted
 *
 * deprecated:
 *   GPL-2.0:
 *     replacement: GPL-2.0-only
 * }</pre>
 *
 * <p>Every SPDX identifier this loader encounters — {@code spdx:} fields,
 * {@code aliases}/{@code deprecated} targets, {@code expressions} and
 * {@code detection} keys — is validated for syntax via the existing
 * {@link SpdxExpressionParser} (reusing the Phase 2 parser, not
 * reimplementing it), even though {@link KnowledgePack} still stores the
 * raw strings.
 */
public final class YamlKnowledgePackLoader implements KnowledgePackLoader {

    private static final Set<String> ALLOWED_TOP_LEVEL_KEYS = new LinkedHashSet<>(Arrays.asList(
            "id", "version", "licenses", "aliases", "expressions", "detection", "deprecated"
    ));

    private static final Set<String> ALLOWED_LICENSE_FACT_KEYS = new LinkedHashSet<>(Arrays.asList(
            "name", "spdx", "aliases", "family", "osiApproved", "fsfApproved",
            "copyleft", "patentGrant", "reciprocal", "allowsCommercialUse",
            "obligations", "references"
    ));

    private final SpdxExpressionParser spdxParser;

    public YamlKnowledgePackLoader() {
        this(new DefaultSpdxExpressionParser());
    }

    public YamlKnowledgePackLoader(SpdxExpressionParser spdxParser) {
        this.spdxParser = Objects.requireNonNull(spdxParser, "spdxParser must not be null");
    }

    @Override
    public KnowledgePack load(Path packFile) {
        Objects.requireNonNull(packFile, "packFile must not be null");
        String content;
        try {
            content = Files.readString(packFile);
        } catch (NoSuchFileException e) {
            throw new KnowledgePackLoadException("Knowledge pack file does not exist: " + packFile, e);
        } catch (IOException e) {
            throw new KnowledgePackLoadException("Could not read knowledge pack file: " + packFile, e);
        }
        return loadFromString(content, packFile.toString());
    }

    @Override
    public KnowledgePack loadFromString(String yamlContent, String sourceDescription) {
        Objects.requireNonNull(yamlContent, "yamlContent must not be null");
        Objects.requireNonNull(sourceDescription, "sourceDescription must not be null");

        Object root;
        try {
            root = new Yaml().load(yamlContent);
        } catch (YAMLException e) {
            throw new KnowledgePackLoadException("Malformed YAML in " + sourceDescription + ": " + e.getMessage(), e);
        }

        if (root == null) {
            // An empty document is a legitimate, if unusual, empty pack.
            return KnowledgePack.builder()
                                .build();
        }
        if (!(root instanceof Map)) {
            throw new KnowledgePackValidationException(sourceDescription, List.of(
                    "The knowledge pack document must be a YAML mapping at the top level, but was " + describeType(root)));
        }

        List<String>          errors   = new ArrayList<>();
        Map<?, ?>             document = (Map<?, ?>) root;
        KnowledgePack.Builder builder  = KnowledgePack.builder();

        checkForUnknownKeys(document, ALLOWED_TOP_LEVEL_KEYS, "knowledge pack", errors);
        readId(document, errors, builder);
        readVersion(document, errors, builder);
        readLicenses(document, errors, builder);
        readAliases(document, errors, builder);
        readExpressions(document, errors, builder);
        readDetection(document, errors, builder);
        readDeprecated(document, errors, builder);

        if (!errors.isEmpty()) {
            throw new KnowledgePackValidationException(sourceDescription, errors);
        }
        return builder.build();
    }

    private void checkForUnknownKeys(Map<?, ?> document, Set<String> allowedKeys, String context, List<String> errors) {
        for (Object key : document.keySet()) {
            if (!(key instanceof String)) {
                errors.add("Top-level " + context + " keys must be strings, but found " + describeType(key));
            } else if (!allowedKeys.contains(key)) {
                errors.add("Unknown " + context + " key '" + key + "'. Supported keys: " + String.join(", ", allowedKeys));
            }
        }
    }

    private void readId(Map<?, ?> document, List<String> errors, KnowledgePack.Builder builder) {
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

    private void readVersion(Map<?, ?> document, List<String> errors, KnowledgePack.Builder builder) {
        if (!document.containsKey("version")) {
            return;
        }
        Object value = document.get("version");
        if (value == null || (value instanceof String && ((String) value).trim()
                                                                         .isEmpty())) {
            errors.add("'version' must be a non-empty string, but was " + describeType(value));
            return;
        }
        // SnakeYAML parses unquoted values like `1.0.0` as a String already,
        // but a bare `version: 1` would come back as a Long; accept either
        // and normalize to its string form rather than forcing pack authors
        // to quote plain integer versions.
        builder.version(String.valueOf(value)
                              .trim());
    }

    private void readLicenses(Map<?, ?> document, List<String> errors, KnowledgePack.Builder builder) {
        if (!document.containsKey("licenses")) {
            return;
        }
        Object value = document.get("licenses");
        if (!(value instanceof Map)) {
            errors.add("'licenses' must be a mapping keyed by license identifier, but was " + describeType(value));
            return;
        }
        Map<String, LicenseFact> licenses = new LinkedHashMap<>();
        for (Map.Entry<?, ?> entry : ((Map<?, ?>) value).entrySet()) {
            Object rawKey = entry.getKey();
            if (!(rawKey instanceof String) || ((String) rawKey).trim()
                                                                .isEmpty()) {
                errors.add("License key '" + rawKey + "' must be a non-empty string");
                continue;
            }
            String licenseId  = (String) rawKey;
            Object entryValue = entry.getValue();
            if (!(entryValue instanceof Map)) {
                errors.add("'licenses[" + licenseId + "]' must be a mapping, but was " + describeType(entryValue));
                continue;
            }
            LicenseFact fact = readLicenseFact(licenseId, (Map<?, ?>) entryValue, errors);
            if (fact != null) {
                licenses.put(licenseId, fact);
            }
        }
        builder.licenses(licenses);
    }

    private LicenseFact readLicenseFact(String licenseId, Map<?, ?> factMap, List<String> errors) {
        checkForUnknownKeys(factMap, ALLOWED_LICENSE_FACT_KEYS, "licenses['" + licenseId + "']", errors);

        LicenseFact.Builder fact = LicenseFact.builder();
        boolean             ok   = true;

        ok &= readOptionalString(factMap, "name", licenseId, errors, fact::name);
        ok &= readOptionalSpdxString(factMap, "spdx", licenseId, errors, fact::spdx);
        ok &= readOptionalStringList(factMap, "aliases", licenseId, errors, fact::aliases);
        ok &= readOptionalString(factMap, "family", licenseId, errors, fact::family);
        ok &= readOptionalBoolean(factMap, "osiApproved", licenseId, errors, fact::osiApproved);
        ok &= readOptionalBoolean(factMap, "fsfApproved", licenseId, errors, fact::fsfApproved);
        ok &= readOptionalCopyleft(factMap, licenseId, errors, fact::copyleft);
        ok &= readOptionalBoolean(factMap, "patentGrant", licenseId, errors, fact::patentGrant);
        ok &= readOptionalString(factMap, "reciprocal", licenseId, errors, fact::reciprocal);
        ok &= readOptionalBoolean(factMap, "allowsCommercialUse", licenseId, errors, fact::allowsCommercialUse);
        ok &= readOptionalStringList(factMap, "obligations", licenseId, errors, fact::obligations);
        ok &= readOptionalStringMap(factMap, "references", licenseId, errors, fact::references);

        return ok ? fact.build() : null;
    }

    private boolean readOptionalString(Map<?, ?> map, String key, String licenseId, List<String> errors, java.util.function.Consumer<String> setter) {
        if (!map.containsKey(key)) {
            return true;
        }
        Object value = map.get(key);
        if (!(value instanceof String) || ((String) value).trim()
                                                          .isEmpty()) {
            errors.add("'licenses['" + licenseId + "']." + key + "' must be a non-empty string, but was " + describeType(value));
            return false;
        }
        setter.accept(((String) value).trim());
        return true;
    }

    private boolean readOptionalSpdxString(Map<?, ?> map, String key, String licenseId, List<String> errors, java.util.function.Consumer<String> setter) {
        if (!map.containsKey(key)) {
            return true;
        }
        Object value = map.get(key);
        if (!(value instanceof String) || ((String) value).trim()
                                                          .isEmpty()) {
            errors.add("'licenses['" + licenseId + "']." + key + "' must be a non-empty string, but was " + describeType(value));
            return false;
        }
        String identifier = ((String) value).trim();
        validateSpdxSyntax(identifier, "licenses['" + licenseId + "']." + key, errors);
        setter.accept(identifier);
        return true;
    }

    private boolean readOptionalBoolean(Map<?, ?> map, String key, String licenseId, List<String> errors, java.util.function.Consumer<Boolean> setter) {
        if (!map.containsKey(key)) {
            return true;
        }
        Object value = map.get(key);
        if (!(value instanceof Boolean)) {
            errors.add("'licenses['" + licenseId + "']." + key + "' must be a boolean, but was " + describeType(value));
            return false;
        }
        setter.accept((Boolean) value);
        return true;
    }

    private boolean readOptionalCopyleft(Map<?, ?> map, String licenseId, List<String> errors, java.util.function.Consumer<Copyleft> setter) {
        if (!map.containsKey("copyleft")) {
            return true;
        }
        Object value = map.get("copyleft");
        if (!(value instanceof String)) {
            errors.add("'licenses['" + licenseId + "'].copyleft' must be a string, but was " + describeType(value));
            return false;
        }
        try {
            setter.accept(Copyleft.fromYaml((String) value));
            return true;
        } catch (IllegalArgumentException e) {
            errors.add("'licenses['" + licenseId + "'].copyleft' " + e.getMessage());
            return false;
        }
    }

    private boolean readOptionalStringList(Map<?, ?> map, String key, String licenseId, List<String> errors, java.util.function.Consumer<List<String>> setter) {
        if (!map.containsKey(key)) {
            return true;
        }
        Object value = map.get(key);
        if (!(value instanceof List)) {
            errors.add("'licenses['" + licenseId + "']." + key + "' must be a list of strings, but was " + describeType(value));
            return false;
        }
        List<?>      rawList = (List<?>) value;
        List<String> entries = new ArrayList<>();
        boolean      ok      = true;
        for (int i = 0; i < rawList.size(); i++) {
            Object entry = rawList.get(i);
            if (!(entry instanceof String) || ((String) entry).trim()
                                                              .isEmpty()) {
                errors.add("'licenses['" + licenseId + "']." + key + "[" + i + "]' must be a non-empty string, but was " + describeType(entry));
                ok = false;
                continue;
            }
            entries.add(((String) entry).trim());
        }
        if (ok) {
            setter.accept(entries);
        }
        return ok;
    }

    private boolean readOptionalStringMap(Map<?, ?> map, String key, String licenseId, List<String> errors, java.util.function.Consumer<Map<String, String>> setter) {
        if (!map.containsKey(key)) {
            return true;
        }
        Object value = map.get(key);
        if (!(value instanceof Map)) {
            errors.add("'licenses['" + licenseId + "']." + key + "' must be a mapping, but was " + describeType(value));
            return false;
        }
        Map<String, String> entries = new LinkedHashMap<>();
        boolean             ok      = true;
        for (Map.Entry<?, ?> entry : ((Map<?, ?>) value).entrySet()) {
            Object rawKey   = entry.getKey();
            Object rawValue = entry.getValue();
            if (!(rawKey instanceof String) || ((String) rawKey).trim()
                                                                .isEmpty()) {
                errors.add("'licenses['" + licenseId + "']." + key + "' key '" + rawKey + "' must be a non-empty string");
                ok = false;
                continue;
            }
            if (!(rawValue instanceof String) || ((String) rawValue).trim()
                                                                    .isEmpty()) {
                errors.add("'licenses['" + licenseId + "']." + key + "['" + rawKey + "']' must be a non-empty string, but was " + describeType(rawValue));
                ok = false;
                continue;
            }
            entries.put((String) rawKey, ((String) rawValue).trim());
        }
        if (ok) {
            setter.accept(entries);
        }
        return ok;
    }

    private void readAliases(Map<?, ?> document, List<String> errors, KnowledgePack.Builder builder) {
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

    private void readExpressions(Map<?, ?> document, List<String> errors, KnowledgePack.Builder builder) {
        if (!document.containsKey("expressions")) {
            return;
        }
        Object value = document.get("expressions");
        if (!(value instanceof Map)) {
            errors.add("'expressions' must be a mapping keyed by SPDX expression, but was " + describeType(value));
            return;
        }
        Map<String, ExpressionKind> expressions = new LinkedHashMap<>();
        for (Map.Entry<?, ?> entry : ((Map<?, ?>) value).entrySet()) {
            Object rawKey = entry.getKey();
            if (!(rawKey instanceof String) || ((String) rawKey).trim()
                                                                .isEmpty()) {
                errors.add("Expression key '" + rawKey + "' must be a non-empty string");
                continue;
            }
            String expression = ((String) rawKey).trim();
            validateSpdxSyntax(expression, "expressions['" + expression + "']", errors);

            Object entryValue = entry.getValue();
            if (!(entryValue instanceof Map)) {
                errors.add("'expressions['" + expression + "']' must be a mapping with a 'kind' key, but was " + describeType(entryValue));
                continue;
            }
            Object kindValue = ((Map<?, ?>) entryValue).get("kind");
            if (!(kindValue instanceof String)) {
                errors.add("'expressions['" + expression + "'].kind' must be a string, but was " + describeType(kindValue));
                continue;
            }
            try {
                expressions.put(expression, ExpressionKind.fromYaml((String) kindValue));
            } catch (IllegalArgumentException e) {
                errors.add("'expressions['" + expression + "'].kind' " + e.getMessage());
            }
        }
        builder.expressions(expressions);
    }

    private void readDetection(Map<?, ?> document, List<String> errors, KnowledgePack.Builder builder) {
        if (!document.containsKey("detection")) {
            return;
        }
        Object value = document.get("detection");
        if (!(value instanceof Map)) {
            errors.add("'detection' must be a mapping keyed by license identifier, but was " + describeType(value));
            return;
        }
        Map<String, List<String>> detection = new LinkedHashMap<>();
        for (Map.Entry<?, ?> entry : ((Map<?, ?>) value).entrySet()) {
            Object rawKey = entry.getKey();
            if (!(rawKey instanceof String) || ((String) rawKey).trim()
                                                                .isEmpty()) {
                errors.add("Detection key '" + rawKey + "' must be a non-empty string");
                continue;
            }
            String licenseId = ((String) rawKey).trim();
            validateSpdxSyntax(licenseId, "detection['" + licenseId + "']", errors);

            Object entryValue = entry.getValue();
            if (!(entryValue instanceof Map)) {
                errors.add("'detection['" + licenseId + "']' must be a mapping with a 'contains' key, but was " + describeType(entryValue));
                continue;
            }
            Object containsValue = ((Map<?, ?>) entryValue).get("contains");
            if (!(containsValue instanceof List)) {
                errors.add("'detection['" + licenseId + "'].contains' must be a list of strings, but was " + describeType(containsValue));
                continue;
            }
            List<?>      rawHints = (List<?>) containsValue;
            List<String> hints    = new ArrayList<>();
            boolean      ok       = true;
            for (int i = 0; i < rawHints.size(); i++) {
                Object hint = rawHints.get(i);
                if (!(hint instanceof String) || ((String) hint).trim()
                                                                .isEmpty()) {
                    errors.add("'detection['" + licenseId + "'].contains[" + i + "]' must be a non-empty string, but was " + describeType(hint));
                    ok = false;
                    continue;
                }
                hints.add((String) hint);
            }
            if (ok) {
                detection.put(licenseId, hints);
            }
        }
        builder.detection(detection);
    }

    private void readDeprecated(Map<?, ?> document, List<String> errors, KnowledgePack.Builder builder) {
        if (!document.containsKey("deprecated")) {
            return;
        }
        Object value = document.get("deprecated");
        if (!(value instanceof Map)) {
            errors.add("'deprecated' must be a mapping keyed by SPDX identifier, but was " + describeType(value));
            return;
        }
        Map<String, String> deprecated = new LinkedHashMap<>();
        for (Map.Entry<?, ?> entry : ((Map<?, ?>) value).entrySet()) {
            Object rawKey = entry.getKey();
            if (!(rawKey instanceof String) || ((String) rawKey).trim()
                                                                .isEmpty()) {
                errors.add("Deprecated key '" + rawKey + "' must be a non-empty string");
                continue;
            }
            String oldId = ((String) rawKey).trim();
            validateSpdxSyntax(oldId, "deprecated['" + oldId + "']", errors);

            Object entryValue = entry.getValue();
            if (!(entryValue instanceof Map)) {
                errors.add("'deprecated['" + oldId + "']' must be a mapping with a 'replacement' key, but was " + describeType(entryValue));
                continue;
            }
            Object replacementValue = ((Map<?, ?>) entryValue).get("replacement");
            if (!(replacementValue instanceof String) || ((String) replacementValue).trim()
                                                                                    .isEmpty()) {
                errors.add("'deprecated['" + oldId + "'].replacement' must be a non-empty string, but was " + describeType(replacementValue));
                continue;
            }
            String replacement = ((String) replacementValue).trim();
            validateSpdxSyntax(replacement, "deprecated['" + oldId + "'].replacement", errors);
            deprecated.put(oldId, replacement);
        }
        builder.deprecated(deprecated);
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
