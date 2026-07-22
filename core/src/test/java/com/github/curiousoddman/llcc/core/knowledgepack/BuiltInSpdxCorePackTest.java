package com.github.curiousoddman.llcc.core.knowledgepack;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Asserts that the bundled {@code spdx-core} Knowledge Pack resource itself
 * parses and validates cleanly, independent of {@link KnowledgePackRegistry}
 * — this catches typos in the resource file at test time rather than at
 * first use (docs/implementation-plan-packs.md Phase 16 "Tests").
 */
class BuiltInSpdxCorePackTest {

    private static final String RESOURCE_PATH          = "/knowledge-packs/spdx-core/1.0.0.yml";
    private static final int    EXPECTED_LICENSE_COUNT = 11;

    @Test
    void bundledResourceParsesAndValidatesCleanly() throws IOException {
        String yaml = readResource();

        // Throws KnowledgePackValidationException / KnowledgePackLoadException on any
        // schema or syntax problem - reaching the assertions below is the actual test.
        KnowledgePack pack = new YamlKnowledgePackLoader().loadFromString(yaml, RESOURCE_PATH);

        assertThat(pack.getId()).contains("spdx-core");
        assertThat(pack.getVersion()).contains("1.0.0");
        assertThat(pack.getLicenses()).hasSize(EXPECTED_LICENSE_COUNT);
    }

    @Test
    void everyLicenseKeyMatchesItsOwnSpdxField() throws IOException {
        KnowledgePack pack = new YamlKnowledgePackLoader().loadFromString(readResource(), RESOURCE_PATH);

        pack.getLicenses()
            .forEach((key, fact) ->
                    assertThat(fact.getSpdx()).as("spdx field for '" + key + "'")
                                              .contains(key));
    }

    @Test
    void everyAliasTargetPointsToADeclaredLicense() throws IOException {
        KnowledgePack pack = new YamlKnowledgePackLoader().loadFromString(readResource(), RESOURCE_PATH);

        pack.getAliases()
            .forEach((label, target) ->
                    assertThat(pack.getLicenses()).as("alias '" + label + "' target")
                                                  .containsKey(target));
    }

    private static String readResource() throws IOException {
        try (InputStream in = BuiltInSpdxCorePackTest.class.getResourceAsStream(RESOURCE_PATH)) {
            assertThat(in).as("bundled resource " + RESOURCE_PATH)
                          .isNotNull();
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }
    }
}
