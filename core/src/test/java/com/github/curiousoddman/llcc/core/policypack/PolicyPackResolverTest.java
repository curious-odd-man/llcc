package com.github.curiousoddman.llcc.core.policypack;

import com.github.curiousoddman.llcc.core.policy.UnknownLicenseAction;
import org.junit.jupiter.api.Test;

import java.util.Map;
import java.util.Optional;
import java.util.function.Function;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * requirements-policy-packs.md §13 validation coverage: single-level
 * override, multi-level recursive inheritance, cycle detection, missing
 * parent detection - one test group per bullet, plus the merge semantics
 * (per-license-key override, alias merge, unknown fallthrough, lineage).
 */
class PolicyPackResolverTest {

    private final PolicyPackResolver resolver = new PolicyPackResolver();

    private static PolicyPack parent() {
        return PolicyPack.builder()
                         .id("parent")
                         .version(1)
                         .licenses(Map.of(
                                 "MIT", LicenseRule.of(Decision.ALLOW, "Permissive."),
                                 "GPL-3.0", LicenseRule.of(Decision.DENY, "Strong copyleft.")
                         ))
                         .aliases(Map.of("The MIT License", "MIT"))
                         .unknown(UnknownLicenseAction.WARN)
                         .build();
    }

    private static Function<String, Optional<PolicyPack>> lookupOf(PolicyPack... packs) {
        Map<String, PolicyPack> byId = new java.util.LinkedHashMap<>();
        for (PolicyPack p : packs) {
            byId.put(p.getId()
                      .orElseThrow(), p);
        }
        return id -> Optional.ofNullable(byId.get(id));
    }

    // --- single-level override -------------------------------------------------

    @Test
    void childRuleOverridesSameKeyFromParent() {
        PolicyPack parent = parent();
        PolicyPack child = PolicyPack.builder()
                                     .id("child")
                                     .version(1)
                                     .extendsId("parent")
                                     .licenses(Map.of("GPL-3.0", LicenseRule.of(Decision.WARN, "Reviewed and allowed with caution.")))
                                     .build();

        ResolvedPolicyPack resolved = resolver.resolve(child, lookupOf(parent));

        assertThat(resolved.getLicenses()
                           .get("GPL-3.0")
                           .getRule()
                           .getAction()).isEqualTo(Decision.WARN);
        assertThat(resolved.getLicenses()
                           .get("GPL-3.0")
                           .getSource()).isEqualTo(new PackIdentity("child", 1));
    }

    @Test
    void nonOverriddenParentRulesPassThrough() {
        PolicyPack parent = parent();
        PolicyPack child = PolicyPack.builder()
                                     .id("child")
                                     .version(1)
                                     .extendsId("parent")
                                     .licenses(Map.of("Apache-2.0", LicenseRule.of(Decision.ALLOW, "Also fine.")))
                                     .build();

        ResolvedPolicyPack resolved = resolver.resolve(child, lookupOf(parent));

        assertThat(resolved.getLicenses()
                           .get("MIT")
                           .getRule()
                           .getAction()).isEqualTo(Decision.ALLOW);
        assertThat(resolved.getLicenses()
                           .get("MIT")
                           .getSource()).isEqualTo(new PackIdentity("parent", 1));
        assertThat(resolved.getLicenses()
                           .get("Apache-2.0")
                           .getSource()).isEqualTo(new PackIdentity("child", 1));
    }

    @Test
    void aliasesMergeAcrossChainChildWinsOnCollision() {
        PolicyPack parent = parent(); // aliases: "The MIT License" -> MIT
        PolicyPack child = PolicyPack.builder()
                                     .id("child")
                                     .version(1)
                                     .extendsId("parent")
                                     .aliases(Map.of("The MIT License", "MIT", "Apache 2", "Apache-2.0"))
                                     .build();

        ResolvedPolicyPack resolved = resolver.resolve(child, lookupOf(parent));

        assertThat(resolved.getAliases())
                .containsEntry("The MIT License", "MIT")
                .containsEntry("Apache 2", "Apache-2.0");
    }

    @Test
    void unknownFallsThroughToParentWhenChildDoesNotSpecifyIt() {
        PolicyPack parent = parent(); // unknown: WARN
        PolicyPack child  = PolicyPack.builder()
                                      .id("child")
                                      .version(1)
                                      .extendsId("parent")
                                      .build();

        ResolvedPolicyPack resolved = resolver.resolve(child, lookupOf(parent));

        assertThat(resolved.getUnknown()).isEqualTo(UnknownLicenseAction.WARN);
    }

    @Test
    void unknownIsOverriddenWhenChildSpecifiesItExplicitly() {
        PolicyPack parent = parent(); // unknown: WARN
        PolicyPack child = PolicyPack.builder()
                                     .id("child")
                                     .version(1)
                                     .extendsId("parent")
                                     .unknown(UnknownLicenseAction.FAIL)
                                     .build();

        ResolvedPolicyPack resolved = resolver.resolve(child, lookupOf(parent));

        assertThat(resolved.getUnknown()).isEqualTo(UnknownLicenseAction.FAIL);
    }

    @Test
    void unknownDefaultsWhenNoPackInChainSpecifiesIt() {
        PolicyPack parent = PolicyPack.builder()
                                      .id("parent")
                                      .version(1)
                                      .build();
        PolicyPack child  = PolicyPack.builder()
                                      .id("child")
                                      .version(1)
                                      .extendsId("parent")
                                      .build();

        ResolvedPolicyPack resolved = resolver.resolve(child, lookupOf(parent));

        assertThat(resolved.getUnknown()).isEqualTo(UnknownLicenseAction.UNKNOWN);
    }

    @Test
    void lineageIsOrderedRootToChild() {
        PolicyPack parent = parent();
        PolicyPack child  = PolicyPack.builder()
                                      .id("child")
                                      .version(2)
                                      .extendsId("parent")
                                      .build();

        ResolvedPolicyPack resolved = resolver.resolve(child, lookupOf(parent));

        assertThat(resolved.getLineage()).containsExactly(
                new PackIdentity("parent", 1),
                new PackIdentity("child", 2)
        );
    }

    // --- multi-level recursive inheritance ---------------------------------------

    @Test
    void resolvesRecursiveMultiLevelInheritance() {
        PolicyPack grandparent = PolicyPack.builder()
                                           .id("grandparent")
                                           .version(1)
                                           .licenses(Map.of("MIT", LicenseRule.of(Decision.ALLOW, "Permissive.")))
                                           .build();
        PolicyPack parent = PolicyPack.builder()
                                      .id("parent")
                                      .version(1)
                                      .extendsId("grandparent")
                                      .licenses(Map.of("Apache-2.0", LicenseRule.of(Decision.ALLOW, "Also permissive.")))
                                      .build();
        PolicyPack child = PolicyPack.builder()
                                     .id("child")
                                     .version(1)
                                     .extendsId("parent")
                                     .licenses(Map.of("GPL-3.0", LicenseRule.of(Decision.DENY, "Strong copyleft.")))
                                     .build();

        ResolvedPolicyPack resolved = resolver.resolve(child, lookupOf(grandparent, parent, child));

        assertThat(resolved.getLicenses()
                           .get("MIT")
                           .getSource()
                           .getId()).isEqualTo("grandparent");
        assertThat(resolved.getLicenses()
                           .get("Apache-2.0")
                           .getSource()
                           .getId()).isEqualTo("parent");
        assertThat(resolved.getLicenses()
                           .get("GPL-3.0")
                           .getSource()
                           .getId()).isEqualTo("child");
        assertThat(resolved.getLineage()).extracting(PackIdentity::getId)
                                         .containsExactly("grandparent", "parent", "child");
    }

    @Test
    void multiLevelChildOverridesGrandparentRule() {
        PolicyPack grandparent = PolicyPack.builder()
                                           .id("grandparent")
                                           .version(1)
                                           .licenses(Map.of("GPL-3.0", LicenseRule.of(Decision.DENY, "Strong copyleft.")))
                                           .build();
        PolicyPack parent = PolicyPack.builder()
                                      .id("parent")
                                      .version(1)
                                      .extendsId("grandparent")
                                      .build();
        PolicyPack child = PolicyPack.builder()
                                     .id("child")
                                     .version(1)
                                     .extendsId("parent")
                                     .licenses(Map.of("GPL-3.0", LicenseRule.of(Decision.WARN, "Reviewed exception.")))
                                     .build();

        ResolvedPolicyPack resolved = resolver.resolve(child, lookupOf(grandparent, parent, child));

        assertThat(resolved.getLicenses()
                           .get("GPL-3.0")
                           .getRule()
                           .getAction()).isEqualTo(Decision.WARN);
        assertThat(resolved.getLicenses()
                           .get("GPL-3.0")
                           .getSource()
                           .getId()).isEqualTo("child");
    }

    // --- cycle detection ------------------------------------------------------------

    @Test
    void detectsDirectCycle() {
        PolicyPack a = PolicyPack.builder()
                                 .id("a")
                                 .version(1)
                                 .extendsId("b")
                                 .build();
        PolicyPack b = PolicyPack.builder()
                                 .id("b")
                                 .version(1)
                                 .extendsId("a")
                                 .build();

        assertThatThrownBy(() -> resolver.resolve(a, lookupOf(a, b)))
                .isInstanceOf(PolicyPackValidationException.class)
                .hasMessageContaining("a extends b extends a");
    }

    @Test
    void detectsSelfCycle() {
        PolicyPack a = PolicyPack.builder()
                                 .id("a")
                                 .version(1)
                                 .extendsId("a")
                                 .build();

        assertThatThrownBy(() -> resolver.resolve(a, lookupOf(a)))
                .isInstanceOf(PolicyPackValidationException.class)
                .hasMessageContaining("a extends a");
    }

    @Test
    void detectsLongerCycle() {
        PolicyPack a = PolicyPack.builder()
                                 .id("a")
                                 .version(1)
                                 .extendsId("b")
                                 .build();
        PolicyPack b = PolicyPack.builder()
                                 .id("b")
                                 .version(1)
                                 .extendsId("c")
                                 .build();
        PolicyPack c = PolicyPack.builder()
                                 .id("c")
                                 .version(1)
                                 .extendsId("a")
                                 .build();

        assertThatThrownBy(() -> resolver.resolve(a, lookupOf(a, b, c)))
                .isInstanceOf(PolicyPackValidationException.class)
                .hasMessageContaining("a extends b extends c extends a");
    }

    // --- missing parent ---------------------------------------------------------

    @Test
    void detectsMissingParent() {
        PolicyPack child = PolicyPack.builder()
                                     .id("child")
                                     .version(1)
                                     .extendsId("does-not-exist")
                                     .build();

        assertThatThrownBy(() -> resolver.resolve(child, lookupOf()))
                .isInstanceOf(PolicyPackValidationException.class)
                .hasMessageContaining("child")
                .hasMessageContaining("does-not-exist");
    }

    // --- id/version required for lineage -----------------------------------------

    @Test
    void rejectsPackMissingId() {
        PolicyPack child = PolicyPack.builder()
                                     .version(1)
                                     .build();

        assertThatThrownBy(() -> resolver.resolve(child, lookupOf()))
                .isInstanceOf(PolicyPackValidationException.class)
                .hasMessageContaining("id");
    }

    @Test
    void rejectsPackMissingVersion() {
        PolicyPack child = PolicyPack.builder()
                                     .id("child")
                                     .build();

        assertThatThrownBy(() -> resolver.resolve(child, lookupOf()))
                .isInstanceOf(PolicyPackValidationException.class)
                .hasMessageContaining("version");
    }

    // --- no extends at all --------------------------------------------------------

    @Test
    void resolvesAPackWithNoParentToItself() {
        PolicyPack standalone = PolicyPack.builder()
                                          .id("standalone")
                                          .version(1)
                                          .licenses(Map.of("MIT", LicenseRule.of(Decision.ALLOW, "Fine.")))
                                          .build();

        ResolvedPolicyPack resolved = resolver.resolve(standalone, lookupOf());

        assertThat(resolved.getLineage()).containsExactly(new PackIdentity("standalone", 1));
        assertThat(resolved.getLicenses()
                           .get("MIT")
                           .getSource()
                           .getId()).isEqualTo("standalone");
    }
}
