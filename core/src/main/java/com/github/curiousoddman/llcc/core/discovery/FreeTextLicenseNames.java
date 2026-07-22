package com.github.curiousoddman.llcc.core.discovery;

import com.github.curiousoddman.llcc.core.license.License;
import com.github.curiousoddman.llcc.core.license.LicenseSource;
import com.github.curiousoddman.llcc.core.policy.Policy;

import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

/**
 * Shared logic for discovery sources that consume a list of raw, free-text
 * license names (as opposed to something already structured like a
 * manifest header or a jar file to scan): resolve each entry through
 * {@link Policy#resolveAlias}, then join multiple entries with
 * {@code " OR "} (requirements.md §6.3 "multiple licenses").
 *
 * <p>Used identically by {@link MavenPomDiscoverySource} and
 * {@link GradleMetadataDiscoverySource}; factored out rather than
 * duplicated since the two differ only in which context field they read
 * and which {@link LicenseSource} they tag results with.
 */
final class FreeTextLicenseNames {

    private FreeTextLicenseNames() {
    }

    static Optional<License> resolve(List<String> rawNames, LicenseSource source, Policy policy) {
        List<String> trimmed = rawNames.stream()
                                       .map(name -> name == null ? "" : name.trim())
                                       .filter(name -> !name.isEmpty())
                                       .collect(Collectors.toList());
        if (trimmed.isEmpty()) {
            return Optional.empty();
        }

        List<String> aliasResolved = trimmed.stream()
                                            .map(name -> policy.resolveAlias(name)
                                                               .orElse(name))
                                            .collect(Collectors.toList());

        String identifier = String.join(" OR ", aliasResolved);
        String rawText    = String.join(" OR ", trimmed);
        return Optional.of(new License(identifier, source, rawText));
    }
}
