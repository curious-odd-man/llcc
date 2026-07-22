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

class GradleMetadataDiscoverySourceTest {

    private final GradleMetadataDiscoverySource source      = new GradleMetadataDiscoverySource();
    private final Policy                        emptyPolicy = Policy.builder()
                                                                    .build();

    private static Dependency dep() {
        return Dependency.builder(new DependencyCoordinates("com.example", "lib", "1.0"), DependencyScope.COMPILE)
                         .build();
    }

    @Test
    void sourceTypeIsGradleMetadata() {
        assertThat(source.getSourceType()).isEqualTo(LicenseSource.GRADLE_METADATA);
    }

    @Test
    void usesFreeTextNameAsIsWhenNoAliasMatches() {
        LicenseDiscoveryContext context = LicenseDiscoveryContext.builder(dep())
                                                                 .gradleMetadataLicenseNames(List.of("The MIT License"))
                                                                 .build();

        Optional<License> result = source.discover(context, emptyPolicy);

        assertThat(result).isPresent();
        assertThat(result.get()
                         .getIdentifier()).isEqualTo("The MIT License");
        assertThat(result.get()
                         .getSource()).isEqualTo(LicenseSource.GRADLE_METADATA);
    }

    @Test
    void appliesAliasResolutionWhenAvailable() {
        Policy policy = Policy.builder()
                              .aliases(Map.of("The MIT License", "MIT"))
                              .build();
        LicenseDiscoveryContext context = LicenseDiscoveryContext.builder(dep())
                                                                 .gradleMetadataLicenseNames(List.of("The MIT License"))
                                                                 .build();

        assertThat(source.discover(context, policy)).hasValueSatisfying(
                license -> assertThat(license.getIdentifier()).isEqualTo("MIT"));
    }

    @Test
    void ignoresPomEntirely() {
        LicenseDiscoveryContext context = LicenseDiscoveryContext.builder(dep())
                                                                 .pomLicenseNames(List.of("MIT"))
                                                                 .build();

        assertThat(source.discover(context, emptyPolicy)).isEmpty();
    }

    @Test
    void noGradleMetadataYieldsEmpty() {
        LicenseDiscoveryContext context = LicenseDiscoveryContext.builder(dep())
                                                                 .build();

        assertThat(source.discover(context, emptyPolicy)).isEmpty();
    }
}
