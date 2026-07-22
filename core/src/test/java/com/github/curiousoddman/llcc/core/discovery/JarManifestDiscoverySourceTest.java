package com.github.curiousoddman.llcc.core.discovery;

import com.github.curiousoddman.llcc.core.dependency.Dependency;
import com.github.curiousoddman.llcc.core.dependency.DependencyCoordinates;
import com.github.curiousoddman.llcc.core.dependency.DependencyScope;
import com.github.curiousoddman.llcc.core.license.License;
import com.github.curiousoddman.llcc.core.license.LicenseSource;
import com.github.curiousoddman.llcc.core.policy.Policy;
import org.junit.jupiter.api.Test;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;

class JarManifestDiscoverySourceTest {

    private final JarManifestDiscoverySource source      = new JarManifestDiscoverySource();
    private final Policy                     emptyPolicy = Policy.builder()
                                                                 .build();

    private static Dependency dep() {
        return Dependency.builder(new DependencyCoordinates("com.example", "lib", "1.0"), DependencyScope.COMPILE)
                         .build();
    }

    @Test
    void sourceTypeIsJarManifest() {
        assertThat(source.getSourceType()).isEqualTo(LicenseSource.JAR_MANIFEST);
    }

    @Test
    void prefersBundleLicenseHeaderOverOthers() {
        Map<String, String> attrs = new LinkedHashMap<>();
        attrs.put("License", "MIT");
        attrs.put("Bundle-License", "Apache-2.0");
        LicenseDiscoveryContext context = LicenseDiscoveryContext.builder(dep())
                                                                 .manifestAttributes(attrs)
                                                                 .build();

        Optional<License> result = source.discover(context, emptyPolicy);

        assertThat(result).isPresent();
        assertThat(result.get()
                         .getIdentifier()).isEqualTo("Apache-2.0");
    }

    @Test
    void fallsBackToLicenseHeaderWhenBundleLicenseAbsent() {
        LicenseDiscoveryContext context = LicenseDiscoveryContext.builder(dep())
                                                                 .manifestAttributes(Map.of("License", "MIT"))
                                                                 .build();

        assertThat(source.discover(context, emptyPolicy)).hasValueSatisfying(
                license -> assertThat(license.getIdentifier()).isEqualTo("MIT"));
    }

    @Test
    void fallsBackToImplementationLicenseWhenOthersAbsent() {
        LicenseDiscoveryContext context = LicenseDiscoveryContext.builder(dep())
                                                                 .manifestAttributes(Map.of("Implementation-License", "BSD-3-Clause"))
                                                                 .build();

        assertThat(source.discover(context, emptyPolicy)).hasValueSatisfying(
                license -> assertThat(license.getIdentifier()).isEqualTo("BSD-3-Clause"));
    }

    @Test
    void stripsOsgiLinkParameter() {
        LicenseDiscoveryContext context = LicenseDiscoveryContext.builder(dep())
                                                                 .manifestAttributes(Map.of("Bundle-License", "Apache-2.0;link=\"https://www.apache.org/licenses/LICENSE-2.0\""))
                                                                 .build();

        assertThat(source.discover(context, emptyPolicy)).hasValueSatisfying(
                license -> assertThat(license.getIdentifier()).isEqualTo("Apache-2.0"));
    }

    @Test
    void appliesAliasResolution() {
        Policy policy = Policy.builder()
                              .aliases(Map.of("The MIT License", "MIT"))
                              .build();
        LicenseDiscoveryContext context = LicenseDiscoveryContext.builder(dep())
                                                                 .manifestAttributes(Map.of("License", "The MIT License"))
                                                                 .build();

        assertThat(source.discover(context, policy)).hasValueSatisfying(
                license -> assertThat(license.getIdentifier()).isEqualTo("MIT"));
    }

    @Test
    void blankHeaderValueIsSkipped() {
        Map<String, String> attrs = new LinkedHashMap<>();
        attrs.put("Bundle-License", "   ");
        attrs.put("License", "MIT");
        LicenseDiscoveryContext context = LicenseDiscoveryContext.builder(dep())
                                                                 .manifestAttributes(attrs)
                                                                 .build();

        assertThat(source.discover(context, emptyPolicy)).hasValueSatisfying(
                license -> assertThat(license.getIdentifier()).isEqualTo("MIT"));
    }

    @Test
    void noManifestAttributesYieldsEmpty() {
        LicenseDiscoveryContext context = LicenseDiscoveryContext.builder(dep())
                                                                 .build();

        assertThat(source.discover(context, emptyPolicy)).isEmpty();
    }
}
