package com.github.curiousoddman.llcc.core.policypack;

import java.util.Objects;

/**
 * A {@link LicenseRule} as it appears in a {@link ResolvedPolicyPack}'s
 * effective {@code licenses} map, paired with which pack in the
 * {@code extends} chain it ultimately came from (requirements-policy-packs.md
 * §14: reports should show the "inherited policy" / which rule matched).
 */
public final class ResolvedRule {

    private final LicenseRule  rule;
    private final PackIdentity source;

    public ResolvedRule(LicenseRule rule, PackIdentity source) {
        this.rule = Objects.requireNonNull(rule, "rule must not be null");
        this.source = Objects.requireNonNull(source, "source must not be null");
    }

    public LicenseRule getRule() {
        return rule;
    }

    /**
     * The pack (id + version) whose {@code licenses:} entry this rule came
     * from — the closest pack to the resolved child in the inheritance
     * chain that defines this license key, not necessarily the child
     * itself.
     */
    public PackIdentity getSource() {
        return source;
    }

    @Override
    public String toString() {
        return "ResolvedRule{rule=" + rule + ", source=" + source + '}';
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof ResolvedRule)) {
            return false;
        }
        ResolvedRule that = (ResolvedRule) o;
        return rule.equals(that.rule) && source.equals(that.source);
    }

    @Override
    public int hashCode() {
        return Objects.hash(rule, source);
    }
}
