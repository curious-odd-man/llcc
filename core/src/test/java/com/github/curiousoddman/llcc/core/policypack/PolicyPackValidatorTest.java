package com.github.curiousoddman.llcc.core.policypack;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * requirements-policy-packs.md §13 validation coverage - one test per
 * bullet, confirming {@link PolicyPackValidator} <em>reports</em> the
 * problem as a structured {@link ValidationProblem} rather than throwing.
 * Distinct from {@code YamlPolicyPackLoaderTest} and {@code PolicyPackResolverTest},
 * which confirm the loader and resolver reject the same bad input by
 * throwing - this class confirms the *validator* enumerates problems
 * instead, and that it finds *all* of them in one pass rather than
 * stopping at the first.
 */
class PolicyPackValidatorTest {

    private final PolicyPackValidator validator = new PolicyPackValidator();

    // --- §13 bullet: valid YAML --------------------------------------------------

    @Test
    void reportsMalformedYamlAsInvalidYaml() {
        List<ValidationProblem> problems = validator.validate("licenses: [MIT, Apache-2.0\n", "<test>");

        assertThat(problems).hasSize(1);
        assertThat(problems.get(0)
                           .getCategory()).isEqualTo(ValidationProblem.Category.INVALID_YAML);
    }

    @Test
    void cleanPackHasNoProblems() {
        String yaml = "id: apache-2.0\nversion: 1\n"
                + "licenses:\n  MIT:\n    action: allow\n    reason: Fine.\n";

        assertThat(validator.validate(yaml, "<test>")).isEmpty();
    }

    // --- §13 bullet: duplicate rules ----------------------------------------------

    @Test
    void reportsDuplicateLicenseKeysCaseInsensitively() {
        // SnakeYAML's default Constructor silently keeps only the last of two
        // identical map keys, so this can only be detected via the raw node tree,
        // not via the constructed Map a PolicyPack would expose.
        String yaml = "licenses:\n"
                + "  MIT:\n    action: allow\n    reason: First.\n"
                + "  mit:\n    action: deny\n    reason: Second.\n";

        List<ValidationProblem> problems = validator.validate(yaml, "<test>");

        assertThat(problems).anySatisfy(p -> {
            assertThat(p.getCategory()).isEqualTo(ValidationProblem.Category.DUPLICATE_RULE);
            assertThat(p.getMessage()).contains("mit");
        });
    }

    @Test
    void reportsEachDuplicateKeyOnlyOnceEvenWithThreeOrMoreOccurrences() {
        String yaml = "licenses:\n"
                + "  MIT:\n    action: allow\n    reason: First.\n"
                + "  MIT:\n    action: warn\n    reason: Second.\n"
                + "  MIT:\n    action: deny\n    reason: Third.\n";

        List<ValidationProblem> problems = validator.validate(yaml, "<test>");

        long duplicateProblems = problems.stream()
                                         .filter(p -> p.getCategory() == ValidationProblem.Category.DUPLICATE_RULE)
                                         .count();
        assertThat(duplicateProblems).isEqualTo(1);
    }

    @Test
    void noDuplicateProblemWhenAllLicenseKeysAreDistinct() {
        String yaml = "licenses:\n"
                + "  MIT:\n    action: allow\n    reason: Fine.\n"
                + "  Apache-2.0:\n    action: allow\n    reason: Also fine.\n";

        assertThat(validator.validate(yaml, "<test>")).isEmpty();
    }

    // --- §13 bullet: invalid SPDX identifiers -------------------------------------

    @Test
    void reportsInvalidSpdxIdentifierInLicenseKey() {
        String yaml = "licenses:\n  \"not a valid spdx expr!!\":\n    action: allow\n    reason: ok\n";

        List<ValidationProblem> problems = validator.validate(yaml, "<test>");

        assertThat(problems).anySatisfy(p ->
                assertThat(p.getCategory()).isEqualTo(ValidationProblem.Category.INVALID_SPDX_IDENTIFIER));
    }

    // --- §13 bullet: unsupported decision types -----------------------------------

    @Test
    void reportsUnsupportedDecisionType() {
        String yaml = "licenses:\n  MIT:\n    action: maybe\n    reason: unclear\n";

        List<ValidationProblem> problems = validator.validate(yaml, "<test>");

        assertThat(problems).anySatisfy(p ->
                assertThat(p.getCategory()).isEqualTo(ValidationProblem.Category.UNSUPPORTED_DECISION_TYPE));
    }

    // --- §13 bullet: missing parent policy ----------------------------------------

    @Test
    void reportsMissingParentPolicy() {
        String yaml = "id: child\nversion: 1\nextends: does-not-exist\n";

        List<ValidationProblem> problems = validator.validate(yaml, "<test>", id -> Optional.empty());

        assertThat(problems).hasSize(1);
        assertThat(problems.get(0)
                           .getCategory()).isEqualTo(ValidationProblem.Category.MISSING_PARENT);
        assertThat(problems.get(0)
                           .getMessage()).contains("does-not-exist");
    }

    // --- §13 bullet: circular inheritance ------------------------------------------

    @Test
    void reportsCircularInheritance() {
        String     yaml = "id: a\nversion: 1\nextends: b\n";
        PolicyPack b    = PolicyPack.builder()
                                    .id("b")
                                    .version(1)
                                    .extendsId("a")
                                    .build();

        List<ValidationProblem> problems = validator.validate(yaml, "<test>",
                id -> "b".equals(id) ? Optional.of(b) : Optional.empty());

        assertThat(problems).hasSize(1);
        assertThat(problems.get(0)
                           .getCategory()).isEqualTo(ValidationProblem.Category.CIRCULAR_INHERITANCE);
        assertThat(problems.get(0)
                           .getMessage()).contains("a extends b extends a");
    }

    @Test
    void noExtendsMeansNoInheritanceChecksAtAll() {
        String yaml = "id: standalone\nversion: 1\n";

        assertThat(validator.validate(yaml, "<test>", id -> {
            throw new AssertionError("lookup should never be called when extends is absent");
        })).isEmpty();
    }

    // --- collects everything in one pass, doesn't stop at the first --------------

    @Test
    void collectsSchemaAndDuplicateProblemsTogetherInOnePass() {
        String yaml = "licenses:\n"
                + "  MIT:\n    action: maybe\n    reason: unclear\n"
                + "  mit:\n    action: allow\n    reason: also present\n";

        List<ValidationProblem> problems = validator.validate(yaml, "<test>");

        assertThat(problems).extracting(ValidationProblem::getCategory)
                            .contains(
                                    ValidationProblem.Category.UNSUPPORTED_DECISION_TYPE,
                                    ValidationProblem.Category.DUPLICATE_RULE);
    }

    @Test
    void multipleSchemaProblemsAreAllReported() {
        String yaml = "nmae: apache-2.0\nlicenses:\n  MIT:\n    action: maybe\n";

        List<ValidationProblem> problems = validator.validate(yaml, "<test>");

        assertThat(problems).hasSizeGreaterThanOrEqualTo(3); // unknown key, bad action, missing reason
    }

    // --- file-based validation ------------------------------------------------------

    @Test
    void validatesFromAFile(@org.junit.jupiter.api.io.TempDir java.nio.file.Path tempDir) throws Exception {
        java.nio.file.Path packFile = tempDir.resolve("bad-pack.yml");
        java.nio.file.Files.writeString(packFile, "licenses:\n  MIT:\n    action: maybe\n    reason: x\n");

        List<ValidationProblem> problems = validator.validate(packFile);

        assertThat(problems).anySatisfy(p ->
                assertThat(p.getCategory()).isEqualTo(ValidationProblem.Category.UNSUPPORTED_DECISION_TYPE));
    }

    @Test
    void reportsUnreadableFileAsInvalidYaml(@org.junit.jupiter.api.io.TempDir java.nio.file.Path tempDir) {
        java.nio.file.Path missing = tempDir.resolve("does-not-exist.yml");

        List<ValidationProblem> problems = validator.validate(missing);

        assertThat(problems).hasSize(1);
        assertThat(problems.get(0)
                           .getCategory()).isEqualTo(ValidationProblem.Category.INVALID_YAML);
    }
}
