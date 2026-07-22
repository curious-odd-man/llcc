package com.github.curiousoddman.llcc.core.policy;

import com.github.curiousoddman.llcc.core.config.OverrideConfig;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class PolicyTest {

    @Test
    void builderDefaultsToEmptyPolicyWithUnknownAction() {
        Policy policy = Policy.builder()
                              .build();

        assertThat(policy.getProjectLicense()).isEmpty();
        assertThat(policy.getAllow()).isEmpty();
        assertThat(policy.getDeny()).isEmpty();
        assertThat(policy.getWarn()).isEmpty();
        assertThat(policy.getUnknownAction()).isEqualTo(UnknownLicenseAction.UNKNOWN);
        assertThat(policy.getOverrides()).isEmpty();
        assertThat(policy.getAliases()).isEmpty();
    }

    @Test
    void membershipChecksAreCaseInsensitive() {
        Policy policy = Policy.builder()
                              .allow(List.of("Apache-2.0", "MIT"))
                              .deny(List.of("GPL-3.0"))
                              .warn(List.of("LGPL-3.0"))
                              .build();

        assertThat(policy.isAllowed("apache-2.0")).isTrue();
        assertThat(policy.isAllowed("APACHE-2.0")).isTrue();
        assertThat(policy.isDenied("gpl-3.0")).isTrue();
        assertThat(policy.isWarned("lgpl-3.0")).isTrue();
        assertThat(policy.isAllowed("BSD-3-Clause")).isFalse();
    }

    @Test
    void membershipChecksHandleNullGracefully() {
        Policy policy = Policy.builder()
                              .allow(List.of("MIT"))
                              .build();

        assertThat(policy.isAllowed(null)).isFalse();
    }

    @Test
    void getAllowPreservesOriginalCasingAndOrder() {
        Policy policy = Policy.builder()
                              .allow(List.of("MIT", "Apache-2.0", "BSD-3-Clause"))
                              .build();

        assertThat(policy.getAllow()).containsExactly("MIT", "Apache-2.0", "BSD-3-Clause");
    }

    @Test
    void resolveAliasIsCaseSensitiveExactMatch() {
        Policy policy = Policy.builder()
                              .aliases(Map.of("Apache License 2.0", "Apache-2.0"))
                              .build();

        assertThat(policy.resolveAlias("Apache License 2.0")).contains("Apache-2.0");
        assertThat(policy.resolveAlias("apache license 2.0")).isEmpty();
        assertThat(policy.resolveAlias("Something else")).isEmpty();
        assertThat(policy.resolveAlias(null)).isEmpty();
    }

    @Test
    void overridesAreExposedByGroupArtifactKey() {
        Policy policy = Policy.builder()
                              .overrides(Map.of("org.foo:legacy-lib", OverrideConfig.license("Apache-2.0")))
                              .build();

        assertThat(policy.getOverrides()
                         .get("org.foo:legacy-lib")
                         .getLicense()).contains("Apache-2.0");
    }

    @Test
    void listsAreUnmodifiable() {
        Policy policy = Policy.builder()
                              .allow(List.of("MIT"))
                              .build();

        assertThatThrownBy(() -> policy.getAllow()
                                       .add("Apache-2.0"))
                .isInstanceOf(UnsupportedOperationException.class);
    }

    @Test
    void equalsAndHashCodeAreValueBased() {
        Policy a         = Policy.builder()
                                 .allow(List.of("MIT"))
                                 .unknownAction(UnknownLicenseAction.FAIL)
                                 .build();
        Policy b         = Policy.builder()
                                 .allow(List.of("MIT"))
                                 .unknownAction(UnknownLicenseAction.FAIL)
                                 .build();
        Policy different = Policy.builder()
                                 .allow(List.of("MIT"))
                                 .unknownAction(UnknownLicenseAction.WARN)
                                 .build();

        assertThat(a).isEqualTo(b)
                     .hasSameHashCodeAs(b);
        assertThat(a).isNotEqualTo(different);
    }

    @Test
    void withUnknownActionReplacesOnlyThatFieldAndLeavesOriginalUnchanged() {
        Policy original = Policy.builder()
                                .projectLicense("Apache-2.0")
                                .allow(List.of("MIT"))
                                .deny(List.of("GPL-3.0"))
                                .warn(List.of("MPL-2.0"))
                                .unknownAction(UnknownLicenseAction.WARN)
                                .overrides(Map.of("org.foo:legacy-lib", OverrideConfig.license("Apache-2.0")))
                                .aliases(Map.of("Apache License 2.0", "Apache-2.0"))
                                .build();

        Policy withForcedFail = original.withUnknownAction(UnknownLicenseAction.FAIL);

        assertThat(withForcedFail.getUnknownAction()).isEqualTo(UnknownLicenseAction.FAIL);
        assertThat(withForcedFail.getProjectLicense()).isEqualTo(original.getProjectLicense());
        assertThat(withForcedFail.getAllow()).isEqualTo(original.getAllow());
        assertThat(withForcedFail.getDeny()).isEqualTo(original.getDeny());
        assertThat(withForcedFail.getWarn()).isEqualTo(original.getWarn());
        assertThat(withForcedFail.getOverrides()).isEqualTo(original.getOverrides());
        assertThat(withForcedFail.getAliases()).isEqualTo(original.getAliases());
        assertThat(original.getUnknownAction()).isEqualTo(UnknownLicenseAction.WARN);
    }
}
