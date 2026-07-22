package com.github.curiousoddman.llcc.core.discovery;

import com.github.curiousoddman.llcc.core.license.License;
import com.github.curiousoddman.llcc.core.license.LicenseSource;
import com.github.curiousoddman.llcc.core.policy.Policy;
import com.github.curiousoddman.llcc.core.spdx.DefaultSpdxExpressionParser;
import com.github.curiousoddman.llcc.core.spdx.SpdxExpression;
import com.github.curiousoddman.llcc.core.spdx.SpdxExpressionParser;
import com.github.curiousoddman.llcc.core.spdx.SpdxExpressionSyntaxException;

import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.stream.Collectors;

/**
 * Priority 2 of the discovery chain (requirements.md §6.2): the dependency's
 * own POM or Gradle-metadata license text, but only when that raw text is
 * <em>already</em> syntactically valid SPDX on its own — no alias table
 * needed to make sense of it. This is what distinguishes it from the lower-
 * priority {@link MavenPomDiscoverySource} / {@link GradleMetadataDiscoverySource}
 * steps, which accept arbitrary free text.
 *
 * <p>Multiple license names from the same source (dual/multi-licensed
 * dependencies) are joined with {@code " OR "} before parsing, so e.g. POM
 * entries {@code ["MIT", "Apache-2.0"]} are recognized as the valid SPDX
 * expression {@code MIT OR Apache-2.0} (requirements.md §6.3 "multiple
 * licenses"), not just checked one at a time. POM text is tried before
 * Gradle-metadata text, mirroring their own relative priority (3 vs 4).
 */
public final class SpdxMetadataDiscoverySource implements LicenseDiscoverySource {

    private final SpdxExpressionParser spdxParser;

    public SpdxMetadataDiscoverySource() {
        this(new DefaultSpdxExpressionParser());
    }

    public SpdxMetadataDiscoverySource(SpdxExpressionParser spdxParser) {
        this.spdxParser = Objects.requireNonNull(spdxParser, "spdxParser must not be null");
    }

    @Override
    public LicenseSource getSourceType() {
        return LicenseSource.SPDX_METADATA;
    }

    @Override
    public Optional<License> discover(LicenseDiscoveryContext context, Policy policy) {
        Objects.requireNonNull(context, "context must not be null");
        Objects.requireNonNull(policy, "policy must not be null");

        Optional<License> fromPom = tryParse(context.getPomLicenseNames());
        if (fromPom.isPresent()) {
            return fromPom;
        }
        return tryParse(context.getGradleMetadataLicenseNames());
    }

    private Optional<License> tryParse(List<String> rawNames) {
        List<String> trimmed = rawNames.stream()
                                       .map(name -> name == null ? "" : name.trim())
                                       .filter(name -> !name.isEmpty())
                                       .collect(Collectors.toList());
        if (trimmed.isEmpty()) {
            return Optional.empty();
        }
        String combined = String.join(" OR ", trimmed);
        try {
            SpdxExpression expression = spdxParser.parse(combined);
            return Optional.of(new License(expression.toCanonicalString(), LicenseSource.SPDX_METADATA, combined));
        } catch (SpdxExpressionSyntaxException e) {
            return Optional.empty();
        }
    }
}
