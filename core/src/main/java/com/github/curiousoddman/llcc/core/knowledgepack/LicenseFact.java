package com.github.curiousoddman.llcc.core.knowledgepack;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

/**
 * Immutable, factual record of a single license's metadata within a
 * {@link KnowledgePack} (knowledge-packs.md "Supported Data").
 *
 * <p><b>Deliberately has no {@code action}/allow-deny field.</b> This is
 * enforced at the type level — no such field exists here, and none should
 * ever be added — so that Knowledge Packs structurally cannot express
 * allow/deny/compatibility decisions, matching knowledge-packs.md's
 * "A Knowledge Pack must not contain" list. Those decisions belong to
 * {@code core.policypack.PolicyPack} (Phase 17), which references
 * {@link #getSpdx()} identifiers but is a completely separate model.
 */
public final class LicenseFact {

    private final String              name;
    private final String              spdx;
    private final List<String>        aliases;
    private final String              family;
    private final boolean             osiApproved;
    private final boolean             fsfApproved;
    private final Copyleft            copyleft;
    private final boolean             patentGrant;
    private final String              reciprocal;
    private final boolean             allowsCommercialUse;
    private final List<String>        obligations;
    private final Map<String, String> references;

    private LicenseFact(Builder builder) {
        this.name = builder.name;
        this.spdx = builder.spdx;
        this.aliases = List.copyOf(builder.aliases);
        this.family = builder.family;
        this.osiApproved = builder.osiApproved;
        this.fsfApproved = builder.fsfApproved;
        this.copyleft = builder.copyleft;
        this.patentGrant = builder.patentGrant;
        this.reciprocal = builder.reciprocal;
        this.allowsCommercialUse = builder.allowsCommercialUse;
        this.obligations = List.copyOf(builder.obligations);
        this.references = Collections.unmodifiableMap(new LinkedHashMap<>(builder.references));
    }

    /**
     * Human-readable license name, e.g. {@code "Apache License 2.0"}.
     */
    public Optional<String> getName() {
        return Optional.ofNullable(name);
    }

    /**
     * The license's SPDX identifier, e.g. {@code "Apache-2.0"}.
     */
    public Optional<String> getSpdx() {
        return Optional.ofNullable(spdx);
    }

    /**
     * Alternative free-text names this license is commonly known by, e.g.
     * {@code "Apache License Version 2.0"}, {@code "Apache 2"}. These are
     * informational only — normalizing a raw label to an SPDX id for
     * lookup purposes is what {@link KnowledgePack#getAliases()} is for.
     */
    public List<String> getAliases() {
        return aliases;
    }

    /**
     * License family grouping, e.g. {@code "BSD"} for both
     * {@code BSD-2-Clause} and {@code BSD-3-Clause}.
     */
    public Optional<String> getFamily() {
        return Optional.ofNullable(family);
    }

    public boolean isOsiApproved() {
        return osiApproved;
    }

    public boolean isFsfApproved() {
        return fsfApproved;
    }

    /**
     * Copyleft strength classification, if known.
     */
    public Optional<Copyleft> getCopyleft() {
        return Optional.ofNullable(copyleft);
    }

    public boolean isPatentGrant() {
        return patentGrant;
    }

    /**
     * Reciprocal-licensing classification (knowledge-packs.md
     * "Characteristics" example: {@code reciprocal: none}). Kept as a free-text
     * value rather than an enum since, unlike {@code copyleft}, no fixed
     * vocabulary is specified.
     */
    public Optional<String> getReciprocal() {
        return Optional.ofNullable(reciprocal);
    }

    public boolean isAllowsCommercialUse() {
        return allowsCommercialUse;
    }

    /**
     * Informational obligations this license imposes, e.g.
     * {@code "include-license"}, {@code "include-notice"},
     * {@code "preserve-copyright"}. These do not imply policy decisions
     * (knowledge-packs.md "Obligations").
     */
    public List<String> getObligations() {
        return obligations;
    }

    /**
     * Reference URLs keyed by kind, conventionally {@code spdx}, {@code text},
     * {@code osi} (knowledge-packs.md "Reference Links"), though any key is
     * accepted since this is purely informational.
     */
    public Map<String, String> getReferences() {
        return references;
    }

    public static Builder builder() {
        return new Builder();
    }

    @Override
    public String toString() {
        return "LicenseFact{"
                + "name=" + name
                + ", spdx=" + spdx
                + ", aliases=" + aliases
                + ", family=" + family
                + ", osiApproved=" + osiApproved
                + ", fsfApproved=" + fsfApproved
                + ", copyleft=" + copyleft
                + ", patentGrant=" + patentGrant
                + ", reciprocal=" + reciprocal
                + ", allowsCommercialUse=" + allowsCommercialUse
                + ", obligations=" + obligations
                + ", references=" + references
                + '}';
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof LicenseFact)) {
            return false;
        }
        LicenseFact that = (LicenseFact) o;
        return osiApproved == that.osiApproved
                && fsfApproved == that.fsfApproved
                && patentGrant == that.patentGrant
                && allowsCommercialUse == that.allowsCommercialUse
                && Objects.equals(name, that.name)
                && Objects.equals(spdx, that.spdx)
                && aliases.equals(that.aliases)
                && Objects.equals(family, that.family)
                && copyleft == that.copyleft
                && Objects.equals(reciprocal, that.reciprocal)
                && obligations.equals(that.obligations)
                && references.equals(that.references);
    }

    @Override
    public int hashCode() {
        return Objects.hash(name, spdx, aliases, family, osiApproved, fsfApproved, copyleft,
                patentGrant, reciprocal, allowsCommercialUse, obligations, references);
    }

    public static final class Builder {

        private String              name;
        private String              spdx;
        private List<String>        aliases     = Collections.emptyList();
        private String              family;
        private boolean             osiApproved;
        private boolean             fsfApproved;
        private Copyleft            copyleft;
        private boolean             patentGrant;
        private String              reciprocal;
        private boolean             allowsCommercialUse;
        private List<String>        obligations = Collections.emptyList();
        private Map<String, String> references  = Collections.emptyMap();

        private Builder() {
        }

        public Builder name(String name) {
            this.name = name;
            return this;
        }

        public Builder spdx(String spdx) {
            this.spdx = spdx;
            return this;
        }

        public Builder aliases(List<String> aliases) {
            this.aliases = Objects.requireNonNull(aliases, "aliases must not be null");
            return this;
        }

        public Builder family(String family) {
            this.family = family;
            return this;
        }

        public Builder osiApproved(boolean osiApproved) {
            this.osiApproved = osiApproved;
            return this;
        }

        public Builder fsfApproved(boolean fsfApproved) {
            this.fsfApproved = fsfApproved;
            return this;
        }

        public Builder copyleft(Copyleft copyleft) {
            this.copyleft = copyleft;
            return this;
        }

        public Builder patentGrant(boolean patentGrant) {
            this.patentGrant = patentGrant;
            return this;
        }

        public Builder reciprocal(String reciprocal) {
            this.reciprocal = reciprocal;
            return this;
        }

        public Builder allowsCommercialUse(boolean allowsCommercialUse) {
            this.allowsCommercialUse = allowsCommercialUse;
            return this;
        }

        public Builder obligations(List<String> obligations) {
            this.obligations = Objects.requireNonNull(obligations, "obligations must not be null");
            return this;
        }

        public Builder references(Map<String, String> references) {
            this.references = Objects.requireNonNull(references, "references must not be null");
            return this;
        }

        public LicenseFact build() {
            return new LicenseFact(this);
        }
    }
}
