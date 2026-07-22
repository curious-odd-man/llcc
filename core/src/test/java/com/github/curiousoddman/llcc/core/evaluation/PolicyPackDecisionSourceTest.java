package com.github.curiousoddman.llcc.core.evaluation;

import com.github.curiousoddman.llcc.core.policy.UnknownLicenseAction;
import com.github.curiousoddman.llcc.core.policypack.Decision;
import com.github.curiousoddman.llcc.core.policypack.LicenseRule;
import com.github.curiousoddman.llcc.core.policypack.PolicyPack;
import com.github.curiousoddman.llcc.core.policypack.PolicyPackResolver;
import com.github.curiousoddman.llcc.core.policypack.ResolvedPolicyPack;
import org.junit.jupiter.api.Test;

import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;

class PolicyPackDecisionSourceTest {

    private static ResolvedPolicyPack resolve(PolicyPack pack) {
        return new PolicyPackResolver().resolve(pack, id -> Optional.empty());
    }

    @Test
    void isAllowedDeniedWarnedReflectTheMatchingRule() {
        PolicyPack pack = PolicyPack.builder()
                                    .id("test")
                                    .version(1)
                                    .licenses(Map.of(
                                            "MIT", LicenseRule.of(Decision.ALLOW, "Permissive."),
                                            "GPL-3.0", LicenseRule.of(Decision.DENY, "Strong copyleft."),
                                            "MPL-2.0", LicenseRule.of(Decision.WARN, "Weak copyleft.")
                                    ))
                                    .build();
        PolicyPackDecisionSource source = new PolicyPackDecisionSource(resolve(pack));

        assertThat(source.isAllowed("MIT")).isTrue();
        assertThat(source.isDenied("GPL-3.0")).isTrue();
        assertThat(source.isWarned("MPL-2.0")).isTrue();
        assertThat(source.isAllowed("GPL-3.0")).isFalse();
    }

    @Test
    void matchingIsCaseInsensitive() {
        PolicyPack pack = PolicyPack.builder()
                                    .id("test")
                                    .version(1)
                                    .licenses(Map.of("MIT", LicenseRule.of(Decision.ALLOW, "Permissive.")))
                                    .build();
        PolicyPackDecisionSource source = new PolicyPackDecisionSource(resolve(pack));

        assertThat(source.isAllowed("mit")).isTrue();
        assertThat(source.isAllowed("Mit")).isTrue();
    }

    @Test
    void anExplicitUnknownDecisionMatchesNoneOfAllowDenyWarn() {
        PolicyPack pack = PolicyPack.builder()
                                    .id("test")
                                    .version(1)
                                    .licenses(Map.of("Some-License", LicenseRule.of(Decision.UNKNOWN, "Not yet classified.")))
                                    .build();
        PolicyPackDecisionSource source = new PolicyPackDecisionSource(resolve(pack));

        assertThat(source.isAllowed("Some-License")).isFalse();
        assertThat(source.isDenied("Some-License")).isFalse();
        assertThat(source.isWarned("Some-License")).isFalse();
        // ... but attribution/reason is still available for it.
        assertThat(source.attributionFor("Some-License")).isPresent();
        assertThat(source.attributionFor("Some-License")
                         .get()
                         .getReason()).isEqualTo("Not yet classified.");
    }

    @Test
    void unknownActionReflectsTheResolvedPacksFallback() {
        PolicyPack               pack   = PolicyPack.builder()
                                                    .id("test")
                                                    .version(1)
                                                    .unknown(UnknownLicenseAction.WARN)
                                                    .build();
        PolicyPackDecisionSource source = new PolicyPackDecisionSource(resolve(pack));

        assertThat(source.unknownAction()).isEqualTo(UnknownLicenseAction.WARN);
    }

    @Test
    void resolveAliasUsesTheResolvedPacksAliasMap() {
        PolicyPack pack = PolicyPack.builder()
                                    .id("test")
                                    .version(1)
                                    .aliases(Map.of("Apache License 2.0", "Apache-2.0"))
                                    .build();
        PolicyPackDecisionSource source = new PolicyPackDecisionSource(resolve(pack));

        assertThat(source.resolveAlias("Apache License 2.0")).contains("Apache-2.0");
        assertThat(source.resolveAlias("Unknown Label")).isEmpty();
    }

    @Test
    void overridesIsAlwaysEmpty() {
        PolicyPack               pack   = PolicyPack.builder()
                                                    .id("test")
                                                    .version(1)
                                                    .build();
        PolicyPackDecisionSource source = new PolicyPackDecisionSource(resolve(pack));

        assertThat(source.overrides()).isEmpty();
    }

    @Test
    void attributionIdentifiesTheConfiguredPackWhenItMatchesDirectly() {
        PolicyPack pack = PolicyPack.builder()
                                    .id("apache-2.0")
                                    .version(1)
                                    .licenses(Map.of("GPL-3.0", LicenseRule.of(Decision.DENY, "Strong copyleft.")))
                                    .build();
        PolicyPackDecisionSource source = new PolicyPackDecisionSource(resolve(pack));

        RuleAttribution attribution = source.attributionFor("GPL-3.0")
                                            .orElseThrow();
        assertThat(attribution.getPolicyId()).isEqualTo("apache-2.0");
        assertThat(attribution.getPolicyVersion()).isEqualTo("1");
        assertThat(attribution.getMatchedPolicyId()).isEqualTo("apache-2.0");
        assertThat(attribution.isInherited()).isFalse();
        assertThat(attribution.getReason()).isEqualTo("Strong copyleft.");
    }

    @Test
    void attributionIdentifiesAnAncestorPackWhenTheRuleWasInherited() {
        PolicyPack parent = PolicyPack.builder()
                                      .id("parent")
                                      .version(1)
                                      .licenses(Map.of("GPL-3.0", LicenseRule.of(Decision.DENY, "Strong copyleft.")))
                                      .build();
        PolicyPack               child    = PolicyPack.builder()
                                                      .id("child")
                                                      .version(2)
                                                      .extendsId("parent")
                                                      .build();
        ResolvedPolicyPack       resolved = new PolicyPackResolver().resolve(child, id -> "parent".equals(id) ? Optional.of(parent) : Optional.empty());
        PolicyPackDecisionSource source   = new PolicyPackDecisionSource(resolved);

        RuleAttribution attribution = source.attributionFor("GPL-3.0")
                                            .orElseThrow();
        assertThat(attribution.getPolicyId()).isEqualTo("child");
        assertThat(attribution.getPolicyVersion()).isEqualTo("2");
        assertThat(attribution.getMatchedPolicyId()).isEqualTo("parent");
        assertThat(attribution.getMatchedPolicyVersion()).isEqualTo("1");
        assertThat(attribution.isInherited()).isTrue();
    }

    @Test
    void withUnknownActionReturnsAnUpdatedSourceLeavingOriginalUntouched() {
        PolicyPack               pack   = PolicyPack.builder()
                                                    .id("test")
                                                    .version(1)
                                                    .unknown(UnknownLicenseAction.WARN)
                                                    .build();
        PolicyPackDecisionSource source = new PolicyPackDecisionSource(resolve(pack));

        PolicyDecisionSource updated = source.withUnknownAction(UnknownLicenseAction.FAIL);

        assertThat(updated.unknownAction()).isEqualTo(UnknownLicenseAction.FAIL);
        assertThat(source.unknownAction()).isEqualTo(UnknownLicenseAction.WARN);
    }

    @Test
    void attributionForNonMatchingLicenseIsEmpty() {
        PolicyPack               pack   = PolicyPack.builder()
                                                    .id("test")
                                                    .version(1)
                                                    .build();
        PolicyPackDecisionSource source = new PolicyPackDecisionSource(resolve(pack));

        assertThat(source.attributionFor("Nonexistent")).isEmpty();
        assertThat(source.attributionFor(null)).isEmpty();
    }
}
