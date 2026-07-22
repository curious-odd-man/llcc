package com.github.curiousoddman.llcc.core.evaluation;

import com.github.curiousoddman.llcc.core.config.OverrideConfig;
import com.github.curiousoddman.llcc.core.policy.Policy;
import com.github.curiousoddman.llcc.core.policy.UnknownLicenseAction;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class FlatPolicyDecisionSourceTest {

    private final Policy policy = Policy.builder()
                                        .allow(List.of("MIT"))
                                        .deny(List.of("GPL-3.0"))
                                        .warn(List.of("MPL-2.0"))
                                        .unknownAction(UnknownLicenseAction.WARN)
                                        .aliases(Map.of("The MIT License", "MIT"))
                                        .overrides(Map.of("org.foo:bar", OverrideConfig.ignore()))
                                        .build();

    private final FlatPolicyDecisionSource source = new FlatPolicyDecisionSource(policy);

    @Test
    void delegatesAllowDenyWarnToThePolicy() {
        assertThat(source.isAllowed("MIT")).isTrue();
        assertThat(source.isDenied("GPL-3.0")).isTrue();
        assertThat(source.isWarned("MPL-2.0")).isTrue();
        assertThat(source.isAllowed("GPL-3.0")).isFalse();
    }

    @Test
    void delegatesUnknownActionAndAliasesAndOverrides() {
        assertThat(source.unknownAction()).isEqualTo(UnknownLicenseAction.WARN);
        assertThat(source.resolveAlias("The MIT License")).contains("MIT");
        assertThat(source.overrides()).containsKey("org.foo:bar");
    }

    @Test
    void attributionIsAlwaysEmpty() {
        assertThat(source.attributionFor("MIT")).isEmpty();
        assertThat(source.attributionFor("GPL-3.0")).isEmpty();
        assertThat(source.attributionFor("nonexistent")).isEmpty();
    }

    @Test
    void withUnknownActionReturnsAnUpdatedWrappedPolicy() {
        PolicyDecisionSource updated = source.withUnknownAction(UnknownLicenseAction.FAIL);

        assertThat(updated.unknownAction()).isEqualTo(UnknownLicenseAction.FAIL);
        // original untouched
        assertThat(source.unknownAction()).isEqualTo(UnknownLicenseAction.WARN);
    }

    @Test
    void getPolicyReturnsTheWrappedPolicy() {
        assertThat(source.getPolicy()).isSameAs(policy);
    }
}
