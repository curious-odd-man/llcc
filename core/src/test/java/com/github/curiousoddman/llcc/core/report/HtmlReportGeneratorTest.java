package com.github.curiousoddman.llcc.core.report;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class HtmlReportGeneratorTest {

    private final HtmlReportGenerator generator = new HtmlReportGenerator();

    @Test
    void reportsCorrectFormat() {
        assertThat(generator.getFormat()).isEqualTo(ReportFormat.HTML);
    }

    @Test
    void producesSelfContainedHtmlDocument() {
        String html = generator.generate(ReportModelFixtures.sampleModel());

        assertThat(html).startsWith("<!DOCTYPE html>");
        assertThat(html).contains("<style>");
        assertThat(html).doesNotContain("<link ");
        assertThat(html).doesNotContain("<script src=");
        assertThat(html).contains("<h1>License Report</h1>");
    }

    @Test
    void escapesHtmlSensitiveCharactersInReason() {
        String html = generator.generate(ReportModelFixtures.sampleModel());

        assertThat(html).contains("&quot;organization&quot;");
        assertThat(html).doesNotContain("\"organization\" policy");
    }

    @Test
    void includesDependencyRowsAndDetailBlocks() {
        String html = generator.generate(ReportModelFixtures.sampleModel());

        assertThat(html).contains("org.foo:foo-lib:1.2.3");
        assertThat(html).contains("class=\"status-fail\"");
        assertThat(html).contains("class=\"status-pass\"");
        assertThat(html).contains("Possible actions");
        assertThat(html).contains("replace dependency");
    }

    @Test
    void emptyModelStillRendersValidDocument() {
        String html = generator.generate(ReportModelFixtures.emptyModel());

        assertThat(html).startsWith("<!DOCTYPE html>");
        assertThat(html).contains("Status: PASS");
    }
}
