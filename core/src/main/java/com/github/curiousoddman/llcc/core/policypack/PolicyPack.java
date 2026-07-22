package com.github.curiousoddman.llcc.core.policypack;

import com.github.curiousoddman.llcc.core.policy.UnknownLicenseAction;
import com.github.curiousoddman.llcc.core.utils.HasAliases;
import com.github.curiousoddman.llcc.core.utils.HasIdSetter;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

/**
 * In-memory representation of a single, as-yet-unresolved Policy Pack YAML
 * document (requirements-policy-packs.md §5, §7, §9, §10, §11), produced by
 * {@link PolicyPackLoader}.
 *
 * <p>"Unresolved" matters: if {@link #getExtends()} is present, this pack's
 * {@link #getLicenses()} map only holds <em>this</em> pack's own rules, not
 * its parent's — walking the {@code extends} chain into a flattened,
 * effective rule set is {@code PolicyPackResolver}'s job (Phase 18), not
 * this class's.
 *
 * <p><b>Scope note:</b> this class implements only the flat
 * {@code licenses: {ID: {action, reason}}} rule form from §5. The
 * "advanced policies" conditional form sketched in {@code knowledge-packs.md}'s
 * "Relationship with Policy Packs" section (e.g. {@code rules: - when:
 * {copyleft: strong} action: deny}) is explicitly out of scope here — it's
 * listed under requirements-policy-packs.md §15 "Future Enhancements"
 * ("conditional rules"), not the core §5 structure this phase implements.
 * Whoever picks up conditional rules next will need a new model alongside
 * (or replacing) {@link #getLicenses()}'s flat map.
 *
 * <p>Builder-style, immutable, matching {@code core.policy.Policy}'s and
 * {@code core.knowledgepack.KnowledgePack}'s shape.
 */
public final class PolicyPack {

    private final String                   id;
    private final String                   name;
    private final Integer                  version;
    private final String                   description;
    private final String                   extendsId;
    private final Map<String, LicenseRule> licenses;
    private final UnknownLicenseAction     unknown;
    private final Map<String, String>      aliases;

    private PolicyPack(Builder builder) {
        this.id = builder.id;
        this.name = builder.name;
        this.version = builder.version;
        this.description = builder.description;
        this.extendsId = builder.extendsId;
        this.licenses = Collections.unmodifiableMap(new LinkedHashMap<>(builder.licenses));
        this.unknown = builder.unknown;
        this.aliases = Collections.unmodifiableMap(new LinkedHashMap<>(builder.aliases));
    }

    /**
     * The pack's identifier, e.g. {@code "apache-2.0"}. This is what other
     * packs reference via {@link #getExtends()}, and what a
     * {@code PolicyPackRegistry} (Phase 19) looks packs up by.
     */
    public Optional<String> getId() {
        return Optional.ofNullable(id);
    }

    /**
     * Human-readable display name, e.g. {@code "Apache License 2.0"}.
     */
    public Optional<String> getName() {
        return Optional.ofNullable(name);
    }

    /**
     * The pack's own revision number, a plain integer (requirements-policy-packs.md
     * §5 example: {@code version: 1}) — not semver. Semver identifies a
     * <em>distribution</em> of a pack (a specific published artifact) and
     * lives in the distribution path/coordinates instead; see Phase 19.
     */
    public Optional<Integer> getVersion() {
        return Optional.ofNullable(version);
    }

    public Optional<String> getDescription() {
        return Optional.ofNullable(description);
    }

    /**
     * The parent pack's id, if this pack extends another
     * (requirements-policy-packs.md §10). Named {@code getExtends} (not
     * {@code extends}, a reserved word) to mirror the YAML key.
     */
    public Optional<String> getExtends() {
        return Optional.ofNullable(extendsId);
    }

    /**
     * This pack's own per-license rules, keyed by license identifier — does
     * <em>not</em> include anything inherited from {@link #getExtends()};
     * see the class javadoc.
     */
    public Map<String, LicenseRule> getLicenses() {
        return licenses;
    }

    /**
     * What to do with a dependency whose license matches none of this
     * pack's (or, once resolved, its ancestors') {@link #getLicenses()}
     * rules. Empty when the pack YAML omits the {@code unknown:} key
     * entirely — deliberately <em>not</em> defaulted to
     * {@link UnknownLicenseAction#UNKNOWN} here (unlike {@code core.policy.Policy}),
     * so {@code PolicyPackResolver} can tell "this pack didn't say" apart
     * from "this pack explicitly said unknown", and only fall through to a
     * parent pack's {@code unknown:} setting (or the final UNKNOWN default)
     * in the former case.
     */
    public Optional<UnknownLicenseAction> getUnknown() {
        return Optional.ofNullable(unknown);
    }

    /**
     * Pack-local free-text label to SPDX identifier normalization map,
     * layered on top of whatever Knowledge Pack aliases are registered
     * elsewhere (a {@code PolicyPackResolver}/registry concern, not this
     * class's).
     */
    public Map<String, String> getAliases() {
        return aliases;
    }

    public static Builder builder() {
        return new Builder();
    }

    @Override
    public String toString() {
        return "PolicyPack{"
                + "id=" + id
                + ", name=" + name
                + ", version=" + version
                + ", description=" + description
                + ", extends=" + extendsId
                + ", licenses=" + licenses.keySet()
                + ", unknown=" + unknown
                + ", aliases=" + aliases.keySet()
                + '}';
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof PolicyPack)) {
            return false;
        }
        PolicyPack that = (PolicyPack) o;
        return Objects.equals(id, that.id)
                && Objects.equals(name, that.name)
                && Objects.equals(version, that.version)
                && Objects.equals(description, that.description)
                && Objects.equals(extendsId, that.extendsId)
                && licenses.equals(that.licenses)
                && unknown == that.unknown
                && aliases.equals(that.aliases);
    }

    @Override
    public int hashCode() {
        return Objects.hash(id, name, version, description, extendsId, licenses, unknown, aliases);
    }

    public static final class Builder implements HasIdSetter<Builder>, HasAliases<Builder> {

        private String                   id;
        private String                   name;
        private Integer                  version;
        private String                   description;
        private String                   extendsId;
        private Map<String, LicenseRule> licenses = Collections.emptyMap();
        private UnknownLicenseAction     unknown;
        private Map<String, String>      aliases  = Collections.emptyMap();

        private Builder() {
        }

        public Builder id(String id) {
            this.id = id;
            return this;
        }

        public Builder name(String name) {
            this.name = name;
            return this;
        }

        public Builder version(Integer version) {
            this.version = version;
            return this;
        }

        public Builder description(String description) {
            this.description = description;
            return this;
        }

        /**
         * Named {@code extendsId} rather than {@code extends} since the
         * latter is a reserved word and can't be used as a method name.
         */
        public Builder extendsId(String extendsId) {
            this.extendsId = extendsId;
            return this;
        }

        public Builder licenses(Map<String, LicenseRule> licenses) {
            this.licenses = Objects.requireNonNull(licenses, "licenses must not be null");
            return this;
        }

        public Builder unknown(UnknownLicenseAction unknown) {
            this.unknown = Objects.requireNonNull(unknown, "unknown must not be null");
            return this;
        }

        public Builder aliases(Map<String, String> aliases) {
            this.aliases = Objects.requireNonNull(aliases, "aliases must not be null");
            return this;
        }

        public PolicyPack build() {
            return new PolicyPack(this);
        }
    }
}
