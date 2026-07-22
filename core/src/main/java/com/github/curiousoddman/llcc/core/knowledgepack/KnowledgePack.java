package com.github.curiousoddman.llcc.core.knowledgepack;

import com.github.curiousoddman.llcc.core.utils.HasAliases;
import com.github.curiousoddman.llcc.core.utils.HasIdSetter;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

/**
 * In-memory representation of a Knowledge Pack document (docs/knowledge-packs.md),
 * produced by {@link KnowledgePackLoader}.
 *
 * <p>A Knowledge Pack contains only <b>factual</b> license metadata — never
 * allow/deny decisions or compatibility rules, which are the job of
 * {@code core.policypack.PolicyPack} (Phase 17). See {@link LicenseFact}'s
 * javadoc for how that separation is enforced at the type level.
 *
 * <p>Builder-style, immutable, matching {@code core.policy.Policy}'s shape.
 */
public final class KnowledgePack {

    private final String                      id;
    private final String                      version;
    private final Map<String, LicenseFact>    licenses;
    private final Map<String, String>         aliases;
    private final Map<String, ExpressionKind> expressions;
    private final Map<String, List<String>>   detection;
    private final Map<String, String>         deprecated;

    private KnowledgePack(Builder builder) {
        this.id = builder.id;
        this.version = builder.version;
        this.licenses = Collections.unmodifiableMap(new LinkedHashMap<>(builder.licenses));
        this.aliases = Collections.unmodifiableMap(new LinkedHashMap<>(builder.aliases));
        this.expressions = Collections.unmodifiableMap(new LinkedHashMap<>(builder.expressions));
        this.detection = Collections.unmodifiableMap(new LinkedHashMap<>(builder.detection));
        this.deprecated = Collections.unmodifiableMap(new LinkedHashMap<>(builder.deprecated));
    }

    /**
     * The pack's identifier, e.g. {@code "spdx-core"}.
     */
    public Optional<String> getId() {
        return Optional.ofNullable(id);
    }

    /**
     * The pack's version, e.g. {@code "1.0.0"}. Kept as a free-text string
     * (unlike {@code PolicyPack}'s plain-integer {@code version}, see
     * Phase 17) since Knowledge Pack versions in docs/knowledge-packs.md and
     * the Phase 16 built-in {@code spdx-core} pack use semver.
     */
    public Optional<String> getVersion() {
        return Optional.ofNullable(version);
    }

    /**
     * Per-license factual metadata, keyed by the license's canonical label
     * as written in the YAML (typically, but not necessarily validated
     * against, its SPDX identifier).
     */
    public Map<String, LicenseFact> getLicenses() {
        return licenses;
    }

    /**
     * Free-text label to SPDX identifier normalization map
     * (knowledge-packs.md "Aliases"), e.g.
     * {@code "Apache License Version 2.0" -> "Apache-2.0"}.
     */
    public Map<String, String> getAliases() {
        return aliases;
    }

    /**
     * Compound SPDX expressions this pack documents, keyed by the raw
     * expression string, e.g. {@code "MIT OR Apache-2.0" -> ExpressionKind.OR}
     * (knowledge-packs.md "SPDX Expressions").
     */
    public Map<String, ExpressionKind> getExpressions() {
        return expressions;
    }

    /**
     * Substring detection hints keyed by license identifier
     * (knowledge-packs.md "Detection Hints"), for assisting license text
     * scanning when metadata is incomplete.
     */
    public Map<String, List<String>> getDetection() {
        return detection;
    }

    /**
     * Deprecated SPDX identifier to replacement identifier mapping
     * (knowledge-packs.md "Deprecation Mapping"), e.g.
     * {@code "GPL-2.0" -> "GPL-2.0-only"}.
     */
    public Map<String, String> getDeprecated() {
        return deprecated;
    }

    public static Builder builder() {
        return new Builder();
    }

    @Override
    public String toString() {
        return "KnowledgePack{"
                + "id=" + id
                + ", version=" + version
                + ", licenses=" + licenses.keySet()
                + ", aliases=" + aliases.keySet()
                + ", expressions=" + expressions.keySet()
                + ", detection=" + detection.keySet()
                + ", deprecated=" + deprecated
                + '}';
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof KnowledgePack)) {
            return false;
        }
        KnowledgePack that = (KnowledgePack) o;
        return Objects.equals(id, that.id)
                && Objects.equals(version, that.version)
                && licenses.equals(that.licenses)
                && aliases.equals(that.aliases)
                && expressions.equals(that.expressions)
                && detection.equals(that.detection)
                && deprecated.equals(that.deprecated);
    }

    @Override
    public int hashCode() {
        return Objects.hash(id, version, licenses, aliases, expressions, detection, deprecated);
    }

    public static final class Builder implements HasIdSetter<Builder>, HasAliases<Builder> {
        private String                      id;
        private String                      version;
        private Map<String, LicenseFact>    licenses    = Collections.emptyMap();
        private Map<String, String>         aliases     = Collections.emptyMap();
        private Map<String, ExpressionKind> expressions = Collections.emptyMap();
        private Map<String, List<String>>   detection   = Collections.emptyMap();
        private Map<String, String>         deprecated  = Collections.emptyMap();

        private Builder() {
        }

        public Builder id(String id) {
            this.id = id;
            return this;
        }

        public Builder version(String version) {
            this.version = version;
            return this;
        }

        public Builder licenses(Map<String, LicenseFact> licenses) {
            this.licenses = Objects.requireNonNull(licenses, "licenses must not be null");
            return this;
        }

        public Builder aliases(Map<String, String> aliases) {
            this.aliases = Objects.requireNonNull(aliases, "aliases must not be null");
            return this;
        }

        public Builder expressions(Map<String, ExpressionKind> expressions) {
            this.expressions = Objects.requireNonNull(expressions, "expressions must not be null");
            return this;
        }

        public Builder detection(Map<String, List<String>> detection) {
            this.detection = Objects.requireNonNull(detection, "detection must not be null");
            return this;
        }

        public Builder deprecated(Map<String, String> deprecated) {
            this.deprecated = Objects.requireNonNull(deprecated, "deprecated must not be null");
            return this;
        }

        public KnowledgePack build() {
            return new KnowledgePack(this);
        }
    }
}
