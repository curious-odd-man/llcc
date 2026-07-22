package com.github.curiousoddman.llcc.core.report;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import static org.assertj.core.api.Assertions.assertThat;

class ReportGeneratorFactoryTest {

    @ParameterizedTest
    @EnumSource(ReportFormat.class)
    void returnsAGeneratorMatchingTheRequestedFormat(ReportFormat format) {
        ReportGenerator generator = ReportGeneratorFactory.forFormat(format);

        assertThat(generator.getFormat()).isEqualTo(format);
    }

    @Test
    void returnsAFreshInstanceEachTime() {
        ReportGenerator first  = ReportGeneratorFactory.forFormat(ReportFormat.JSON);
        ReportGenerator second = ReportGeneratorFactory.forFormat(ReportFormat.JSON);

        assertThat(first).isNotSameAs(second);
        assertThat(first).isInstanceOf(JsonReportGenerator.class);
    }
}
