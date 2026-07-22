package com.github.curiousoddman.llcc.core.discovery;

import com.github.curiousoddman.llcc.core.dependency.Dependency;
import com.github.curiousoddman.llcc.core.dependency.DependencyCoordinates;
import com.github.curiousoddman.llcc.core.dependency.DependencyScope;
import com.github.curiousoddman.llcc.core.license.License;
import com.github.curiousoddman.llcc.core.license.LicenseSource;
import com.github.curiousoddman.llcc.core.policy.Policy;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;

class SpdxMetadataDiscoverySourceTest {

    private final SpdxMetadataDiscoverySource source      = new SpdxMetadataDiscoverySource();
    private final Policy                      emptyPolicy = Policy.builder()
                                                                  .build();

    private static Dependency dep() {
        return Dependency.builder(new DependencyCoordinates("com.example", "lib", "1.0"), DependencyScope.COMPILE)
                         .build();
    }

    @Test
    void sourceTypeIsSpdxMetadata() {
        assertThat(source.getSourceType()).isEqualTo(LicenseSource.SPDX_METADATA);
    }

    @Test
    void matchesValidSpdxIdentifierFromPom() {
        LicenseDiscoveryContext context = LicenseDiscoveryContext.builder(dep())
                                                                 .pomLicenseNames(List.of("Apache-2.0"))
                                                                 .build();

        Optional<License> result = source.discover(context, emptyPolicy);

        assertThat(result).isPresent();
        assertThat(result.get()
                         .getIdentifier()).isEqualTo("Apache-2.0");
        assertThat(result.get()
                         .getSource()).isEqualTo(LicenseSource.SPDX_METADATA);
        assertThat(result.get()
                         .getRawText()).contains("Apache-2.0");
    }

    @Test
    void combinesMultiplePomEntriesIntoOrExpression() {
        LicenseDiscoveryContext context = LicenseDiscoveryContext.builder(dep())
                                                                 .pomLicenseNames(List.of("MIT", "Apache-2.0"))
                                                                 .build();

        Optional<License> result = source.discover(context, emptyPolicy);

        assertThat(result).isPresent();
        assertThat(result.get()
                         .getIdentifier()).isEqualTo("MIT OR Apache-2.0");
    }

    @Test
    void fallsThroughToGradleMetadataWhenPomIsNotValidSpdx() {
        LicenseDiscoveryContext context = LicenseDiscoveryContext.builder(dep())
                                                                 .pomLicenseNames(List.of("The Apache Software License, Version 2.0"))
                                                                 .gradleMetadataLicenseNames(List.of("MIT"))
                                                                 .build();

        Optional<License> result = source.discover(context, emptyPolicy);

        assertThat(result).isPresent();
        assertThat(result.get()
                         .getIdentifier()).isEqualTo("MIT");
    }

    @Test
    void freeTextThatIsNotValidSpdxYieldsEmpty() {
        LicenseDiscoveryContext context = LicenseDiscoveryContext.builder(dep())
                                                                 .pomLicenseNames(List.of("The Apache Software License, Version 2.0"))
                                                                 .build();

        assertThat(source.discover(context, emptyPolicy)).isEmpty();
    }

    @Test
    void noMetadataAtAllYieldsEmpty() {
        LicenseDiscoveryContext context = LicenseDiscoveryContext.builder(dep())
                                                                 .build();

        assertThat(source.discover(context, emptyPolicy)).isEmpty();
    }

    @Test
    void doesNotApplyAliasResolution() {
        // "Apache License 2.0" has a space and isn't valid SPDX syntax on its own,
        // even if an alias maps it to a valid identifier — that's the POM step's job, not this one.
        Policy policyWithAlias = Policy.builder()
                                       .aliases(java.util.Map.of("Apache License 2.0", "Apache-2.0"))
                                       .build();
        LicenseDiscoveryContext context = LicenseDiscoveryContext.builder(dep())
                                                                 .pomLicenseNames(List.of("Apache License 2.0"))
                                                                 .build();

        assertThat(source.discover(context, policyWithAlias)).isEmpty();
    }
}
