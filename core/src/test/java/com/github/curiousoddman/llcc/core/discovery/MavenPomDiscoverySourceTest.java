package com.github.curiousoddman.llcc.core.discovery;

import com.github.curiousoddman.llcc.core.dependency.Dependency;
import com.github.curiousoddman.llcc.core.dependency.DependencyCoordinates;
import com.github.curiousoddman.llcc.core.dependency.DependencyScope;
import com.github.curiousoddman.llcc.core.license.License;
import com.github.curiousoddman.llcc.core.license.LicenseSource;
import com.github.curiousoddman.llcc.core.policy.Policy;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;

class MavenPomDiscoverySourceTest {

    private final MavenPomDiscoverySource source      = new MavenPomDiscoverySource();
    private final Policy                  emptyPolicy = Policy.builder()
                                                              .build();

    private static Dependency dep() {
        return Dependency.builder(new DependencyCoordinates("com.example", "lib", "1.0"), DependencyScope.COMPILE)
                         .build();
    }

    @Test
    void sourceTypeIsMavenPom() {
        assertThat(source.getSourceType()).isEqualTo(LicenseSource.MAVEN_POM);
    }

    @Test
    void usesFreeTextNameAsIsWhenNoAliasMatches() {
        LicenseDiscoveryContext context = LicenseDiscoveryContext.builder(dep())
                                                                 .pomLicenseNames(List.of("The Apache Software License, Version 2.0"))
                                                                 .build();

        Optional<License> result = source.discover(context, emptyPolicy);

        assertThat(result).isPresent();
        assertThat(result.get()
                         .getIdentifier()).isEqualTo("The Apache Software License, Version 2.0");
        assertThat(result.get()
                         .getSource()).isEqualTo(LicenseSource.MAVEN_POM);
    }

    @Test
    void appliesAliasResolutionWhenAvailable() {
        Policy policy = Policy.builder()
                              .aliases(Map.of("Apache License 2.0", "Apache-2.0"))
                              .build();
        LicenseDiscoveryContext context = LicenseDiscoveryContext.builder(dep())
                                                                 .pomLicenseNames(List.of("Apache License 2.0"))
                                                                 .build();

        Optional<License> result = source.discover(context, policy);

        assertThat(result).isPresent();
        assertThat(result.get()
                         .getIdentifier()).isEqualTo("Apache-2.0");
        assertThat(result.get()
                         .getRawText()).contains("Apache License 2.0");
    }

    @Test
    void combinesMultipleEntriesWithOrApplyingAliasPerEntry() {
        Policy policy = Policy.builder()
                              .aliases(Map.of("Apache License 2.0", "Apache-2.0"))
                              .build();
        LicenseDiscoveryContext context = LicenseDiscoveryContext.builder(dep())
                                                                 .pomLicenseNames(List.of("Apache License 2.0", "MIT"))
                                                                 .build();

        Optional<License> result = source.discover(context, policy);

        assertThat(result).isPresent();
        assertThat(result.get()
                         .getIdentifier()).isEqualTo("Apache-2.0 OR MIT");
    }

    @Test
    void blankAndEmptyEntriesAreIgnored() {
        LicenseDiscoveryContext context = LicenseDiscoveryContext.builder(dep())
                                                                 .pomLicenseNames(List.of("  ", "", "MIT"))
                                                                 .build();

        Optional<License> result = source.discover(context, emptyPolicy);

        assertThat(result).isPresent();
        assertThat(result.get()
                         .getIdentifier()).isEqualTo("MIT");
    }

    @Test
    void noPomLicenseNamesYieldsEmpty() {
        LicenseDiscoveryContext context = LicenseDiscoveryContext.builder(dep())
                                                                 .build();

        assertThat(source.discover(context, emptyPolicy)).isEmpty();
    }

    @Test
    void ignoresGradleMetadataEntirely() {
        LicenseDiscoveryContext context = LicenseDiscoveryContext.builder(dep())
                                                                 .gradleMetadataLicenseNames(List.of("MIT"))
                                                                 .build();

        assertThat(source.discover(context, emptyPolicy)).isEmpty();
    }
}
