package com.github.curiousoddman.llcc.core.knowledgepack;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Covers the four top-level maps in a Knowledge Pack that aren't the
 * per-license {@code licenses:} block itself: {@code aliases}, {@code
 * expressions}, {@code detection}, {@code deprecated} — one test group per
 * concern, mirroring {@code YamlPolicyLoaderTest}'s section layout.
 */
class KnowledgePackAncillaryMapsTest {

    private final YamlKnowledgePackLoader loader = new YamlKnowledgePackLoader();

    // --- aliases ---------------------------------------------------------------

    @Test
    void parsesAliasesExample() {
        String yaml = "aliases:\n" +
                "  Apache License Version 2.0: Apache-2.0\n" +
                "  Apache 2: Apache-2.0\n";

        KnowledgePack pack = loader.loadFromString(yaml, "<test>");

        assertThat(pack.getAliases())
                .containsEntry("Apache License Version 2.0", "Apache-2.0")
                .containsEntry("Apache 2", "Apache-2.0");
    }

    @Test
    void rejectsAliasTargetThatIsNotValidSpdxSyntax() {
        String yaml = "aliases:\n  Some License: not a valid spdx expr!!\n";

        assertThatThrownBy(() -> loader.loadFromString(yaml, "<test>"))
                .isInstanceOf(KnowledgePackValidationException.class);
    }

    @Test
    void rejectsNonMappingAliases() {
        assertThatThrownBy(() -> loader.loadFromString("aliases:\n  - Apache-2.0\n", "<test>"))
                .isInstanceOf(KnowledgePackValidationException.class)
                .hasMessageContaining("'aliases' must be a mapping");
    }

    // --- expressions -------------------------------------------------------------

    @Test
    void parsesExpressionsExample() {
        String yaml = "expressions:\n" +
                "  GPL-2.0 WITH Classpath-exception-2.0:\n" +
                "    kind: exception\n" +
                "  MIT OR Apache-2.0:\n" +
                "    kind: or\n";

        KnowledgePack pack = loader.loadFromString(yaml, "<test>");

        assertThat(pack.getExpressions())
                .containsEntry("GPL-2.0 WITH Classpath-exception-2.0", ExpressionKind.EXCEPTION)
                .containsEntry("MIT OR Apache-2.0", ExpressionKind.OR);
    }

    @Test
    void rejectsInvalidExpressionKind() {
        String yaml = "expressions:\n  MIT OR Apache-2.0:\n    kind: maybe\n";

        assertThatThrownBy(() -> loader.loadFromString(yaml, "<test>"))
                .isInstanceOf(KnowledgePackValidationException.class)
                .hasMessageContaining("and, or, exception");
    }

    @Test
    void rejectsInvalidSpdxSyntaxInExpressionKey() {
        String yaml = "expressions:\n  not a valid expr !!:\n    kind: or\n";

        assertThatThrownBy(() -> loader.loadFromString(yaml, "<test>"))
                .isInstanceOf(KnowledgePackValidationException.class);
    }

    @Test
    void rejectsExpressionEntryMissingKind() {
        String yaml = "expressions:\n  MIT OR Apache-2.0:\n    note: no kind here\n";

        assertThatThrownBy(() -> loader.loadFromString(yaml, "<test>"))
                .isInstanceOf(KnowledgePackValidationException.class)
                .hasMessageContaining("kind");
    }

    // --- detection ---------------------------------------------------------------

    @Test
    void parsesDetectionHintsExample() {
        String yaml = "detection:\n" +
                "  MIT:\n" +
                "    contains:\n" +
                "      - Permission is hereby granted\n" +
                "  Apache-2.0:\n" +
                "    contains:\n" +
                "      - Licensed under the Apache License, Version 2.0\n";

        KnowledgePack pack = loader.loadFromString(yaml, "<test>");

        assertThat(pack.getDetection()
                       .get("MIT")).containsExactly("Permission is hereby granted");
        assertThat(pack.getDetection()
                       .get("Apache-2.0"))
                .containsExactly("Licensed under the Apache License, Version 2.0");
    }

    @Test
    void rejectsDetectionEntryMissingContains() {
        String yaml = "detection:\n  MIT:\n    hints:\n      - something\n";

        assertThatThrownBy(() -> loader.loadFromString(yaml, "<test>"))
                .isInstanceOf(KnowledgePackValidationException.class)
                .hasMessageContaining("contains");
    }

    // --- deprecated ------------------------------------------------------------

    @Test
    void parsesDeprecationMappingExample() {
        String yaml = "deprecated:\n" +
                "  GPL-2.0:\n" +
                "    replacement: GPL-2.0-only\n";

        KnowledgePack pack = loader.loadFromString(yaml, "<test>");

        assertThat(pack.getDeprecated()).containsEntry("GPL-2.0", "GPL-2.0-only");
    }

    @Test
    void rejectsDeprecatedEntryMissingReplacement() {
        String yaml = "deprecated:\n  GPL-2.0:\n    note: outdated\n";

        assertThatThrownBy(() -> loader.loadFromString(yaml, "<test>"))
                .isInstanceOf(KnowledgePackValidationException.class)
                .hasMessageContaining("replacement");
    }

    @Test
    void rejectsInvalidSpdxSyntaxInDeprecatedReplacement() {
        String yaml = "deprecated:\n  GPL-2.0:\n    replacement: not a valid expr !!\n";

        assertThatThrownBy(() -> loader.loadFromString(yaml, "<test>"))
                .isInstanceOf(KnowledgePackValidationException.class);
    }
}
