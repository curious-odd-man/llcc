package com.github.curiousoddman.llcc.core.policy;

import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class YamlPolicyLoaderTest {

    private final YamlPolicyLoader loader = new YamlPolicyLoader();

    // --- the requirements.md §6.4 example, verbatim -------------------------

    @Test
    void parsesTheRequirementsDocExamplePolicy() {
        String yaml = "projectLicense: Apache-2.0\n" +
                "\n" +
                "allow:\n" +
                "  - Apache-2.0\n" +
                "  - MIT\n" +
                "  - BSD-2-Clause\n" +
                "  - BSD-3-Clause\n" +
                "\n" +
                "deny:\n" +
                "  - GPL-3.0\n" +
                "  - AGPL-3.0\n" +
                "\n" +
                "warn:\n" +
                "  - LGPL-3.0\n" +
                "\n" +
                "unknown: fail\n";

        Policy policy = loader.loadFromString(yaml, "<test>");

        assertThat(policy.getProjectLicense()).contains("Apache-2.0");
        assertThat(policy.getAllow()).containsExactly("Apache-2.0", "MIT", "BSD-2-Clause", "BSD-3-Clause");
        assertThat(policy.getDeny()).containsExactly("GPL-3.0", "AGPL-3.0");
        assertThat(policy.getWarn()).containsExactly("LGPL-3.0");
        assertThat(policy.getUnknownAction()).isEqualTo(UnknownLicenseAction.FAIL);
    }

    // --- overrides (§6.6) ----------------------------------------------------

    @Test
    void parsesOverridesExample() {
        String yaml = "overrides:\n" +
                "  org.foo:legacy-lib:\n" +
                "    license: Apache-2.0\n" +
                "  org.bar:broken-lib:\n" +
                "    ignore: true\n";

        Policy policy = loader.loadFromString(yaml, "<test>");

        assertThat(policy.getOverrides()).hasSize(2);
        assertThat(policy.getOverrides()
                         .get("org.foo:legacy-lib")
                         .getLicense()).contains("Apache-2.0");
        assertThat(policy.getOverrides()
                         .get("org.foo:legacy-lib")
                         .isIgnore()).isFalse();
        assertThat(policy.getOverrides()
                         .get("org.bar:broken-lib")
                         .isIgnore()).isTrue();
    }

    @Test
    void rejectsOverrideKeyNotInGroupArtifactForm() {
        String yaml = "overrides:\n" +
                "  not-a-ga-key:\n" +
                "    license: MIT\n";

        assertThatThrownBy(() -> loader.loadFromString(yaml, "<test>"))
                .isInstanceOf(PolicyValidationException.class)
                .hasMessageContaining("group:artifact");
    }

    @Test
    void rejectsOverrideWithBothLicenseAndIgnore() {
        String yaml = "overrides:\n" +
                "  org.foo:bar:\n" +
                "    license: MIT\n" +
                "    ignore: true\n";

        assertThatThrownBy(() -> loader.loadFromString(yaml, "<test>"))
                .isInstanceOf(PolicyValidationException.class)
                .hasMessageContaining("cannot set both");
    }

    @Test
    void rejectsOverrideWithNeitherLicenseNorIgnore() {
        String yaml = "overrides:\n" +
                "  org.foo:bar:\n" +
                "    reason: because\n";

        assertThatThrownBy(() -> loader.loadFromString(yaml, "<test>"))
                .isInstanceOf(PolicyValidationException.class)
                .hasMessageContaining("must set either");
    }

    // --- aliases (requirements-policy-packs.md §8) ----------------------------

    @Test
    void parsesAliasesExample() {
        String yaml = "aliases:\n" +
                "  Apache License 2.0: Apache-2.0\n" +
                "  Apache 2: Apache-2.0\n" +
                "  Apache Software License 2.0: Apache-2.0\n";

        Policy policy = loader.loadFromString(yaml, "<test>");

        assertThat(policy.getAliases())
                .containsEntry("Apache License 2.0", "Apache-2.0")
                .containsEntry("Apache 2", "Apache-2.0")
                .containsEntry("Apache Software License 2.0", "Apache-2.0");
    }

    @Test
    void rejectsAliasTargetThatIsNotValidSpdxSyntax() {
        String yaml = "aliases:\n  Some License: not a valid spdx expr!!\n";

        assertThatThrownBy(() -> loader.loadFromString(yaml, "<test>"))
                .isInstanceOf(PolicyValidationException.class);
    }

    // --- unknown action --------------------------------------------------------

    @Test
    void defaultsUnknownActionWhenKeyAbsent() {
        Policy policy = loader.loadFromString("allow:\n  - MIT\n", "<test>");

        assertThat(policy.getUnknownAction()).isEqualTo(UnknownLicenseAction.UNKNOWN);
    }

    @Test
    void rejectsInvalidUnknownActionValue() {
        assertThatThrownBy(() -> loader.loadFromString("unknown: block-everything\n", "<test>"))
                .isInstanceOf(PolicyValidationException.class)
                .hasMessageContaining("fail, warn, allow, unknown");
    }

    @Test
    void rejectsUnknownActionGivenAsMapping() {
        // The nested `unknown: { action: warn }` form from requirements-policy-packs.md
        // is out of v1 scope; only the plain scalar form is supported.
        assertThatThrownBy(() -> loader.loadFromString("unknown:\n  action: warn\n", "<test>"))
                .isInstanceOf(PolicyValidationException.class)
                .hasMessageContaining("plain string");
    }

    // --- structural validation ---------------------------------------------

    @Test
    void emptyDocumentProducesEmptyPolicy() {
        Policy policy = loader.loadFromString("", "<test>");

        assertThat(policy).isEqualTo(Policy.builder()
                                           .build());
    }

    @Test
    void blankDocumentProducesEmptyPolicy() {
        Policy policy = loader.loadFromString("   \n\n", "<test>");

        assertThat(policy).isEqualTo(Policy.builder()
                                           .build());
    }

    @Test
    void rejectsNonMappingTopLevelDocument() {
        assertThatThrownBy(() -> loader.loadFromString("- MIT\n- Apache-2.0\n", "<test>"))
                .isInstanceOf(PolicyValidationException.class)
                .hasMessageContaining("mapping");
    }

    @Test
    void rejectsScalarTopLevelDocument() {
        assertThatThrownBy(() -> loader.loadFromString("just a string", "<test>"))
                .isInstanceOf(PolicyValidationException.class)
                .hasMessageContaining("mapping");
    }

    @Test
    void rejectsUnknownTopLevelKey() {
        assertThatThrownBy(() -> loader.loadFromString("denny:\n  - GPL-3.0\n", "<test>"))
                .isInstanceOf(PolicyValidationException.class)
                .hasMessageContaining("Unknown policy key 'denny'");
    }

    @Test
    void rejectsMalformedYamlSyntax() {
        assertThatThrownBy(() -> loader.loadFromString("allow: [MIT, Apache-2.0\n", "<test>"))
                .isInstanceOf(PolicyLoadException.class);
    }

    @Test
    void rejectsNonListAllowValue() {
        assertThatThrownBy(() -> loader.loadFromString("allow: MIT\n", "<test>"))
                .isInstanceOf(PolicyValidationException.class)
                .hasMessageContaining("'allow' must be a list");
    }

    @Test
    void rejectsInvalidSpdxSyntaxInAllowList() {
        assertThatThrownBy(() -> loader.loadFromString("allow:\n  - Apache 2.0 with spaces\n", "<test>"))
                .isInstanceOf(PolicyValidationException.class)
                .hasMessageContaining("allow[0]");
    }

    @Test
    void rejectsBlankProjectLicense() {
        assertThatThrownBy(() -> loader.loadFromString("projectLicense: \"\"\n", "<test>"))
                .isInstanceOf(PolicyValidationException.class)
                .hasMessageContaining("projectLicense");
    }

    @Test
    void collectsMultipleValidationErrorsInOnePass() {
        String yaml = "denny:\n" +
                "  - GPL-3.0\n" +
                "allow: MIT\n" +
                "unknown: not-a-real-action\n";

        assertThatThrownBy(() -> loader.loadFromString(yaml, "<test>"))
                .isInstanceOf(PolicyValidationException.class)
                .satisfies(e -> assertThat(((PolicyValidationException) e).getErrors()).hasSize(3));
    }

    // --- file-based loading --------------------------------------------------

    @Test
    void loadsFromAnActualFile(@org.junit.jupiter.api.io.TempDir Path tempDir) throws Exception {
        Path policyFile = tempDir.resolve("licenses.yml");
        Files.write(policyFile, "allow:\n  - MIT\n".getBytes());

        Policy policy = loader.load(policyFile);

        assertThat(policy.getAllow()).containsExactly("MIT");
    }

    @Test
    void loadThrowsForMissingFile(@org.junit.jupiter.api.io.TempDir Path tempDir) {
        Path missing = tempDir.resolve("does-not-exist.yml");

        assertThatThrownBy(() -> loader.load(missing))
                .isInstanceOf(PolicyLoadException.class)
                .hasCauseInstanceOf(NoSuchFileException.class);
    }
}
