package com.github.curiousoddman.llcc.core.report;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class MarkdownReportGeneratorTest {

    private final MarkdownReportGenerator generator = new MarkdownReportGenerator();

    @Test
    void reportsCorrectFormat() {
        assertThat(generator.getFormat()).isEqualTo(ReportFormat.MARKDOWN);
    }

    @Test
    void includesHeadingSummaryAndDependencyTables() {
        String markdown = generator.generate(ReportModelFixtures.sampleModel());

        assertThat(markdown).contains("# License Report");
        assertThat(markdown).contains("**Status:** FAIL");
        assertThat(markdown).contains("## Summary");
        assertThat(markdown).contains("## Dependencies");
        assertThat(markdown).contains("| org.foo:foo-lib:1.2.3 | RUNTIME | FAIL | GPL-3.0 |");
    }

    @Test
    void escapesPipeCharactersInDependencyTableCells() {
        String markdown = generator.generate(ReportModelFixtures.sampleModel());

        String tableSection = markdown.substring(markdown.indexOf("## Dependencies"), markdown.indexOf("## Details"));
        assertThat(tableSection).contains("\\|");
        assertThat(tableSection).doesNotContain("organization\" policy | see docs");
    }

    @Test
    void detailsSectionShowsPathAsArrowChain() {
        String markdown = generator.generate(ReportModelFixtures.sampleModel());

        assertThat(markdown).contains("## Details");
        assertThat(markdown).contains("### org.foo:foo-lib:1.2.3");
        assertThat(markdown).contains("com.app:app:1.0.0 \u2192 com.spring:spring:5.0.0 \u2192 org.foo:foo-lib:1.2.3");
        assertThat(markdown).contains("- replace dependency");
    }

    @Test
    void omitsDetailsSectionForEmptyModel() {
        String markdown = generator.generate(ReportModelFixtures.emptyModel());

        assertThat(markdown).doesNotContain("## Details");
    }
}
