package com.github.curiousoddman.llcc.core.discovery;

/**
 * Extension point for external/online license metadata providers
 * (requirements.md §6.2 item 7, §11 Extensibility).
 *
 * <p>v1 ships no implementation — per requirements.md §14 "No external
 * network access by default" and prompt1.md §7 "Not implemented in v1" —
 * but the interface exists now so a future provider can be plugged into
 * {@link DefaultLicenseDiscoveryEngine} without changing its API. A pure
 * marker sub-interface of {@link LicenseDiscoverySource}: the contract is
 * identical, this just documents intent (and lets the engine keep
 * network-touching providers in a visibly separate, opt-in list rather
 * than mixed into the always-on local sources).
 */
public interface LicenseDiscoveryProvider extends LicenseDiscoverySource {
}
