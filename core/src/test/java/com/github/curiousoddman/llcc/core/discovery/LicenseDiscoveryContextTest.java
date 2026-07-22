package com.github.curiousoddman.llcc.core.discovery;

import com.github.curiousoddman.llcc.core.dependency.Dependency;
import com.github.curiousoddman.llcc.core.dependency.DependencyCoordinates;
import com.github.curiousoddman.llcc.core.dependency.DependencyScope;
import org.junit.jupiter.api.Test;

import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class LicenseDiscoveryContextTest {

    private static Dependency dep() {
        return Dependency.builder(new DependencyCoordinates("com.example", "lib", "1.0"), DependencyScope.COMPILE)
                         .build();
    }

    @Test
    void builderDefaultsToEmptyMetadata() {
        LicenseDiscoveryContext context = LicenseDiscoveryContext.builder(dep())
                                                                 .build();

        assertThat(context.getPomLicenseNames()).isEmpty();
        assertThat(context.getGradleMetadataLicenseNames()).isEmpty();
        assertThat(context.getManifestAttributes()).isEmpty();
        assertThat(context.getArtifactFile()).isEmpty();
    }

    @Test
    void builderCapturesAllFields() {
        Path file = Paths.get("/tmp/lib-1.0.jar");
        LicenseDiscoveryContext context = LicenseDiscoveryContext.builder(dep())
                                                                 .pomLicenseNames(List.of("Apache-2.0"))
                                                                 .gradleMetadataLicenseNames(List.of("MIT"))
                                                                 .manifestAttributes(Map.of("Bundle-License", "Apache-2.0"))
                                                                 .artifactFile(file)
                                                                 .build();

        assertThat(context.getPomLicenseNames()).containsExactly("Apache-2.0");
        assertThat(context.getGradleMetadataLicenseNames()).containsExactly("MIT");
        assertThat(context.getManifestAttributes()).containsEntry("Bundle-License", "Apache-2.0");
        assertThat(context.getArtifactFile()).contains(file);
    }

    @Test
    void rejectsNullDependency() {
        assertThatThrownBy(() -> LicenseDiscoveryContext.builder(null)
                                                        .build())
                .isInstanceOf(NullPointerException.class);
    }
}
