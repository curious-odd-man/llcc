package com.github.curiousoddman.llcc.core.discovery;

import com.github.curiousoddman.llcc.core.license.License;
import com.github.curiousoddman.llcc.core.license.LicenseSource;
import com.github.curiousoddman.llcc.core.policy.Policy;

import java.util.Objects;
import java.util.Optional;

/**
 * Priority 4 of the discovery chain (requirements.md §6.2): the dependency's
 * Gradle module metadata license text, treated as a free-text label. See
 * {@link MavenPomDiscoverySource} javadoc — same reasoning, mirrored for
 * Gradle metadata.
 */
public final class GradleMetadataDiscoverySource implements LicenseDiscoverySource {

    @Override
    public LicenseSource getSourceType() {
        return LicenseSource.GRADLE_METADATA;
    }

    @Override
    public Optional<License> discover(LicenseDiscoveryContext context, Policy policy) {
        Objects.requireNonNull(context, "context must not be null");
        Objects.requireNonNull(policy, "policy must not be null");
        return FreeTextLicenseNames.resolve(context.getGradleMetadataLicenseNames(), LicenseSource.GRADLE_METADATA, policy);
    }
}
