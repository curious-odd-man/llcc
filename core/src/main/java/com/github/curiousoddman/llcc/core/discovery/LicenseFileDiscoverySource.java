package com.github.curiousoddman.llcc.core.discovery;

import com.github.curiousoddman.llcc.core.license.License;
import com.github.curiousoddman.llcc.core.license.LicenseSource;
import com.github.curiousoddman.llcc.core.policy.Policy;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.Enumeration;
import java.util.HashSet;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

/**
 * Priority 6 of the discovery chain (requirements.md §6.2): scans the
 * dependency's resolved jar for a bundled {@code LICENSE}/{@code COPYING}
 * file and matches its text against {@link LicenseTextFingerprints}.
 *
 * <p>Looks for an entry whose file name (last path segment, so this also
 * matches e.g. {@code META-INF/LICENSE.txt}) case-insensitively equals one
 * of the well-known names below, reads up to {@link #MAX_BYTES_READ} of its
 * content (license files are short; this both bounds memory use on
 * malformed/huge entries and keeps this step fast across large dependency
 * graphs — requirements.md §13), and fingerprint-matches that text.
 *
 * <p>Silently finds nothing (rather than failing discovery for the whole
 * dependency) if {@link LicenseDiscoveryContext#getArtifactFile()} is
 * absent, the file can't be opened, or no entry/fingerprint matches — a
 * corrupt or unusual jar shouldn't break the build.
 */
public final class LicenseFileDiscoverySource implements LicenseDiscoverySource {

    private static final int MAX_BYTES_READ = 8192;

    private static final Set<String> CANDIDATE_FILE_NAMES = new HashSet<>();

    static {
        CANDIDATE_FILE_NAMES.add("license");
        CANDIDATE_FILE_NAMES.add("license.txt");
        CANDIDATE_FILE_NAMES.add("license.md");
        CANDIDATE_FILE_NAMES.add("copying");
        CANDIDATE_FILE_NAMES.add("copying.txt");
    }

    @Override
    public LicenseSource getSourceType() {
        return LicenseSource.LICENSE_FILE_SCAN;
    }

    @Override
    public Optional<License> discover(LicenseDiscoveryContext context, Policy policy) {
        Objects.requireNonNull(context, "context must not be null");
        Objects.requireNonNull(policy, "policy must not be null");

        Optional<Path> artifactFile = context.getArtifactFile();
        if (artifactFile.isEmpty()) {
            return Optional.empty();
        }

        String text = readFirstLicenseFileEntry(artifactFile.get());
        if (text == null) {
            return Optional.empty();
        }

        return LicenseTextFingerprints.match(text)
                                      .map(identifier -> new License(identifier, LicenseSource.LICENSE_FILE_SCAN));
    }

    private String readFirstLicenseFileEntry(Path artifactFile) {
        try (ZipFile zipFile = new ZipFile(artifactFile.toFile())) {
            Enumeration<? extends ZipEntry> entries = zipFile.entries();
            while (entries.hasMoreElements()) {
                ZipEntry entry = entries.nextElement();
                if (entry.isDirectory() || !isCandidateFileName(entry.getName())) {
                    continue;
                }
                return readBounded(zipFile, entry);
            }
        } catch (IOException e) {
            return null;
        }
        return null;
    }

    private boolean isCandidateFileName(String entryName) {
        int    lastSlash  = Math.max(entryName.lastIndexOf('/'), entryName.lastIndexOf('\\'));
        String simpleName = lastSlash >= 0 ? entryName.substring(lastSlash + 1) : entryName;
        return CANDIDATE_FILE_NAMES.contains(simpleName.toLowerCase(Locale.ROOT));
    }

    private String readBounded(ZipFile zipFile, ZipEntry entry) throws IOException {
        try (InputStream in = zipFile.getInputStream(entry)) {
            byte[] buffer    = new byte[MAX_BYTES_READ];
            int    totalRead = 0;
            int    read;
            while (totalRead < buffer.length && (read = in.read(buffer, totalRead, buffer.length - totalRead)) != -1) {
                totalRead += read;
            }
            return new String(buffer, 0, totalRead, StandardCharsets.UTF_8);
        }
    }
}
