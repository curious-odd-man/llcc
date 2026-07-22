package com.github.curiousoddman.llcc.core.knowledgepack;

import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class YamlKnowledgePackLoaderTest {

    private final YamlKnowledgePackLoader loader = new YamlKnowledgePackLoader();

    // --- the knowledge-packs.md example structure, round-tripped -------------

    @Test
    void parsesTheKnowledgePacksDocExamplePack() {
        String yaml = "id: spdx-core\n" +
                "version: 1.0.0\n" +
                "licenses:\n" +
                "  Apache-2.0:\n" +
                "    name: Apache License 2.0\n" +
                "    spdx: Apache-2.0\n" +
                "    aliases:\n" +
                "      - Apache License Version 2.0\n" +
                "      - Apache 2\n" +
                "    family: Apache\n" +
                "    osiApproved: true\n";

        KnowledgePack pack = loader.loadFromString(yaml, "<test>");

        assertThat(pack.getId()).contains("spdx-core");
        assertThat(pack.getVersion()).contains("1.0.0");
        assertThat(pack.getLicenses()).containsKey("Apache-2.0");

        LicenseFact apache = pack.getLicenses()
                                 .get("Apache-2.0");
        assertThat(apache.getName()).contains("Apache License 2.0");
        assertThat(apache.getSpdx()).contains("Apache-2.0");
        assertThat(apache.getAliases()).containsExactly("Apache License Version 2.0", "Apache 2");
        assertThat(apache.getFamily()).contains("Apache");
        assertThat(apache.isOsiApproved()).isTrue();
    }

    @Test
    void acceptsBareNumericVersionAndNormalizesToString() {
        String yaml = "id: some-pack\nversion: 1\n";

        KnowledgePack pack = loader.loadFromString(yaml, "<test>");

        assertThat(pack.getVersion()).contains("1");
    }

    // --- license characteristics ---------------------------------------------

    @Test
    void parsesCharacteristicsExample() {
        String yaml = "licenses:\n" +
                "  Apache-2.0:\n" +
                "    copyleft: none\n" +
                "    patentGrant: true\n" +
                "    reciprocal: none\n" +
                "    allowsCommercialUse: true\n";

        KnowledgePack pack = loader.loadFromString(yaml, "<test>");

        LicenseFact apache = pack.getLicenses()
                                 .get("Apache-2.0");
        assertThat(apache.getCopyleft()).contains(Copyleft.NONE);
        assertThat(apache.isPatentGrant()).isTrue();
        assertThat(apache.getReciprocal()).contains("none");
        assertThat(apache.isAllowsCommercialUse()).isTrue();
    }

    @Test
    void rejectsInvalidCopyleftValue() {
        String yaml = "licenses:\n  Apache-2.0:\n    copyleft: extreme\n";

        assertThatThrownBy(() -> loader.loadFromString(yaml, "<test>"))
                .isInstanceOf(KnowledgePackValidationException.class)
                .hasMessageContaining("none, weak, strong");
    }

    // --- obligations ----------------------------------------------------------

    @Test
    void parsesObligationsExample() {
        String yaml = "licenses:\n" +
                "  Apache-2.0:\n" +
                "    obligations:\n" +
                "      - include-license\n" +
                "      - include-notice\n" +
                "      - preserve-copyright\n";

        KnowledgePack pack = loader.loadFromString(yaml, "<test>");

        assertThat(pack.getLicenses()
                       .get("Apache-2.0")
                       .getObligations())
                .containsExactly("include-license", "include-notice", "preserve-copyright");
    }

    // --- reference links --------------------------------------------------------

    @Test
    void parsesReferenceLinksExample() {
        String yaml = "licenses:\n" +
                "  Apache-2.0:\n" +
                "    references:\n" +
                "      spdx: https://spdx.org/licenses/Apache-2.0.html\n" +
                "      text: https://www.apache.org/licenses/LICENSE-2.0.txt\n" +
                "      osi: https://opensource.org/license/apache-2-0\n";

        KnowledgePack pack = loader.loadFromString(yaml, "<test>");

        assertThat(pack.getLicenses()
                       .get("Apache-2.0")
                       .getReferences())
                .containsEntry("spdx", "https://spdx.org/licenses/Apache-2.0.html")
                .containsEntry("text", "https://www.apache.org/licenses/LICENSE-2.0.txt")
                .containsEntry("osi", "https://opensource.org/license/apache-2-0");
    }

    // --- license-level validation --------------------------------------------

    @Test
    void rejectsUnknownLicenseFactKey() {
        String yaml = "licenses:\n  Apache-2.0:\n    approved: true\n";

        assertThatThrownBy(() -> loader.loadFromString(yaml, "<test>"))
                .isInstanceOf(KnowledgePackValidationException.class)
                .hasMessageContaining("Unknown");
    }

    @Test
    void rejectsInvalidSpdxSyntaxInSpdxField() {
        String yaml = "licenses:\n  Apache-2.0:\n    spdx: not a valid spdx expr!!\n";

        assertThatThrownBy(() -> loader.loadFromString(yaml, "<test>"))
                .isInstanceOf(KnowledgePackValidationException.class);
    }

    @Test
    void rejectsNonBooleanOsiApproved() {
        String yaml = "licenses:\n  Apache-2.0:\n    osiApproved: yes-please\n";

        assertThatThrownBy(() -> loader.loadFromString(yaml, "<test>"))
                .isInstanceOf(KnowledgePackValidationException.class)
                .hasMessageContaining("must be a boolean");
    }

    @Test
    void rejectsNonMappingLicensesEntry() {
        String yaml = "licenses:\n  Apache-2.0: just a string\n";

        assertThatThrownBy(() -> loader.loadFromString(yaml, "<test>"))
                .isInstanceOf(KnowledgePackValidationException.class)
                .hasMessageContaining("must be a mapping");
    }

    // --- structural validation ------------------------------------------------

    @Test
    void emptyDocumentProducesEmptyPack() {
        KnowledgePack pack = loader.loadFromString("", "<test>");

        assertThat(pack).isEqualTo(KnowledgePack.builder()
                                                .build());
    }

    @Test
    void blankDocumentProducesEmptyPack() {
        KnowledgePack pack = loader.loadFromString("   \n\n", "<test>");

        assertThat(pack).isEqualTo(KnowledgePack.builder()
                                                .build());
    }

    @Test
    void rejectsNonMappingTopLevelDocument() {
        assertThatThrownBy(() -> loader.loadFromString("- MIT\n- Apache-2.0\n", "<test>"))
                .isInstanceOf(KnowledgePackValidationException.class)
                .hasMessageContaining("mapping");
    }

    @Test
    void rejectsUnknownTopLevelKey() {
        assertThatThrownBy(() -> loader.loadFromString("licences:\n  MIT: {}\n", "<test>"))
                .isInstanceOf(KnowledgePackValidationException.class)
                .hasMessageContaining("Unknown knowledge pack key 'licences'");
    }

    @Test
    void rejectsMalformedYamlSyntax() {
        assertThatThrownBy(() -> loader.loadFromString("licenses: [MIT, Apache-2.0\n", "<test>"))
                .isInstanceOf(KnowledgePackLoadException.class);
    }

    @Test
    void rejectsBlankId() {
        assertThatThrownBy(() -> loader.loadFromString("id: \"\"\n", "<test>"))
                .isInstanceOf(KnowledgePackValidationException.class)
                .hasMessageContaining("'id'");
    }

    @Test
    void collectsMultipleValidationErrorsInOnePass() {
        String yaml = "licences:\n" +
                "  - GPL-3.0\n" +
                "licenses:\n" +
                "  Apache-2.0:\n" +
                "    copyleft: extreme\n" +
                "    osiApproved: not-a-bool\n";

        assertThatThrownBy(() -> loader.loadFromString(yaml, "<test>"))
                .isInstanceOf(KnowledgePackValidationException.class)
                .satisfies(e -> assertThat(((KnowledgePackValidationException) e).getErrors()).hasSize(3));
    }

    // --- file-based loading --------------------------------------------------

    @Test
    void loadsFromAnActualFile(@org.junit.jupiter.api.io.TempDir Path tempDir) throws Exception {
        Path packFile = tempDir.resolve("spdx-core.yml");
        Files.write(packFile, "id: spdx-core\nversion: 1.0.0\n".getBytes());

        KnowledgePack pack = loader.load(packFile);

        assertThat(pack.getId()).contains("spdx-core");
    }

    @Test
    void loadThrowsForMissingFile(@org.junit.jupiter.api.io.TempDir Path tempDir) {
        Path missing = tempDir.resolve("does-not-exist.yml");

        assertThatThrownBy(() -> loader.load(missing))
                .isInstanceOf(KnowledgePackLoadException.class)
                .hasCauseInstanceOf(NoSuchFileException.class);
    }
}
