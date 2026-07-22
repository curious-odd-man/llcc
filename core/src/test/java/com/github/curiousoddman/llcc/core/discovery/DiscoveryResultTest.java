package com.github.curiousoddman.llcc.core.discovery;

import com.github.curiousoddman.llcc.core.dependency.Dependency;
import com.github.curiousoddman.llcc.core.dependency.DependencyCoordinates;
import com.github.curiousoddman.llcc.core.dependency.DependencyScope;
import com.github.curiousoddman.llcc.core.license.License;
import com.github.curiousoddman.llcc.core.license.LicenseSource;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class DiscoveryResultTest {

    private static Dependency dep() {
        return Dependency.builder(new DependencyCoordinates("com.example", "lib", "1.0"), DependencyScope.COMPILE)
                         .build();
    }

    @Test
    void emptyCandidatesYieldsNoResolvedLicenseAndNoConflict() {
        DiscoveryResult result = new DiscoveryResult(dep(), List.of());

        assertThat(result.getResolvedLicense()).isEmpty();
        assertThat(result.isConflicting()).isFalse();
        assertThat(result.getCandidates()).isEmpty();
    }

    @Test
    void singleCandidateIsResolvedAndNeverConflicting() {
        License         license = new License("Apache-2.0", LicenseSource.MAVEN_POM);
        DiscoveryResult result  = new DiscoveryResult(dep(), List.of(license));

        assertThat(result.getResolvedLicense()).contains(license);
        assertThat(result.isConflicting()).isFalse();
    }

    @Test
    void firstCandidateWinsAsResolvedLicense() {
        License         first  = new License("Apache-2.0", LicenseSource.SPDX_METADATA);
        License         second = new License("MIT", LicenseSource.MAVEN_POM);
        DiscoveryResult result = new DiscoveryResult(dep(), List.of(first, second));

        assertThat(result.getResolvedLicense()).contains(first);
    }

    @Test
    void agreeingCandidatesAreNotConflicting() {
        License         first  = new License("Apache-2.0", LicenseSource.SPDX_METADATA);
        License         second = new License("apache-2.0", LicenseSource.MAVEN_POM);
        DiscoveryResult result = new DiscoveryResult(dep(), List.of(first, second));

        assertThat(result.isConflicting()).isFalse();
    }

    @Test
    void disagreeingCandidatesAreConflicting() {
        License         first  = new License("Apache-2.0", LicenseSource.SPDX_METADATA);
        License         second = new License("GPL-3.0", LicenseSource.JAR_MANIFEST);
        DiscoveryResult result = new DiscoveryResult(dep(), List.of(first, second));

        assertThat(result.isConflicting()).isTrue();
        assertThat(result.getResolvedLicense()).contains(first);
    }

    @Test
    void describeCandidatesFormatsIdentifierAndSource() {
        License         license = new License("MIT", LicenseSource.JAR_MANIFEST);
        DiscoveryResult result  = new DiscoveryResult(dep(), List.of(license));

        assertThat(result.describeCandidates()).containsExactly("MIT (JAR_MANIFEST)");
    }

    @Test
    void candidatesListIsUnmodifiable() {
        DiscoveryResult result = new DiscoveryResult(dep(), List.of());

        assertThatThrownBy(() -> result.getCandidates()
                                       .add(new License("MIT", LicenseSource.MAVEN_POM)))
                .isInstanceOf(UnsupportedOperationException.class);
    }
}
