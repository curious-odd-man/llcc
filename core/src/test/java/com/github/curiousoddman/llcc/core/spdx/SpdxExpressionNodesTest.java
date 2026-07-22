package com.github.curiousoddman.llcc.core.spdx;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class SpdxExpressionNodesTest {

    @Test
    void licenseIdRejectsNullOrEmptyIdentifier() {
        assertThatThrownBy(() -> new LicenseIdExpression(null, false))
                .isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> new LicenseIdExpression("", false))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void licenseIdEqualityConsidersOrLaterFlag() {
        LicenseIdExpression gpl        = new LicenseIdExpression("GPL-2.0", false);
        LicenseIdExpression gplOrLater = new LicenseIdExpression("GPL-2.0", true);

        assertThat(gpl).isNotEqualTo(gplOrLater);
        assertThat(gpl).isEqualTo(new LicenseIdExpression("GPL-2.0", false));
    }

    @Test
    void licenseIdDetectsLicenseRefPrefix() {
        assertThat(new LicenseIdExpression("LicenseRef-foo", false).isLicenseRef()).isTrue();
        assertThat(new LicenseIdExpression("MIT", false).isLicenseRef()).isFalse();
    }

    @Test
    void withExpressionRejectsNullOrEmptyExceptionId() {
        LicenseIdExpression license = new LicenseIdExpression("GPL-2.0-only", false);

        assertThatThrownBy(() -> new WithExpression(license, null))
                .isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> new WithExpression(license, ""))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new WithExpression(null, "Classpath-exception-2.0"))
                .isInstanceOf(NullPointerException.class);
    }

    @Test
    void andAndOrRejectNullOperands() {
        LicenseIdExpression mit = new LicenseIdExpression("MIT", false);

        assertThatThrownBy(() -> new AndExpression(null, mit)).isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> new AndExpression(mit, null)).isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> new OrExpression(null, mit)).isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> new OrExpression(mit, null)).isInstanceOf(NullPointerException.class);
    }

    @Test
    void toStringDelegatesToCanonicalString() {
        AndExpression and = new AndExpression(
                new LicenseIdExpression("MIT", false),
                new LicenseIdExpression("Apache-2.0", false)
        );

        assertThat(and.toString()).isEqualTo(and.toCanonicalString())
                                  .isEqualTo("MIT AND Apache-2.0");
    }

    @Test
    void withExpressionCanonicalStringFormat() {
        WithExpression with = new WithExpression(
                new LicenseIdExpression("GPL-2.0-only", false), "Classpath-exception-2.0"
        );

        assertThat(with.toCanonicalString()).isEqualTo("GPL-2.0-only WITH Classpath-exception-2.0");
    }
}
