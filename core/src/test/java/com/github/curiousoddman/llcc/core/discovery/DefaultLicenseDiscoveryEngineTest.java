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
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class DefaultLicenseDiscoveryEngineTest {

    private final DefaultLicenseDiscoveryEngine engine      = new DefaultLicenseDiscoveryEngine();
    private final Policy                        emptyPolicy = Policy.builder()
                                                                    .build();

    private static Dependency dep() {
        return Dependency.builder(new DependencyCoordinates("com.example", "lib", "1.0"), DependencyScope.COMPILE)
                         .build();
    }

    @Test
    void picksSpdxMetadataOverLowerPriorityPomFreeText() {
        // Both present: POM text is already valid SPDX, so SPDX_METADATA should win over MAVEN_POM.
        LicenseDiscoveryContext context = LicenseDiscoveryContext.builder(dep())
                                                                 .pomLicenseNames(List.of("Apache-2.0"))
                                                                 .build();

        DiscoveryResult result = engine.discover(context, emptyPolicy);

        assertThat(result.getResolvedLicense()).hasValueSatisfying(
                license -> assertThat(license.getSource()).isEqualTo(LicenseSource.SPDX_METADATA));
    }

    @Test
    void fallsThroughPriorityChainToManifestWhenPomAndGradleAbsent() {
        LicenseDiscoveryContext context = LicenseDiscoveryContext.builder(dep())
                                                                 .manifestAttributes(Map.of("Bundle-License", "MIT"))
                                                                 .build();

        DiscoveryResult result = engine.discover(context, emptyPolicy);

        assertThat(result.getResolvedLicense()).hasValueSatisfying(license -> {
            assertThat(license.getIdentifier()).isEqualTo("MIT");
            assertThat(license.getSource()).isEqualTo(LicenseSource.JAR_MANIFEST);
        });
    }

    @Test
    void reportsConflictWhenPomAndManifestDisagree() {
        LicenseDiscoveryContext context = LicenseDiscoveryContext.builder(dep())
                                                                 .pomLicenseNames(List.of("The Apache Software License, Version 2.0"))
                                                                 .manifestAttributes(Map.of("Bundle-License", "MIT"))
                                                                 .build();

        DiscoveryResult result = engine.discover(context, emptyPolicy);

        assertThat(result.isConflicting()).isTrue();
        assertThat(result.getCandidates()).hasSize(2);
        // POM (priority 3) beats manifest (priority 5).
        assertThat(result.getResolvedLicense()).hasValueSatisfying(
                license -> assertThat(license.getSource()).isEqualTo(LicenseSource.MAVEN_POM));
    }

    @Test
    void noSourcesMatchYieldsEmptyResultWithoutError() {
        LicenseDiscoveryContext context = LicenseDiscoveryContext.builder(dep())
                                                                 .build();

        DiscoveryResult result = engine.discover(context, emptyPolicy);

        assertThat(result.getResolvedLicense()).isEmpty();
        assertThat(result.isConflicting()).isFalse();
        assertThat(result.getCandidates()).isEmpty();
    }

    @Test
    void customSourceListIsUsedInsteadOfDefaults() {
        LicenseDiscoverySource stubSource = new LicenseDiscoverySource() {
            @Override
            public LicenseSource getSourceType() {
                return LicenseSource.EXTERNAL_PROVIDER;
            }

            @Override
            public Optional<License> discover(LicenseDiscoveryContext context, Policy policy) {
                return Optional.of(new License("Custom-License", LicenseSource.EXTERNAL_PROVIDER));
            }
        };
        DefaultLicenseDiscoveryEngine customEngine = new DefaultLicenseDiscoveryEngine(List.of(stubSource), List.of());

        DiscoveryResult result = customEngine.discover(LicenseDiscoveryContext.builder(dep())
                                                                              .build(), emptyPolicy);

        assertThat(result.getResolvedLicense()).hasValueSatisfying(
                license -> assertThat(license.getIdentifier()).isEqualTo("Custom-License"));
    }

    @Test
    void externalProvidersRunAfterLocalSourcesAndAreEmptyByDefault() {
        LicenseDiscoveryProvider provider = new LicenseDiscoveryProvider() {
            @Override
            public LicenseSource getSourceType() {
                return LicenseSource.EXTERNAL_PROVIDER;
            }

            @Override
            public Optional<License> discover(LicenseDiscoveryContext context, Policy policy) {
                return Optional.of(new License("From-External-Provider", LicenseSource.EXTERNAL_PROVIDER));
            }
        };
        // Local sources find nothing; the external provider should still be consulted.
        DefaultLicenseDiscoveryEngine engineWithProvider = new DefaultLicenseDiscoveryEngine(List.of(), List.of(provider));

        DiscoveryResult result = engineWithProvider.discover(LicenseDiscoveryContext.builder(dep())
                                                                                    .build(), emptyPolicy);

        assertThat(result.getResolvedLicense()).hasValueSatisfying(
                license -> assertThat(license.getIdentifier()).isEqualTo("From-External-Provider"));
    }

    @Test
    void defaultEngineHasNoExternalProviders() {
        // Sanity check on the documented v1 default: no network-touching providers ship.
        LicenseDiscoveryContext context = LicenseDiscoveryContext.builder(dep())
                                                                 .build();

        DiscoveryResult result = engine.discover(context, emptyPolicy);

        assertThat(result.getCandidates()).noneMatch(license -> license.getSource() == LicenseSource.EXTERNAL_PROVIDER);
    }

    @Test
    void rejectsNullArguments() {
        LicenseDiscoveryContext context = LicenseDiscoveryContext.builder(dep())
                                                                 .build();

        assertThatThrownBy(() -> engine.discover(null, emptyPolicy)).isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> engine.discover(context, null)).isInstanceOf(NullPointerException.class);
    }
}
