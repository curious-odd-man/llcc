package com.github.curiousoddman.llcc.core.policypack;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * One test per built-in Policy Pack (docs/implementation-plan-packs.md
 * Phase 18 "Tests"): asserts it parses, validates, and resolves without
 * error via {@link PolicyPackRegistry#buildIn()}, and that its "obviously
 * right" cases behave as expected - a regression net on the bundled YAML
 * content itself, not just the loader/resolver machinery.
 */
class BuiltInPolicyPacksTest {

    private static final List<String> BUILT_IN_IDS = List.of(
            "mit", "apache-2.0", "bsd-2-clause", "bsd-3-clause", "mpl-2.0"
    );

    @ParameterizedTest
    @ValueSource(strings = {"mit", "apache-2.0", "bsd-2-clause", "bsd-3-clause", "mpl-2.0"})
    void everyBuiltInPackParsesValidatesAndResolvesWithoutError(String id) {
        PolicyPackRegistry   registry = PolicyPackRegistry.buildIn();
        Optional<PolicyPack> pack     = registry.lookup(id);

        assertThat(pack).as("registered pack for '" + id + "'")
                        .isPresent();
        assertThat(pack.get()
                       .getId()).contains(id);
        assertThat(pack.get()
                       .getVersion()).contains(1);

        ResolvedPolicyPack resolved = new PolicyPackResolver().resolve(pack.get(), registry::lookup);
        assertThat(resolved.getLineage()).containsExactly(new PackIdentity(id, 1));
        assertThat(resolved.getLicenses()).isNotEmpty();
    }

    @Test
    void registryContainsExactlyTheInitialFiveBuiltInPacks() {
        PolicyPackRegistry registry = PolicyPackRegistry.buildIn();

        assertThat(registry.getPacks()).hasSize(BUILT_IN_IDS.size());
        for (String id : BUILT_IN_IDS) {
            assertThat(registry.lookup(id)).as("lookup('" + id + "')")
                                           .isPresent();
        }
    }

    // --- "obviously right" cases -----------------------------------------------

    @Test
    void mitPackAllowsMit() {
        ResolvedPolicyPack mit = resolveBuiltIn("mit");

        assertThat(mit.decisionFor("MIT")).isPresent();
        assertThat(mit.decisionFor("MIT")
                      .get()
                      .getRule()
                      .getAction()).isEqualTo(Decision.ALLOW);
    }

    @Test
    void mitPackDeniesGpl3() {
        ResolvedPolicyPack mit = resolveBuiltIn("mit");

        assertThat(mit.decisionFor("GPL-3.0")
                      .get()
                      .getRule()
                      .getAction()).isEqualTo(Decision.DENY);
    }

    @Test
    void apache2PackAllowsApache2AndDeniesGpl3() {
        ResolvedPolicyPack apache = resolveBuiltIn("apache-2.0");

        assertThat(apache.decisionFor("Apache-2.0")
                         .get()
                         .getRule()
                         .getAction()).isEqualTo(Decision.ALLOW);
        assertThat(apache.decisionFor("GPL-3.0")
                         .get()
                         .getRule()
                         .getAction()).isEqualTo(Decision.DENY);
        assertThat(apache.decisionFor("AGPL-3.0")
                         .get()
                         .getRule()
                         .getAction()).isEqualTo(Decision.DENY);
    }

    @Test
    void bsd2ClausePackAllowsAllPermissiveLicenses() {
        ResolvedPolicyPack bsd2 = resolveBuiltIn("bsd-2-clause");

        for (String permissive : List.of("MIT", "Apache-2.0", "BSD-2-Clause", "BSD-3-Clause")) {
            assertThat(bsd2.decisionFor(permissive)
                           .get()
                           .getRule()
                           .getAction())
                    .as(permissive)
                    .isEqualTo(Decision.ALLOW);
        }
    }

    @Test
    void bsd3ClausePackAllowsAllPermissiveLicenses() {
        ResolvedPolicyPack bsd3 = resolveBuiltIn("bsd-3-clause");

        for (String permissive : List.of("MIT", "Apache-2.0", "BSD-2-Clause", "BSD-3-Clause")) {
            assertThat(bsd3.decisionFor(permissive)
                           .get()
                           .getRule()
                           .getAction())
                    .as(permissive)
                    .isEqualTo(Decision.ALLOW);
        }
    }

    @Test
    void mplPackAllowsMplAndPermissiveButDeniesGplFamily() {
        ResolvedPolicyPack mpl = resolveBuiltIn("mpl-2.0");

        assertThat(mpl.decisionFor("MPL-2.0")
                      .get()
                      .getRule()
                      .getAction()).isEqualTo(Decision.ALLOW);
        assertThat(mpl.decisionFor("MIT")
                      .get()
                      .getRule()
                      .getAction()).isEqualTo(Decision.ALLOW);
        assertThat(mpl.decisionFor("GPL-2.0")
                      .get()
                      .getRule()
                      .getAction()).isEqualTo(Decision.DENY);
        assertThat(mpl.decisionFor("GPL-3.0")
                      .get()
                      .getRule()
                      .getAction()).isEqualTo(Decision.DENY);
        assertThat(mpl.decisionFor("AGPL-3.0")
                      .get()
                      .getRule()
                      .getAction()).isEqualTo(Decision.DENY);
    }

    @Test
    void everyBuiltInPackWarnsOnWeakCopyleftLicensesItDoesNotAllowOutright() {
        for (String id : BUILT_IN_IDS) {
            ResolvedPolicyPack resolved = resolveBuiltIn(id);
            for (String weakCopyleft : List.of("EPL-2.0", "LGPL-2.1", "LGPL-3.0")) {
                Decision action = resolved.decisionFor(weakCopyleft)
                                          .get()
                                          .getRule()
                                          .getAction();
                assertThat(action).as(id + " -> " + weakCopyleft)
                                  .isIn(Decision.ALLOW, Decision.WARN);
            }
        }
    }

    @Test
    void everyBuiltInRuleHasANonBlankReason() {
        for (String id : BUILT_IN_IDS) {
            ResolvedPolicyPack resolved = resolveBuiltIn(id);
            resolved.getLicenses()
                    .forEach((licenseId, resolvedRule) ->
                            assertThat(resolvedRule.getRule()
                                                   .getReason())
                                    .as(id + " -> " + licenseId)
                                    .isNotBlank());
        }
    }

    private static ResolvedPolicyPack resolveBuiltIn(String id) {
        PolicyPackRegistry registry = PolicyPackRegistry.buildIn();
        PolicyPack         pack     = registry.lookup(id)
                                              .orElseThrow();
        return new PolicyPackResolver().resolve(pack, registry::lookup);
    }
}
