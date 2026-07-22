package com.github.curiousoddman.llcc.core.evaluation;

import com.github.curiousoddman.llcc.core.dependency.Dependency;
import com.github.curiousoddman.llcc.core.dependency.DependencyCoordinates;
import com.github.curiousoddman.llcc.core.dependency.DependencyScope;
import com.github.curiousoddman.llcc.core.license.License;
import com.github.curiousoddman.llcc.core.license.LicenseSource;
import com.github.curiousoddman.llcc.core.policypack.Decision;
import com.github.curiousoddman.llcc.core.policypack.LicenseRule;
import com.github.curiousoddman.llcc.core.policypack.PolicyPack;
import com.github.curiousoddman.llcc.core.policypack.PolicyPackResolver;
import com.github.curiousoddman.llcc.core.policypack.ResolvedPolicyPack;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Covers {@link DefaultPolicyEvaluator} against a {@link PolicyPackDecisionSource}
 * (docs/implementation-plan-packs.md Phase 20) - the counterpart to
 * {@code DefaultPolicyEvaluatorTest}, which covers the {@code Policy}-based
 * path. Confirms attribution flows through to {@link DependencyEvaluationResult}
 * and that a Policy Pack's authored {@code reason} wins over the generated
 * explanation text.
 */
class DefaultPolicyEvaluatorPolicyPackTest {

    private final DefaultPolicyEvaluator evaluator = new DefaultPolicyEvaluator();

    private static Dependency depOf(String artifactId) {
        return Dependency.builder(
                                 new DependencyCoordinates("com.example", artifactId, "1.0.0"), DependencyScope.COMPILE
                         )
                         .build();
    }

    private static License license(String identifier) {
        return new License(identifier, LicenseSource.MAVEN_POM);
    }

    private static PolicyPackDecisionSource sourceFor(PolicyPack pack) {
        ResolvedPolicyPack resolved = new PolicyPackResolver().resolve(pack, id -> Optional.empty());
        return new PolicyPackDecisionSource(resolved);
    }

    @Test
    void deniedLicenseUsesThePackAuthoredReasonNotGeneratedText() {
        PolicyPack pack = PolicyPack.builder()
                                    .id("test")
                                    .version(1)
                                    .licenses(Map.of("GPL-3.0", LicenseRule.of(Decision.DENY, "Denied because reasons.")))
                                    .build();

        DependencyEvaluationResult result = evaluator.evaluate(
                depOf("lib"), Optional.of(license("GPL-3.0")), sourceFor(pack));

        assertThat(result.getStatus()).isEqualTo(EvaluationStatus.FAIL);
        assertThat(result.getReason()).isEqualTo("Denied because reasons.");
        assertThat(result.getAttribution()).isPresent();
        assertThat(result.getAttribution()
                         .get()
                         .getPolicyId()).isEqualTo("test");
    }

    @Test
    void allowedAndWarnedLicensesAlsoCarryAttributionAndAuthoredReason() {
        PolicyPack pack = PolicyPack.builder()
                                    .id("test")
                                    .version(1)
                                    .licenses(Map.of(
                                            "MIT", LicenseRule.of(Decision.ALLOW, "Fine to use."),
                                            "MPL-2.0", LicenseRule.of(Decision.WARN, "Review before use.")
                                    ))
                                    .build();
        PolicyPackDecisionSource source = sourceFor(pack);

        DependencyEvaluationResult allowed = evaluator.evaluate(depOf("a"), Optional.of(license("MIT")), source);
        assertThat(allowed.getStatus()).isEqualTo(EvaluationStatus.PASS);
        assertThat(allowed.getReason()).isEqualTo("Fine to use.");
        assertThat(allowed.getAttribution()).isPresent();

        DependencyEvaluationResult warned = evaluator.evaluate(depOf("b"), Optional.of(license("MPL-2.0")), source);
        assertThat(warned.getStatus()).isEqualTo(EvaluationStatus.WARNING);
        assertThat(warned.getReason()).isEqualTo("Review before use.");
    }

    @Test
    void unmatchedLicenseFallsBackToTheUnknownActionWithGeneratedReason() {
        PolicyPack               pack   = PolicyPack.builder()
                                                    .id("test")
                                                    .version(1)
                                                    .build(); // no rules at all
        PolicyPackDecisionSource source = sourceFor(pack); // unknown defaults to UNKNOWN

        DependencyEvaluationResult result = evaluator.evaluate(
                depOf("lib"), Optional.of(license("Some-License")), source);

        assertThat(result.getStatus()).isEqualTo(EvaluationStatus.UNKNOWN);
        assertThat(result.getAttribution()).isEmpty();
        assertThat(result.getReason()).contains("does not match any allow, deny, or warn rule");
    }

    @Test
    void explicitUnknownDecisionUsesTheFallbackStatusButThePerLicenseAuthoredReason() {
        PolicyPack pack = PolicyPack.builder()
                                    .id("test")
                                    .version(1)
                                    .licenses(Map.of("Some-License", LicenseRule.of(Decision.UNKNOWN, "Not yet classified by legal.")))
                                    .build();
        PolicyPackDecisionSource source = sourceFor(pack); // unknown action defaults to UNKNOWN

        DependencyEvaluationResult result = evaluator.evaluate(
                depOf("lib"), Optional.of(license("Some-License")), source);

        // status still comes from the pack-wide unknown fallback (UNKNOWN here)...
        assertThat(result.getStatus()).isEqualTo(EvaluationStatus.UNKNOWN);
        // ...but the reason is the rule's own authored text, not the generic explanation.
        assertThat(result.getReason()).isEqualTo("Not yet classified by legal.");
        assertThat(result.getAttribution()).isPresent();
    }

    @Test
    void noLicenseDiscoveredStillWorksAgainstAPolicyPackSource() {
        PolicyPack               pack   = PolicyPack.builder()
                                                    .id("test")
                                                    .version(1)
                                                    .build();
        PolicyPackDecisionSource source = sourceFor(pack);

        DependencyEvaluationResult result = evaluator.evaluate(depOf("lib"), Optional.empty(), source);

        assertThat(result.getLicense()).isEmpty();
        assertThat(result.getAttribution()).isEmpty();
    }

    @Test
    void evaluateAllWorksAgainstAPolicyPackSource() {
        PolicyPack pack = PolicyPack.builder()
                                    .id("test")
                                    .version(1)
                                    .licenses(Map.of(
                                            "MIT", LicenseRule.of(Decision.ALLOW, "Fine."),
                                            "GPL-3.0", LicenseRule.of(Decision.DENY, "Not fine.")
                                    ))
                                    .build();
        PolicyPackDecisionSource source = sourceFor(pack);

        List<Dependency> deps = List.of(depOf("a"), depOf("b"));
        EvaluationResult result = evaluator.evaluateAll(deps, dependency ->
                "a".equals(dependency.getCoordinates()
                                     .getArtifactId())
                        ? Optional.of(license("MIT"))
                        : Optional.of(license("GPL-3.0")), source);

        assertThat(result.getOverallStatus()).isEqualTo(EvaluationStatus.FAIL);
        assertThat(result.getResults()).hasSize(2);
    }
}
