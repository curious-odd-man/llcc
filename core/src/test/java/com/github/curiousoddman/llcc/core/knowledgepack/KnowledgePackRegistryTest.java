package com.github.curiousoddman.llcc.core.knowledgepack;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class KnowledgePackRegistryTest {

    // --- registration-order precedence ----------------------------------------

    @Test
    void resolveAliasChecksPacksInRegistrationOrderFirstMatchWins() {
        KnowledgePack first = KnowledgePack.builder()
                                           .aliases(Map.of("Foo License", "Foo-1.0"))
                                           .build();
        KnowledgePack second = KnowledgePack.builder()
                                            .aliases(Map.of("Foo License", "Foo-2.0", "Bar License", "Bar-1.0"))
                                            .build();
        KnowledgePackRegistry registry = KnowledgePackRegistry.of(first, second);

        assertThat(registry.resolveAlias("Foo License")).contains("Foo-1.0");
        assertThat(registry.resolveAlias("Bar License")).contains("Bar-1.0");
        assertThat(registry.resolveAlias("Unknown License")).isEmpty();
    }

    @Test
    void factsForChecksPacksInRegistrationOrderFirstMatchWins() {
        LicenseFact           firstFact  = LicenseFact.builder()
                                                      .name("First")
                                                      .spdx("Foo-1.0")
                                                      .build();
        LicenseFact           secondFact = LicenseFact.builder()
                                                      .name("Second")
                                                      .spdx("Foo-1.0")
                                                      .build();
        KnowledgePack         first      = KnowledgePack.builder()
                                                        .licenses(Map.of("Foo-1.0", firstFact))
                                                        .build();
        KnowledgePack         second     = KnowledgePack.builder()
                                                        .licenses(Map.of("Foo-1.0", secondFact))
                                                        .build();
        KnowledgePackRegistry registry   = KnowledgePackRegistry.of(first, second);

        assertThat(registry.factsFor("Foo-1.0")).contains(firstFact);
    }

    @Test
    void factsForReturnsEmptyWhenNoPackHasTheLicense() {
        KnowledgePackRegistry registry = KnowledgePackRegistry.of(KnowledgePack.builder()
                                                                               .build());

        assertThat(registry.factsFor("Nonexistent")).isEmpty();
    }

    @Test
    void detectionHintsCombinesAcrossPacksFirstPackWinsPerKey() {
        KnowledgePack first = KnowledgePack.builder()
                                           .detection(Map.of("MIT", List.of("hint-a")))
                                           .build();
        KnowledgePack second = KnowledgePack.builder()
                                            .detection(Map.of("MIT", List.of("hint-b"), "Apache-2.0", List.of("hint-c")))
                                            .build();
        KnowledgePackRegistry registry = KnowledgePackRegistry.of(first, second);

        Map<String, List<String>> hints = registry.detectionHints();
        assertThat(hints.get("MIT")).containsExactly("hint-a");
        assertThat(hints.get("Apache-2.0")).containsExactly("hint-c");
    }

    @Test
    void nullLookupsReturnEmptyRatherThanThrowing() {
        KnowledgePackRegistry registry = KnowledgePackRegistry.of(KnowledgePack.builder()
                                                                               .build());

        assertThat(registry.resolveAlias(null)).isEmpty();
        assertThat(registry.factsFor(null)).isEmpty();
    }

    // --- the built-in spdx-core pack ------------------------------------------

    private static final List<String> BUILT_IN_LICENSE_IDS = List.of(
            "MIT", "Apache-2.0", "BSD-2-Clause", "BSD-3-Clause", "MPL-2.0", "EPL-2.0",
            "LGPL-2.1", "LGPL-3.0", "GPL-2.0", "GPL-3.0", "AGPL-3.0"
    );

    @Test
    void buildInLoadsTheBundledSpdxCorePack() {
        KnowledgePackRegistry registry = KnowledgePackRegistry.buildIn();

        assertThat(registry.getPacks()).hasSize(1);
        KnowledgePack pack = registry.getPacks()
                                     .get(0);
        assertThat(pack.getId()).contains("spdx-core");
        assertThat(pack.getVersion()).contains("1.0.0");
    }

    @Test
    void buildInPackHasFactsForEveryBuiltInLicense() {
        KnowledgePackRegistry registry = KnowledgePackRegistry.buildIn();

        for (String spdxId : BUILT_IN_LICENSE_IDS) {
            assertThat(registry.factsFor(spdxId))
                    .as("facts for " + spdxId)
                    .isPresent();
            assertThat(registry.factsFor(spdxId)
                               .get()
                               .getSpdx()).contains(spdxId);
        }
    }

    @Test
    void buildInPackClassifiesCopyleftStrengthCorrectly() {
        KnowledgePackRegistry registry = KnowledgePackRegistry.buildIn();

        assertThat(registry.factsFor("MIT")
                           .get()
                           .getCopyleft()).contains(Copyleft.NONE);
        assertThat(registry.factsFor("Apache-2.0")
                           .get()
                           .getCopyleft()).contains(Copyleft.NONE);
        assertThat(registry.factsFor("MPL-2.0")
                           .get()
                           .getCopyleft()).contains(Copyleft.WEAK);
        assertThat(registry.factsFor("LGPL-2.1")
                           .get()
                           .getCopyleft()).contains(Copyleft.WEAK);
        assertThat(registry.factsFor("LGPL-3.0")
                           .get()
                           .getCopyleft()).contains(Copyleft.WEAK);
        assertThat(registry.factsFor("GPL-2.0")
                           .get()
                           .getCopyleft()).contains(Copyleft.STRONG);
        assertThat(registry.factsFor("GPL-3.0")
                           .get()
                           .getCopyleft()).contains(Copyleft.STRONG);
        assertThat(registry.factsFor("AGPL-3.0")
                           .get()
                           .getCopyleft()).contains(Copyleft.STRONG);
    }

    @Test
    void buildInPackResolvesCommonAliases() {
        KnowledgePackRegistry registry = KnowledgePackRegistry.buildIn();

        assertThat(registry.resolveAlias("The MIT License")).contains("MIT");
        assertThat(registry.resolveAlias("Apache License 2.0")).contains("Apache-2.0");
        assertThat(registry.resolveAlias("Apache 2")).contains("Apache-2.0");
        assertThat(registry.resolveAlias("New BSD License")).contains("BSD-3-Clause");
        assertThat(registry.resolveAlias("GNU General Public License v3.0")).contains("GPL-3.0");
    }

    @Test
    void buildInPackHasDetectionHintsForEveryBuiltInLicense() {
        KnowledgePackRegistry registry = KnowledgePackRegistry.buildIn();

        Map<String, List<String>> hints = registry.detectionHints();
        for (String spdxId : BUILT_IN_LICENSE_IDS) {
            assertThat(hints).as("detection hints for " + spdxId)
                             .containsKey(spdxId);
            assertThat(hints.get(spdxId)).isNotEmpty();
        }
    }
}
