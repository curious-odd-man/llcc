package com.github.curiousoddman.llcc.core.policypack;

import com.github.curiousoddman.llcc.core.policy.UnknownLicenseAction;
import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class YamlPolicyPackLoaderTest {

    private final YamlPolicyPackLoader loader = new YamlPolicyPackLoader();

    // --- requirements-policy-packs.md §5 example, verbatim --------------------

    private static final String SECTION_5_EXAMPLE = "id: apache-2.0\n" +
            "\n" +
            "name: Apache License 2.0\n" +
            "\n" +
            "version: 1\n" +
            "\n" +
            "description: Default compatibility policy for Apache-2.0 projects.\n" +
            "\n" +
            "licenses:\n" +
            "\n" +
            "  Apache-2.0:\n" +
            "    action: allow\n" +
            "    reason: Compatible with the project's own license.\n" +
            "\n" +
            "  MIT:\n" +
            "    action: allow\n" +
            "    reason: Compatible with the project's own license.\n" +
            "\n" +
            "  BSD-2-Clause:\n" +
            "    action: allow\n" +
            "    reason: Compatible with the project's own license.\n" +
            "\n" +
            "  BSD-3-Clause:\n" +
            "    action: allow\n" +
            "    reason: Compatible with the project's own license.\n" +
            "\n" +
            "  LGPL-3.0:\n" +
            "    action: warn\n" +
            "    reason: Weak copyleft - review before use.\n" +
            "\n" +
            "  GPL-3.0:\n" +
            "    action: deny\n" +
            "    reason: Strong copyleft is incompatible with this project's distribution model.\n" +
            "\n" +
            "  AGPL-3.0:\n" +
            "    action: deny\n" +
            "    reason: Network copyleft is incompatible with this project's distribution model.\n";

    @Test
    void roundTripsTheSection5ExampleVerbatim() {
        PolicyPack pack = loader.loadFromString(SECTION_5_EXAMPLE, "<test>");

        assertThat(pack.getId()).contains("apache-2.0");
        assertThat(pack.getName()).contains("Apache License 2.0");
        assertThat(pack.getVersion()).contains(1);
        assertThat(pack.getDescription()).contains("Default compatibility policy for Apache-2.0 projects.");
        assertThat(pack.getExtends()).isEmpty();

        assertThat(pack.getLicenses()).hasSize(7);
        assertThat(pack.getLicenses()
                       .get("Apache-2.0")
                       .getAction()).isEqualTo(Decision.ALLOW);
        assertThat(pack.getLicenses()
                       .get("LGPL-3.0")
                       .getAction()).isEqualTo(Decision.WARN);
        assertThat(pack.getLicenses()
                       .get("GPL-3.0")
                       .getAction()).isEqualTo(Decision.DENY);
        assertThat(pack.getLicenses()
                       .get("AGPL-3.0")
                       .getAction()).isEqualTo(Decision.DENY);
        assertThat(pack.getLicenses()
                       .get("GPL-3.0")
                       .getReason())
                .contains("distribution model");
    }

    // --- reason is required ---------------------------------------------------

    @Test
    void rejectsRuleMissingReason() {
        String yaml = "licenses:\n  MIT:\n    action: allow\n";

        assertThatThrownBy(() -> loader.loadFromString(yaml, "<test>"))
                .isInstanceOf(PolicyPackValidationException.class)
                .hasMessageContaining("reason")
                .hasMessageContaining("required");
    }

    @Test
    void rejectsRuleWithBlankReason() {
        String yaml = "licenses:\n  MIT:\n    action: allow\n    reason: \"   \"\n";

        assertThatThrownBy(() -> loader.loadFromString(yaml, "<test>"))
                .isInstanceOf(PolicyPackValidationException.class)
                .hasMessageContaining("reason");
    }

    @Test
    void rejectsRuleMissingAction() {
        String yaml = "licenses:\n  MIT:\n    reason: Some reason here.\n";

        assertThatThrownBy(() -> loader.loadFromString(yaml, "<test>"))
                .isInstanceOf(PolicyPackValidationException.class)
                .hasMessageContaining("action")
                .hasMessageContaining("required");
    }

    // --- invalid decision type -------------------------------------------------

    @Test
    void rejectsInvalidDecisionType() {
        String yaml = "licenses:\n  MIT:\n    action: maybe\n    reason: Some reason.\n";

        assertThatThrownBy(() -> loader.loadFromString(yaml, "<test>"))
                .isInstanceOf(PolicyPackValidationException.class)
                .hasMessageContaining("allow, warn, deny, unknown");
    }

    @Test
    void acceptsUnknownAsAPerLicenseDecision() {
        String yaml = "licenses:\n  Some-Custom-License:\n    action: unknown\n    reason: Not yet classified.\n";

        PolicyPack pack = loader.loadFromString(yaml, "<test>");

        assertThat(pack.getLicenses()
                       .get("Some-Custom-License")
                       .getAction()).isEqualTo(Decision.UNKNOWN);
    }

    // --- invalid SPDX key --------------------------------------------------------

    @Test
    void rejectsInvalidSpdxSyntaxInLicenseKey() {
        String yaml = "licenses:\n  \"not a valid spdx expr!!\":\n    action: allow\n    reason: Some reason.\n";

        assertThatThrownBy(() -> loader.loadFromString(yaml, "<test>"))
                .isInstanceOf(PolicyPackValidationException.class);
    }

    @Test
    void acceptsACustomNonSpdxButSyntacticallyValidLicenseKey() {
        // requirements-policy-packs.md §11 example: "Internal-Approved" isn't an
        // official SPDX id, but it's a syntactically valid single license-ref token.
        String yaml = "licenses:\n  Internal-Approved:\n    action: allow\n    reason: Pre-approved internal license.\n";

        PolicyPack pack = loader.loadFromString(yaml, "<test>");

        assertThat(pack.getLicenses()).containsKey("Internal-Approved");
    }

    // --- version ----------------------------------------------------------------

    @Test
    void rejectsSemverStringAsVersion() {
        String yaml = "version: \"1.0.0\"\n";

        assertThatThrownBy(() -> loader.loadFromString(yaml, "<test>"))
                .isInstanceOf(PolicyPackValidationException.class)
                .hasMessageContaining("plain integer");
    }

    @Test
    void rejectsFractionalVersion() {
        String yaml = "version: 1.5\n";

        assertThatThrownBy(() -> loader.loadFromString(yaml, "<test>"))
                .isInstanceOf(PolicyPackValidationException.class)
                .hasMessageContaining("plain integer");
    }

    @Test
    void acceptsPlainIntegerVersion() {
        PolicyPack pack = loader.loadFromString("version: 42\n", "<test>");

        assertThat(pack.getVersion()).contains(42);
    }

    // --- extends -----------------------------------------------------------------

    @Test
    void parsesExtends() {
        String yaml = "extends: apache-2.0\n" +
                "licenses:\n  EPL-2.0:\n    action: deny\n    reason: Not permitted downstream.\n";

        PolicyPack pack = loader.loadFromString(yaml, "<test>");

        assertThat(pack.getExtends()).contains("apache-2.0");
        assertThat(pack.getLicenses()).containsKey("EPL-2.0");
    }

    @Test
    void rejectsBlankExtends() {
        assertThatThrownBy(() -> loader.loadFromString("extends: \"\"\n", "<test>"))
                .isInstanceOf(PolicyPackValidationException.class)
                .hasMessageContaining("extends");
    }

    // --- unknown (nested action form) -------------------------------------------

    @Test
    void parsesUnknownActionAllow() {
        PolicyPack pack = loader.loadFromString("unknown:\n  action: allow\n", "<test>");

        assertThat(pack.getUnknown()).contains(UnknownLicenseAction.ALLOW);
    }

    @Test
    void parsesUnknownActionWarn() {
        PolicyPack pack = loader.loadFromString("unknown:\n  action: warn\n", "<test>");

        assertThat(pack.getUnknown()).contains(UnknownLicenseAction.WARN);
    }

    @Test
    void parsesUnknownActionDenyAsFail() {
        PolicyPack pack = loader.loadFromString("unknown:\n  action: deny\n", "<test>");

        assertThat(pack.getUnknown()).contains(UnknownLicenseAction.FAIL);
    }

    @Test
    void unknownActionIsAbsentWhenOmitted() {
        // Deliberately not defaulted at the model level - see PolicyPack.getUnknown()
        // javadoc: PolicyPackResolver needs to tell "not specified" apart from
        // "explicitly specified as unknown" to correctly fall through to a parent pack.
        PolicyPack pack = loader.loadFromString("id: some-pack\n", "<test>");

        assertThat(pack.getUnknown()).isEmpty();
    }

    @Test
    void rejectsInvalidUnknownAction() {
        assertThatThrownBy(() -> loader.loadFromString("unknown:\n  action: fail\n", "<test>"))
                .isInstanceOf(PolicyPackValidationException.class)
                .hasMessageContaining("allow, warn, deny");
    }

    @Test
    void rejectsBareStringUnknown() {
        // The flat-Policy `unknown: fail` form doesn't apply to Policy Packs;
        // it must be a mapping with an 'action' key (requirements-policy-packs.md §9).
        assertThatThrownBy(() -> loader.loadFromString("unknown: warn\n", "<test>"))
                .isInstanceOf(PolicyPackValidationException.class)
                .hasMessageContaining("must be a mapping");
    }

    // --- aliases -----------------------------------------------------------------

    @Test
    void parsesAliases() {
        String yaml = "aliases:\n  Apache License 2.0: Apache-2.0\n";

        PolicyPack pack = loader.loadFromString(yaml, "<test>");

        assertThat(pack.getAliases()).containsEntry("Apache License 2.0", "Apache-2.0");
    }

    @Test
    void rejectsAliasTargetInvalidSpdxSyntax() {
        String yaml = "aliases:\n  Some License: not a valid spdx expr!!\n";

        assertThatThrownBy(() -> loader.loadFromString(yaml, "<test>"))
                .isInstanceOf(PolicyPackValidationException.class);
    }

    // --- §11 organization policy example ----------------------------------------

    @Test
    void parsesTheSection11OrgPolicyStyleExample() {
        String yaml = "extends: apache-2.0\n" +
                "licenses:\n" +
                "  LGPL-3.0:\n" +
                "    action: deny\n" +
                "    reason: Company policy prohibits weak copyleft.\n" +
                "  Internal-Approved:\n" +
                "    action: allow\n" +
                "    reason: Pre-approved internal license.\n";

        PolicyPack pack = loader.loadFromString(yaml, "<test>");

        assertThat(pack.getExtends()).contains("apache-2.0");
        assertThat(pack.getLicenses()
                       .get("LGPL-3.0")
                       .getAction()).isEqualTo(Decision.DENY);
        assertThat(pack.getLicenses()
                       .get("Internal-Approved")
                       .getAction()).isEqualTo(Decision.ALLOW);
    }

    // --- structural validation ----------------------------------------------------

    @Test
    void emptyDocumentProducesEmptyPack() {
        PolicyPack pack = loader.loadFromString("", "<test>");

        assertThat(pack).isEqualTo(PolicyPack.builder()
                                             .build());
    }

    @Test
    void rejectsNonMappingTopLevelDocument() {
        assertThatThrownBy(() -> loader.loadFromString("- MIT\n- Apache-2.0\n", "<test>"))
                .isInstanceOf(PolicyPackValidationException.class)
                .hasMessageContaining("mapping");
    }

    @Test
    void rejectsUnknownTopLevelKey() {
        assertThatThrownBy(() -> loader.loadFromString("nmae: apache-2.0\n", "<test>"))
                .isInstanceOf(PolicyPackValidationException.class)
                .hasMessageContaining("Unknown policy pack key 'nmae'");
    }

    @Test
    void rejectsUnknownRuleKey() {
        String yaml = "licenses:\n  MIT:\n    action: allow\n    reason: ok\n    severity: high\n";

        assertThatThrownBy(() -> loader.loadFromString(yaml, "<test>"))
                .isInstanceOf(PolicyPackValidationException.class)
                .hasMessageContaining("Unknown key 'severity'");
    }

    @Test
    void rejectsMalformedYamlSyntax() {
        assertThatThrownBy(() -> loader.loadFromString("licenses: [MIT, Apache-2.0\n", "<test>"))
                .isInstanceOf(PolicyPackLoadException.class);
    }

    @Test
    void collectsMultipleValidationErrorsInOnePass() {
        String yaml = "nmae: apache-2.0\n" +
                "licenses:\n" +
                "  MIT:\n" +
                "    action: maybe\n";

        assertThatThrownBy(() -> loader.loadFromString(yaml, "<test>"))
                .isInstanceOf(PolicyPackValidationException.class)
                .satisfies(e -> assertThat(((PolicyPackValidationException) e).getErrors()).hasSize(3));
        // 1: unknown top-level key 'nmae'
        // 2: invalid action 'maybe'
        // 3: missing reason
    }

    // --- file-based loading --------------------------------------------------

    @Test
    void loadsFromAnActualFile(@org.junit.jupiter.api.io.TempDir Path tempDir) throws Exception {
        Path packFile = tempDir.resolve("apache-2.0.yml");
        Files.write(packFile, "id: apache-2.0\nversion: 1\n".getBytes());

        PolicyPack pack = loader.load(packFile);

        assertThat(pack.getId()).contains("apache-2.0");
        assertThat(pack.getVersion()).contains(1);
    }

    @Test
    void loadThrowsForMissingFile(@org.junit.jupiter.api.io.TempDir Path tempDir) {
        Path missing = tempDir.resolve("does-not-exist.yml");

        assertThatThrownBy(() -> loader.load(missing))
                .isInstanceOf(PolicyPackLoadException.class)
                .hasCauseInstanceOf(NoSuchFileException.class);
    }
}
