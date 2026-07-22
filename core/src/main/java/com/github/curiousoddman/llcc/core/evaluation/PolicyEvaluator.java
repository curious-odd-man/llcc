package com.github.curiousoddman.llcc.core.evaluation;

import com.github.curiousoddman.llcc.core.dependency.Dependency;
import com.github.curiousoddman.llcc.core.license.License;
import com.github.curiousoddman.llcc.core.policy.Policy;

import java.util.List;
import java.util.Optional;
import java.util.function.Function;

/**
 * Evaluates dependencies against a {@link Policy} (requirements.md §6.4;
 * prompt1.md §6 "Policy Engine Design").
 *
 * <p>This sits after "License Discovery" / "SPDX Normalization" and before
 * "Reports" in the architecture (requirements.md §10). Since license
 * discovery itself isn't implemented until Phase 8, this interface takes
 * the already-discovered license for a dependency as an input parameter
 * ({@code Optional<License>}) rather than performing discovery itself —
 * once Phase 8 exists, its discovery chain becomes the
 * {@code Function<Dependency, Optional<License>>} passed to
 * {@link #evaluateAll}.
 *
 * <p>Per-dependency evaluation order (prompt1.md §6):
 * <ol>
 *     <li>Apply a manual override from {@link Policy#getOverrides()} if one
 *     matches this dependency's {@code group:artifact}, always wins.</li>
 *     <li>Match the effective license against {@code deny} → {@code warn} →
 *     {@code allow}, in that precedence order (deny wins, to fail closed).</li>
 *     <li>If unmatched, apply {@link Policy#getUnknownAction()}.</li>
 * </ol>
 *
 * <p><b>v1 matching scope:</b> a license is matched against
 * {@code allow}/{@code deny}/{@code warn} entries by exact, case-insensitive
 * string comparison (via {@link Policy#isAllowed}/{@link Policy#isDenied}/
 * {@link Policy#isWarned}). Compound SPDX expressions are <em>not</em>
 * decomposed for matching — a dependency license of {@code "MIT OR Apache-2.0"}
 * only matches a policy entry that is exactly that expression, not a policy
 * entry of plain {@code "MIT"}. Term-by-term compatibility evaluation of
 * compound expressions is future work under requirements.md §6.5's
 * "compatibility matrix", out of scope for v1.
 *
 * <p>Alias normalization ({@link Policy#resolveAlias}) is applied upstream,
 * during license discovery/SPDX normalization (Phase 8), not here — by the
 * time a {@link License} reaches this evaluator, its identifier is assumed
 * to already be alias-resolved.
 */
public interface PolicyEvaluator {

    /**
     * Evaluates a single dependency.
     *
     * @param dependency        the dependency being evaluated
     * @param discoveredLicense the license found for it by discovery, or
     *                          {@code Optional.empty()} if discovery found
     *                          nothing (never {@code null} itself)
     * @param policy            the policy to evaluate against
     */
    DependencyEvaluationResult evaluate(Dependency dependency, Optional<License> discoveredLicense, Policy policy);

    /**
     * Evaluates every dependency and aggregates the results.
     *
     * @param dependencies    dependencies to evaluate
     * @param licenseResolver supplies the discovered license for each
     *                        dependency, e.g. the Phase 8 discovery chain;
     *                        must return {@code Optional.empty()} rather
     *                        than {@code null} when nothing was found
     * @param policy          the policy to evaluate against
     */
    EvaluationResult evaluateAll(
            List<Dependency> dependencies,
            Function<Dependency, Optional<License>> licenseResolver,
            Policy policy
    );

    /**
     * Same as {@link #evaluate(Dependency, Optional, Policy)}, generalized
     * to any {@link PolicyDecisionSource} rather than just a flat
     * {@link Policy} (docs/implementation-plan-packs.md Phase 20). The
     * {@code Policy}-taking overload above is implemented in terms of this
     * one (wrapping its argument in a {@link FlatPolicyDecisionSource}), not
     * the other way around — this is the one real implementation of the
     * evaluation algorithm.
     */
    DependencyEvaluationResult evaluate(Dependency dependency, Optional<License> discoveredLicense, PolicyDecisionSource source);

    /**
     * Same as {@link #evaluateAll(List, Function, Policy)}, generalized to
     * any {@link PolicyDecisionSource}.
     */
    EvaluationResult evaluateAll(
            List<Dependency> dependencies,
            Function<Dependency, Optional<License>> licenseResolver,
            PolicyDecisionSource source
    );
}
