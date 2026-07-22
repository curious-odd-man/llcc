package com.github.curiousoddman.llcc.core.policypack;

import org.yaml.snakeyaml.Yaml;
import org.yaml.snakeyaml.error.YAMLException;
import org.yaml.snakeyaml.nodes.MappingNode;
import org.yaml.snakeyaml.nodes.Node;
import org.yaml.snakeyaml.nodes.NodeTuple;
import org.yaml.snakeyaml.nodes.ScalarNode;

import java.io.IOException;
import java.io.StringReader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;

/**
 * Standalone, independently-invokable validation of a Policy Pack document
 * (requirements-policy-packs.md §13 "Validation"; docs/implementation-plan-packs.md
 * Phase 21), for anyone authoring a custom organization pack — not just at
 * plugin-run time.
 *
 * <p>Distinct from {@link PolicyPackLoader}/{@link PolicyPackResolver}, which
 * both fail fast (throw on the first problem, since that's the right
 * behavior for an actual build run): this class runs every one of §13's
 * checks and returns a structured {@link ValidationProblem} list, empty if
 * the pack is clean. It's built <em>on top of</em> the loader and resolver
 * rather than duplicating their logic — every check below either delegates
 * to one of them and converts its exception into problems, or (for
 * duplicate rule detection, which needs to see the raw YAML structure
 * before key collisions are silently resolved) inspects the document
 * directly.
 *
 * <p>Covers all six §13 bullets:
 * <ul>
 *     <li><b>valid YAML</b> — delegates to {@link PolicyPackLoader}</li>
 *     <li><b>duplicate rules</b> — the one check this class implements
 *     itself; see {@link #findDuplicateLicenseKeys}</li>
 *     <li><b>invalid SPDX identifiers</b>, <b>unsupported decision types</b>
 *     — surfaced via the loader's own schema validation</li>
 *     <li><b>missing parent policy</b>, <b>circular inheritance</b> —
 *     delegates to {@link PolicyPackResolver}, which already detects both</li>
 * </ul>
 */
public final class PolicyPackValidator {

    private final YamlPolicyPackLoader loader;
    private final PolicyPackResolver   resolver;

    public PolicyPackValidator() {
        this(new YamlPolicyPackLoader(), new PolicyPackResolver());
    }

    public PolicyPackValidator(YamlPolicyPackLoader loader, PolicyPackResolver resolver) {
        this.loader = Objects.requireNonNull(loader, "loader must not be null");
        this.resolver = Objects.requireNonNull(resolver, "resolver must not be null");
    }

    /**
     * Validates a Policy Pack file. Inheritance-related checks (missing
     * parent, circular inheritance) are skipped if the pack has no
     * {@code extends} — use {@link #validate(Path, Function)} to also check
     * those when it does.
     */
    public List<ValidationProblem> validate(Path packFile) {
        return validate(packFile, id -> Optional.empty());
    }

    /**
     * Same as {@link #validate(Path)}, additionally resolving {@code extends}
     * against {@code lookup} to check for a missing parent or a circular
     * chain.
     */
    public List<ValidationProblem> validate(Path packFile, Function<String, Optional<PolicyPack>> lookup) {
        Objects.requireNonNull(packFile, "packFile must not be null");
        String content;
        try {
            content = Files.readString(packFile);
        } catch (IOException e) {
            return List.of(new ValidationProblem(ValidationProblem.Category.INVALID_YAML,
                    "Could not read policy pack file '" + packFile + "': " + e.getMessage()));
        }
        return validate(content, packFile.toString(), lookup);
    }

    /**
     * Validates in-memory Policy Pack content. Inheritance-related checks
     * are skipped if the pack has no {@code extends}.
     */
    public List<ValidationProblem> validate(String yamlContent, String sourceDescription) {
        return validate(yamlContent, sourceDescription, id -> Optional.empty());
    }

    /**
     * Same as {@link #validate(String, String)}, additionally resolving
     * {@code extends} against {@code lookup}.
     *
     * <p>Runs every applicable check and returns everything found in one
     * pass, rather than stopping at the first problem: if the YAML is
     * syntactically valid but fails schema validation, duplicate-rule
     * detection still runs against the same document (an independent
     * concern); inheritance checks only run once a schema-valid
     * {@link PolicyPack} was actually produced, since there's nothing to
     * resolve otherwise.
     */
    public List<ValidationProblem> validate(String yamlContent, String sourceDescription, Function<String, Optional<PolicyPack>> lookup) {
        Objects.requireNonNull(yamlContent, "yamlContent must not be null");
        Objects.requireNonNull(sourceDescription, "sourceDescription must not be null");
        Objects.requireNonNull(lookup, "lookup must not be null");

        List<ValidationProblem> problems = new ArrayList<>();

        PolicyPack pack = null;
        try {
            pack = loader.loadFromString(yamlContent, sourceDescription);
        } catch (PolicyPackLoadException e) {
            problems.add(new ValidationProblem(ValidationProblem.Category.INVALID_YAML, e.getMessage()));
            return problems; // nothing else is meaningful to check against unparseable YAML
        } catch (PolicyPackValidationException e) {
            for (String error : e.getErrors()) {
                problems.add(new ValidationProblem(categorizeSchemaError(error), error));
            }
        }

        problems.addAll(findDuplicateLicenseKeys(yamlContent, sourceDescription));

        if (pack != null && pack.getExtends()
                                .isPresent()) {
            try {
                resolver.resolve(pack, lookup);
            } catch (PolicyPackValidationException e) {
                for (String error : e.getErrors()) {
                    problems.add(new ValidationProblem(categorizeResolverError(error), error));
                }
            }
        }

        return problems;
    }

    private static ValidationProblem.Category categorizeSchemaError(String message) {
        if (message.contains("must be one of: allow, warn, deny, unknown")) {
            return ValidationProblem.Category.UNSUPPORTED_DECISION_TYPE;
        }
        if (message.contains("is not a valid SPDX license expression")) {
            return ValidationProblem.Category.INVALID_SPDX_IDENTIFIER;
        }
        return ValidationProblem.Category.SCHEMA;
    }

    private static ValidationProblem.Category categorizeResolverError(String message) {
        if (message.startsWith("Circular policy pack inheritance detected")) {
            return ValidationProblem.Category.CIRCULAR_INHERITANCE;
        }
        if (message.contains("extends unknown policy pack")) {
            return ValidationProblem.Category.MISSING_PARENT;
        }
        return ValidationProblem.Category.SCHEMA;
    }

    /**
     * Finds license identifiers with more than one {@code licenses:} entry,
     * case-insensitively (e.g. both {@code MIT} and {@code mit}) — a
     * {@link java.util.Map}, and so {@link PolicyPack#getLicenses()} itself,
     * can only ever hold one value per key, so by the time a document
     * reaches {@link PolicyPackLoader} SnakeYAML has already silently kept
     * only the last of any duplicate keys. Detecting the duplication at all
     * means inspecting the raw YAML node tree via {@link Yaml#compose}
     * <em>before</em> that collapsing happens, rather than the constructed
     * {@link java.util.Map}.
     */
    private List<ValidationProblem> findDuplicateLicenseKeys(String yamlContent, String sourceDescription) {
        Node root;
        try {
            root = new Yaml().compose(new StringReader(yamlContent));
        } catch (YAMLException e) {
            return List.of(); // malformed YAML is already reported elsewhere
        }
        if (!(root instanceof MappingNode)) {
            return List.of();
        }

        List<ValidationProblem> problems = new ArrayList<>();
        for (NodeTuple topLevelEntry : ((MappingNode) root).getValue()) {
            if (isScalarWithValue(topLevelEntry.getKeyNode(), "licenses")
                    && topLevelEntry.getValueNode() instanceof MappingNode) {
                problems.addAll(findDuplicateKeysIn(
                        (MappingNode) topLevelEntry.getValueNode(), "licenses", sourceDescription));
            }
        }
        return problems;
    }

    private List<ValidationProblem> findDuplicateKeysIn(MappingNode mapping, String context, String sourceDescription) {
        List<ValidationProblem> problems        = new ArrayList<>();
        Set<String>             seenNormalized  = new HashSet<>();
        Set<String>             alreadyReported = new HashSet<>();

        for (NodeTuple tuple : mapping.getValue()) {
            Node keyNode = tuple.getKeyNode();
            if (!(keyNode instanceof ScalarNode)) {
                continue;
            }
            String rawKey     = ((ScalarNode) keyNode).getValue();
            String normalized = rawKey.toLowerCase(Locale.ROOT);
            if (!seenNormalized.add(normalized) && alreadyReported.add(normalized)) {
                problems.add(new ValidationProblem(ValidationProblem.Category.DUPLICATE_RULE,
                        "Duplicate rule for license '" + rawKey + "' in '" + context + "' (" + sourceDescription
                                + "): only the last entry for a given license id is used, earlier ones are silently discarded"));
            }
        }
        return problems;
    }

    private static boolean isScalarWithValue(Node node, String value) {
        return node instanceof ScalarNode && value.equals(((ScalarNode) node).getValue());
    }
}
