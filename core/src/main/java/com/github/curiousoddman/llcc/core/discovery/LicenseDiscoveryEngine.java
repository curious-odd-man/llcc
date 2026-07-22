package com.github.curiousoddman.llcc.core.discovery;

import com.github.curiousoddman.llcc.core.policy.Policy;

/**
 * Orchestrates the {@link LicenseDiscoverySource} chain for one dependency
 * (requirements.md §6.2; steps.md Phase 8).
 */
public interface LicenseDiscoveryEngine {

    DiscoveryResult discover(LicenseDiscoveryContext context, Policy policy);
}
