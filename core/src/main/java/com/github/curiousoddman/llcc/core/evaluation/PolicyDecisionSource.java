package com.github.curiousoddman.llcc.core.evaluation;

import com.github.curiousoddman.llcc.core.config.OverrideConfig;
import com.github.curiousoddman.llcc.core.policy.UnknownLicenseAction;

import java.util.Map;
import java.util.Optional;

/**
 * Everything {@link DefaultPolicyEvaluator} needs to evaluate a dependency,
 * abstracted over where the decisions actually come from
 * (docs/implementation-plan-packs.md Phase 20, implementing the Phase-0
 * "Option B" decision).
 *
 * <p>Two implementations:
 * <ul>
 *     <li>{@link FlatPolicyDecisionSource} wraps a {@code core.policy.Policy}
 *     unchanged — the v1 flat-{@code licenses.yml} path. {@link #attributionFor}
 *     always returns {@link Optional#empty()}.</li>
 *     <li>{@link PolicyPackDecisionSource} wraps a
 *     {@code core.policypack.ResolvedPolicyPack} — the new Policy Pack path.
 *     {@link #attributionFor} returns real provenance.</li>
 * </ul>
 *
 * <p>This is purely an interface extraction over {@code Policy}'s existing
 * {@code isAllowed}/{@code isDenied}/{@code isWarned}/{@code getUnknownAction}/
 * {@code resolveAlias}/{@code getOverrides} — see each method's javadoc for
 * the {@code Policy} method it mirrors. {@link DefaultPolicyEvaluator}'s
 * behavior against a {@link FlatPolicyDecisionSource} is byte-for-byte
 * identical to evaluating against the wrapped {@code Policy} directly.
 */
public interface PolicyDecisionSource {

    /**
     * Mirrors {@code Policy#isAllowed}.
     */
    boolean isAllowed(String licenseIdentifier);

    /**
     * Mirrors {@code Policy#isDenied}.
     */
    boolean isDenied(String licenseIdentifier);

    /**
     * Mirrors {@code Policy#isWarned}.
     */
    boolean isWarned(String licenseIdentifier);

    /**
     * Mirrors {@code Policy#getUnknownAction}: what to do with a license
     * that matches none of {@link #isAllowed}/{@link #isDenied}/{@link #isWarned}.
     */
    UnknownLicenseAction unknownAction();

    /**
     * Mirrors {@code Policy#resolveAlias}.
     */
    Optional<String> resolveAlias(String rawLicenseName);

    /**
     * Mirrors {@code Policy#getOverrides}. {@link PolicyPackDecisionSource}
     * always returns an empty map — Policy Packs don't model per-dependency
     * {@code group:artifact} overrides; that remains a
     * {@code LicenseCheckerConfig}/policy-file-level concern regardless of
     * which decision source is in use.
     */
    Map<String, OverrideConfig> overrides();

    /**
     * Provenance for the decision on {@code licenseIdentifier}, if this
     * source can supply it — which pack (id + version) the decision came
     * from, whether it was inherited, and the author's reason text
     * (requirements-policy-packs.md §14). Always {@link Optional#empty()}
     * for {@link FlatPolicyDecisionSource}.
     */
    Optional<RuleAttribution> attributionFor(String licenseIdentifier);

    /**
     * Returns an equivalent source with {@link #unknownAction()} replaced,
     * everything else unchanged — mirrors {@code Policy#withUnknownAction},
     * for {@code core.engine.LicenseCheckEngine}'s {@code failOnUnknown}
     * handling to apply uniformly regardless of which implementation is in
     * use.
     */
    PolicyDecisionSource withUnknownAction(UnknownLicenseAction unknownAction);
}
