package com.github.curiousoddman.llcc.core.discovery;

import com.github.curiousoddman.llcc.core.license.License;
import com.github.curiousoddman.llcc.core.license.LicenseSource;
import com.github.curiousoddman.llcc.core.policy.Policy;

import java.util.Optional;

/**
 * One step of the license discovery chain (requirements.md §6.2; steps.md
 * Phase 8 "implement independently").
 *
 * <p>Each implementation is a single, independently unit-testable priority
 * tier. {@link DefaultLicenseDiscoveryEngine} runs every configured source
 * for a dependency (not just the first that matches) so that disagreements
 * between sources can be reported (requirements.md §6.2 "If multiple
 * sources disagree, the plugin shall report the conflict").
 *
 * <p>Deliberately excluded from this chain: manual overrides. Overrides are
 * a policy-evaluation concern (a directive to <em>replace</em> whatever was
 * discovered), already implemented in
 * {@code core.evaluation.DefaultPolicyEvaluator}, which composes correctly
 * on top of whatever this engine discovers. Implementing override
 * short-circuiting here too would double-apply it once the two are chained
 * together (Phase 11), producing a confusing "overridden license overridden
 * again" reason. Alias normalization ({@link Policy#resolveAlias}), by
 * contrast, genuinely is this chain's concern — it's about figuring out
 * what a dependency's own metadata actually says, not replacing it — which
 * is why {@code policy} is still passed to {@link #discover}.
 */
public interface LicenseDiscoverySource {

    /**
     * Which {@link LicenseSource} this step tags its findings with.
     */
    LicenseSource getSourceType();

    /**
     * @param policy used only for {@link Policy#resolveAlias} normalization
     *               of free-text candidates — never for
     *               {@link Policy#getOverrides()}, see class javadoc.
     */
    Optional<License> discover(LicenseDiscoveryContext context, Policy policy);
}
