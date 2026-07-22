package com.github.curiousoddman.llcc.core.report;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

import java.util.stream.StreamSupport;

import static org.assertj.core.api.Assertions.assertThat;

class JsonReportGeneratorTest {

    private final JsonReportGenerator generator    = new JsonReportGenerator();
    private final ObjectMapper        objectMapper = new ObjectMapper();

    @Test
    void reportsCorrectFormat() {
        assertThat(generator.getFormat()).isEqualTo(ReportFormat.JSON);
    }

    @Test
    void producesValidJsonWithStatusSummaryAndDependencies() throws Exception {
        String json = generator.generate(ReportModelFixtures.sampleModel());

        JsonNode root = objectMapper.readTree(json);

        assertThat(root.get("status")
                       .asText()).isEqualTo("FAIL");
        assertThat(root.get("summary")
                       .get("total")
                       .asLong()).isEqualTo(4L);
        assertThat(root.get("summary")
                       .get("fail")
                       .asLong()).isEqualTo(1L);
        assertThat(root.get("dependencies")).hasSize(4);
    }

    @Test
    void dependencyNodeContainsAllFields() throws Exception {
        String   json = generator.generate(ReportModelFixtures.sampleModel());
        JsonNode root = objectMapper.readTree(json);

        JsonNode failEntry = StreamSupport.stream(root.get("dependencies")
                                                      .spliterator(), false)
                                          .filter(n -> n.get("dependency")
                                                        .asText()
                                                        .equals("org.foo:foo-lib:1.2.3"))
                                          .findFirst()
                                          .orElseThrow();

        assertThat(failEntry.get("status")
                            .asText()).isEqualTo("FAIL");
        assertThat(failEntry.get("license")
                            .asText()).isEqualTo("GPL-3.0");
        assertThat(failEntry.get("licenseSource")
                            .asText()).isEqualTo("MAVEN_POM");
        assertThat(failEntry.get("matchedRule")
                            .asText()).isEqualTo("deny:GPL-3.0");
        assertThat(failEntry.get("direct")
                            .asBoolean()).isFalse();
        assertThat(failEntry.get("dependencyPath")).hasSize(3);
        assertThat(failEntry.get("possibleActions")).hasSize(2);
    }

    @Test
    void missingLicenseSerializesAsNull() throws Exception {
        String   json = generator.generate(ReportModelFixtures.sampleModel());
        JsonNode root = objectMapper.readTree(json);

        JsonNode unknownEntry = StreamSupport.stream(root.get("dependencies")
                                                         .spliterator(), false)
                                             .filter(n -> n.get("dependency")
                                                           .asText()
                                                           .contains("sqlite-jdbc"))
                                             .findFirst()
                                             .orElseThrow();

        assertThat(unknownEntry.get("license")
                               .isNull()).isTrue();
        assertThat(unknownEntry.get("licenseSource")
                               .isNull()).isTrue();
        assertThat(unknownEntry.get("matchedRule")
                               .isNull()).isTrue();
    }

    @Test
    void emptyModelProducesEmptyDependenciesArray() throws Exception {
        String   json = generator.generate(ReportModelFixtures.emptyModel());
        JsonNode root = objectMapper.readTree(json);

        assertThat(root.get("status")
                       .asText()).isEqualTo("PASS");
        assertThat(root.get("dependencies")).isEmpty();
    }
}
