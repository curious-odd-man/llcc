package com.github.curiousoddman.llcc.core.policy;

import com.github.curiousoddman.llcc.core.config.OverrideConfig;
import com.github.curiousoddman.llcc.core.utils.HasAliases;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

/**
 * In-memory representation of a user-authored {@code licenses.yml} policy
 * (requirements.md §6.4, §6.6; prompt1.md §6), produced by
 * {@link PolicyLoader}.
 *
 * <p>This class only holds validated data — matching a dependency's license
 * against {@link #getAllow()}/{@link #getDeny()}/{@link #getWarn()} with the
 * deny-beats-warn-beats-allow precedence, and applying
 * {@link #getUnknownAction()}, is the Phase 4 policy evaluation engine's
 * job, not this class's. {@link #isAllowed}/{@link #isDenied}/{@link
 * #isWarned} are provided as simple case-insensitive membership checks the
 * evaluator can build on.
 *
 * <p>License identifier comparisons ({@link #isAllowed}, {@link #isDenied},
 * {@link #isWarned}) are case-insensitive, per the SPDX specification's
 * requirement that license identifier matching be case-insensitive. Alias
 * lookups ({@link #resolveAlias}) are case-sensitive exact matches instead,
 * since alias keys are arbitrary free-text label strings (e.g. POM
 * {@code <name>} values), not SPDX identifiers.
 */
public final class Policy {

    private final String                      projectLicense;
    private final List<String>                allow;
    private final List<String>                deny;
    private final List<String>                warn;
    private final Set<String>                 allowLookup;
    private final Set<String>                 denyLookup;
    private final Set<String>                 warnLookup;
    private final UnknownLicenseAction        unknownAction;
    private final Map<String, OverrideConfig> overrides;
    private final Map<String, String>         aliases;

    private Policy(Builder builder) {
        this.projectLicense = builder.projectLicense;
        this.allow = List.copyOf(builder.allow);
        this.deny = List.copyOf(builder.deny);
        this.warn = List.copyOf(builder.warn);
        this.allowLookup = toLookupSet(this.allow);
        this.denyLookup = toLookupSet(this.deny);
        this.warnLookup = toLookupSet(this.warn);
        this.unknownAction = builder.unknownAction;
        this.overrides = Collections.unmodifiableMap(new LinkedHashMap<>(builder.overrides));
        this.aliases = Collections.unmodifiableMap(new LinkedHashMap<>(builder.aliases));
    }

    private static Set<String> toLookupSet(List<String> values) {
        Set<String> lookup = new LinkedHashSet<>();
        for (String value : values) {
            lookup.add(value.toLowerCase(Locale.ROOT));
        }
        return lookup;
    }

    /**
     * The consuming project's own SPDX license identifier, if configured in
     * the policy YAML (as opposed to via {@code LicenseCheckerConfig}; the
     * two are reconciled by whichever plugin adapter builds the effective
     * config — see {@code core.config.LicenseCheckerConfig}).
     */
    public Optional<String> getProjectLicense() {
        return Optional.ofNullable(projectLicense);
    }

    /**
     * Raw {@code allow:} entries, in file order, original casing preserved
     * for display. Use {@link #isAllowed} for matching.
     */
    public List<String> getAllow() {
        return allow;
    }

    /**
     * Raw {@code deny:} entries, in file order, original casing preserved
     * for display. Use {@link #isDenied} for matching.
     */
    public List<String> getDeny() {
        return deny;
    }

    /**
     * Raw {@code warn:} entries, in file order, original casing preserved
     * for display. Use {@link #isWarned} for matching.
     */
    public List<String> getWarn() {
        return warn;
    }

    public boolean isAllowed(String licenseIdentifier) {
        return contains(allowLookup, licenseIdentifier);
    }

    public boolean isDenied(String licenseIdentifier) {
        return contains(denyLookup, licenseIdentifier);
    }

    public boolean isWarned(String licenseIdentifier) {
        return contains(warnLookup, licenseIdentifier);
    }

    private static boolean contains(Set<String> lookup, String licenseIdentifier) {
        return licenseIdentifier != null && lookup.contains(licenseIdentifier.toLowerCase(Locale.ROOT));
    }

    /**
     * What to do with a dependency whose license matches none of
     * {@link #getAllow()}, {@link #getDeny()}, or {@link #getWarn()}.
     * Defaults to {@link UnknownLicenseAction#UNKNOWN} when the policy YAML
     * has no {@code unknown:} key (see {@link Builder}).
     */
    public UnknownLicenseAction getUnknownAction() {
        return unknownAction;
    }

    /**
     * Manual per-dependency overrides keyed by {@code group:artifact}
     * (requirements.md §6.6), reusing {@code core.config.OverrideConfig}
     * since it's the same shape whether it arrives via the policy YAML or
     * inline plugin configuration (prompt1.md §9).
     */
    public Map<String, OverrideConfig> getOverrides() {
        return overrides;
    }

    /**
     * Free-text label to SPDX identifier normalization map (requirements-policy-packs.md
     * §8, honored per prompt1.md §6 even though full Policy Packs are out of
     * v1's scope), e.g. {@code "Apache License 2.0" -> "Apache-2.0"}.
     */
    public Map<String, String> getAliases() {
        return aliases;
    }

    /**
     * Looks up an exact, case-sensitive alias match for a raw detected
     * license label, e.g. as read from a POM {@code <name>} field.
     */
    public Optional<String> resolveAlias(String rawLicenseName) {
        if (rawLicenseName == null) {
            return Optional.empty();
        }
        return Optional.ofNullable(aliases.get(rawLicenseName));
    }

    /**
     * Returns a copy of this policy with {@link #getUnknownAction()} replaced, everything else
     * unchanged. Used by {@code core.engine.LicenseCheckEngine} to let a build tool's
     * {@code failOnUnknown} extension/parameter (a per-run boolean, requirements.md Section 8)
     * force {@link UnknownLicenseAction#FAIL} even when the policy YAML itself declares a
     * different {@code unknown:} action — without this, there'd be no way to reconcile the two
     * configuration layers without mutating or rebuilding the whole {@link Policy} by hand.
     */
    public Policy withUnknownAction(UnknownLicenseAction unknownAction) {
        return builder()
                .projectLicense(this.projectLicense)
                .allow(this.allow)
                .deny(this.deny)
                .warn(this.warn)
                .unknownAction(unknownAction)
                .overrides(this.overrides)
                .aliases(this.aliases)
                .build();
    }

    public static Builder builder() {
        return new Builder();
    }

    @Override
    public String toString() {
        return "Policy{"
                + "projectLicense=" + projectLicense
                + ", allow=" + allow
                + ", deny=" + deny
                + ", warn=" + warn
                + ", unknownAction=" + unknownAction
                + ", overrides=" + overrides.keySet()
                + ", aliases=" + aliases.keySet()
                + '}';
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof Policy)) {
            return false;
        }
        Policy that = (Policy) o;
        return Objects.equals(projectLicense, that.projectLicense)
                && allow.equals(that.allow)
                && deny.equals(that.deny)
                && warn.equals(that.warn)
                && unknownAction == that.unknownAction
                && overrides.equals(that.overrides)
                && aliases.equals(that.aliases);
    }

    @Override
    public int hashCode() {
        return Objects.hash(projectLicense, allow, deny, warn, unknownAction, overrides, aliases);
    }

    public static final class Builder implements HasAliases<Builder> {

        private String                      projectLicense;
        private List<String>                allow         = Collections.emptyList();
        private List<String>                deny          = Collections.emptyList();
        private List<String>                warn          = Collections.emptyList();
        private UnknownLicenseAction        unknownAction = UnknownLicenseAction.UNKNOWN;
        private Map<String, OverrideConfig> overrides     = Collections.emptyMap();
        private Map<String, String>         aliases       = Collections.emptyMap();

        private Builder() {
        }

        public Builder projectLicense(String projectLicense) {
            this.projectLicense = projectLicense;
            return this;
        }

        public Builder allow(List<String> allow) {
            this.allow = Objects.requireNonNull(allow, "allow must not be null");
            return this;
        }

        public Builder deny(List<String> deny) {
            this.deny = Objects.requireNonNull(deny, "deny must not be null");
            return this;
        }

        public Builder warn(List<String> warn) {
            this.warn = Objects.requireNonNull(warn, "warn must not be null");
            return this;
        }

        public Builder unknownAction(UnknownLicenseAction unknownAction) {
            this.unknownAction = Objects.requireNonNull(unknownAction, "unknownAction must not be null");
            return this;
        }

        public Builder overrides(Map<String, OverrideConfig> overrides) {
            this.overrides = Objects.requireNonNull(overrides, "overrides must not be null");
            return this;
        }

        public Builder aliases(Map<String, String> aliases) {
            this.aliases = Objects.requireNonNull(aliases, "aliases must not be null");
            return this;
        }

        public Policy build() {
            return new Policy(this);
        }
    }
}
