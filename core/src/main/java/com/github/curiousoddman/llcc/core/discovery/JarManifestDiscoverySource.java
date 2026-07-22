package com.github.curiousoddman.llcc.core.discovery;

import com.github.curiousoddman.llcc.core.license.License;
import com.github.curiousoddman.llcc.core.license.LicenseSource;
import com.github.curiousoddman.llcc.core.policy.Policy;

import java.util.Arrays;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * Priority 5 of the discovery chain (requirements.md §6.2): well-known
 * {@code META-INF/MANIFEST.MF} license headers.
 *
 * <p>Checked in order, first non-blank value wins: {@code Bundle-License}
 * (the OSGi standard header — most reliably a real license identifier/URL,
 * so checked first), then the less formally standardized but still common
 * {@code License} and {@code Implementation-License} headers.
 *
 * <p>OSGi's {@code Bundle-License} grammar allows a
 * {@code <name>;link="<url>"} parameter form; only the name portion (before
 * the first {@code ;}) is used.
 */
public final class JarManifestDiscoverySource implements LicenseDiscoverySource {

    private static final List<String> CANDIDATE_HEADERS = Arrays.asList(
            "Bundle-License", "License", "Implementation-License"
    );

    @Override
    public LicenseSource getSourceType() {
        return LicenseSource.JAR_MANIFEST;
    }

    @Override
    public Optional<License> discover(LicenseDiscoveryContext context, Policy policy) {
        Objects.requireNonNull(context, "context must not be null");
        Objects.requireNonNull(policy, "policy must not be null");

        for (String header : CANDIDATE_HEADERS) {
            String raw = context.getManifestAttributes()
                                .get(header);
            if (raw == null || raw.trim()
                                  .isEmpty()) {
                continue;
            }
            String name = stripOsgiLinkParameter(raw.trim());
            if (name.isEmpty()) {
                continue;
            }
            String identifier = policy.resolveAlias(name)
                                      .orElse(name);
            return Optional.of(new License(identifier, LicenseSource.JAR_MANIFEST, raw));
        }
        return Optional.empty();
    }

    private static String stripOsgiLinkParameter(String value) {
        int semicolon = value.indexOf(';');
        return (semicolon >= 0 ? value.substring(0, semicolon) : value).trim();
    }
}
