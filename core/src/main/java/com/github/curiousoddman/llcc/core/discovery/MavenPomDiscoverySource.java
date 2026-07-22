package com.github.curiousoddman.llcc.core.discovery;

import com.github.curiousoddman.llcc.core.license.License;
import com.github.curiousoddman.llcc.core.license.LicenseSource;
import com.github.curiousoddman.llcc.core.policy.Policy;

import java.util.Objects;
import java.util.Optional;

/**
 * Priority 3 of the discovery chain (requirements.md §6.2): the dependency's
 * POM {@code <licenses><license><name>} text, treated as a free-text label
 * (unlike {@link SpdxMetadataDiscoverySource}, this runs regardless of
 * whether the text happens to already be valid SPDX syntax — this step is
 * only reached when it isn't, since {@link DefaultLicenseDiscoveryEngine}
 * runs sources in priority order and {@link SpdxMetadataDiscoverySource}
 * already claimed the valid-SPDX case).
 */
public final class MavenPomDiscoverySource implements LicenseDiscoverySource {

    @Override
    public LicenseSource getSourceType() {
        return LicenseSource.MAVEN_POM;
    }

    @Override
    public Optional<License> discover(LicenseDiscoveryContext context, Policy policy) {
        Objects.requireNonNull(context, "context must not be null");
        Objects.requireNonNull(policy, "policy must not be null");
        return FreeTextLicenseNames.resolve(context.getPomLicenseNames(), LicenseSource.MAVEN_POM, policy);
    }
}
