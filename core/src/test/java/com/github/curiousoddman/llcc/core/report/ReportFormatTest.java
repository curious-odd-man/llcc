package com.github.curiousoddman.llcc.core.report;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ReportFormatTest {

    @ParameterizedTest
    @CsvSource({
            "console, CONSOLE",
            "JSON, JSON",
            "xml, XML",
            "Markdown, MARKDOWN",
            "md, MARKDOWN",
            "html, HTML"
    })
    void parsesKnownConfigValuesCaseInsensitively(String raw, ReportFormat expected) {
        assertThat(ReportFormat.fromConfigValue(raw)).isEqualTo(expected);
    }

    @Test
    void rejectsUnknownFormat() {
        assertThatThrownBy(() -> ReportFormat.fromConfigValue("sarif"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("sarif");
    }

    @Test
    void consoleHasNoFileExtension() {
        assertThat(ReportFormat.CONSOLE.getFileExtension()).isEmpty();
        assertThat(ReportFormat.CONSOLE.isFileBased()).isFalse();
    }

    @Test
    void fileBasedFormatsHaveExtensions() {
        assertThat(ReportFormat.JSON.getFileExtension()).contains("json");
        assertThat(ReportFormat.XML.getFileExtension()).contains("xml");
        assertThat(ReportFormat.MARKDOWN.getFileExtension()).contains("md");
        assertThat(ReportFormat.HTML.getFileExtension()).contains("html");
        assertThat(ReportFormat.JSON.isFileBased()).isTrue();
    }
}
