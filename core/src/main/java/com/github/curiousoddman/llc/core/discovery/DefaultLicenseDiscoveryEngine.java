package com.github.curiousoddman.llc.core.discovery;

import com.github.curiousoddman.llc.core.license.License;
import com.github.curiousoddman.llc.core.policy.Policy;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

/**
 * Default {@link LicenseDiscoveryEngine} (steps.md Phase 8): runs the
 * priority-2-through-6 {@link LicenseDiscoverySource} chain plus any
 * configured {@link LicenseDiscoveryProvider}s, collecting every candidate
 * (not stopping at the first hit) so {@link DiscoveryResult} can report
 * disagreements between sources (requirements.md §6.2, steps.md Phase 8
 * step 7 "Conflict resolution").
 *
 * <p>Manual overrides (chain priority 1) are deliberately not run here —
 * see {@link LicenseDiscoverySource} javadoc.
 */
public final class DefaultLicenseDiscoveryEngine implements LicenseDiscoveryEngine {

    private final List<LicenseDiscoverySource> sources;
    private final List<LicenseDiscoveryProvider> externalProviders;

    public DefaultLicenseDiscoveryEngine() {
        this(defaultSources(), Collections.emptyList());
    }

    /**
     * @param sources           the local discovery chain, in priority
     *                          order; defaults to the standard priority
     *                          2-6 chain if constructed via
     *                          {@link #DefaultLicenseDiscoveryEngine()}
     * @param externalProviders run after {@code sources}, lowest priority;
     *                          empty by default since v1 ships none (see
     *                          {@link LicenseDiscoveryProvider})
     */
    public DefaultLicenseDiscoveryEngine(List<LicenseDiscoverySource> sources, List<LicenseDiscoveryProvider> externalProviders) {
        this.sources = Collections.unmodifiableList(new ArrayList<>(
                Objects.requireNonNull(sources, "sources must not be null")));
        this.externalProviders = Collections.unmodifiableList(new ArrayList<>(
                Objects.requireNonNull(externalProviders, "externalProviders must not be null")));
    }

    private static List<LicenseDiscoverySource> defaultSources() {
        return Arrays.asList(
                new SpdxMetadataDiscoverySource(),
                new MavenPomDiscoverySource(),
                new GradleMetadataDiscoverySource(),
                new JarManifestDiscoverySource(),
                new LicenseFileDiscoverySource()
        );
    }

    @Override
    public DiscoveryResult discover(LicenseDiscoveryContext context, Policy policy) {
        Objects.requireNonNull(context, "context must not be null");
        Objects.requireNonNull(policy, "policy must not be null");

        List<License> candidates = new ArrayList<>();
        for (LicenseDiscoverySource source : sources) {
            source.discover(context, policy).ifPresent(candidates::add);
        }
        for (LicenseDiscoveryProvider provider : externalProviders) {
            provider.discover(context, policy).ifPresent(candidates::add);
        }
        return new DiscoveryResult(context.getDependency(), candidates);
    }
}
