package com.github.curiousoddman.llcc.core.license;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class LicenseTest {

    @Test
    void twoArgConstructorLeavesRawTextEmpty() {
        License license = new License("Apache-2.0", LicenseSource.MAVEN_POM);

        assertThat(license.getIdentifier()).isEqualTo("Apache-2.0");
        assertThat(license.getSource()).isEqualTo(LicenseSource.MAVEN_POM);
        assertThat(license.getRawText()).isEmpty();
    }

    @Test
    void threeArgConstructorCapturesRawText() {
        License license = new License("Apache-2.0", LicenseSource.MAVEN_POM, "The Apache Software License, Version 2.0");

        assertThat(license.getRawText()).contains("The Apache Software License, Version 2.0");
    }

    @Test
    void rejectsNullIdentifierAndSource() {
        assertThatThrownBy(() -> new License(null, LicenseSource.JAR_MANIFEST))
                .isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> new License("MIT", null))
                .isInstanceOf(NullPointerException.class);
    }

    @Test
    void equalityIsValueBasedIncludingRawText() {
        License a                = new License("MIT", LicenseSource.JAR_MANIFEST, "MIT License");
        License b                = new License("MIT", LicenseSource.JAR_MANIFEST, "MIT License");
        License differentRawText = new License("MIT", LicenseSource.JAR_MANIFEST, "The MIT License");

        assertThat(a).isEqualTo(b)
                     .hasSameHashCodeAs(b);
        assertThat(a).isNotEqualTo(differentRawText);
    }

    @Test
    void discoveryPriorityOrderMatchesRequirementsSection6Point2() {
        // Manual overrides > SPDX metadata > Maven POM > Gradle metadata > JAR manifest > LICENSE/COPYING > external
        assertThat(LicenseSource.MANUAL_OVERRIDE.ordinal()).isLessThan(LicenseSource.SPDX_METADATA.ordinal());
        assertThat(LicenseSource.SPDX_METADATA.ordinal()).isLessThan(LicenseSource.MAVEN_POM.ordinal());
        assertThat(LicenseSource.MAVEN_POM.ordinal()).isLessThan(LicenseSource.GRADLE_METADATA.ordinal());
        assertThat(LicenseSource.GRADLE_METADATA.ordinal()).isLessThan(LicenseSource.JAR_MANIFEST.ordinal());
        assertThat(LicenseSource.JAR_MANIFEST.ordinal()).isLessThan(LicenseSource.LICENSE_FILE_SCAN.ordinal());
        assertThat(LicenseSource.LICENSE_FILE_SCAN.ordinal()).isLessThan(LicenseSource.EXTERNAL_PROVIDER.ordinal());
    }
}
