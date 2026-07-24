package com.github.curiousoddman.llcc.core.pack;

import java.io.InputStream;
import java.util.List;

/**
 * A source of pack YAML content — Knowledge Packs or Policy Packs, this
 * interface doesn't know or care which — identified by {@code <id>/<version>}
 * pairs (requirements-policy-packs.md §12 "Distribution": "Policy Packs
 * should be loadable from bundled resources, filesystem, Maven repository,
 * Gradle dependency, Git repository (future)").
 *
 * <p>v1 ships two implementations, {@link ClasspathPackSource} (bundled
 * resources — Phases 16 and 18's built-in packs) and {@link FilesystemPackSource}
 * (organization-published packs on disk, §11/§12). It does <b>not</b> ship
 * a Maven-repository or Gradle-dependency implementation: resolving a
 * {@code groupId:artifactId:version} coordinate to a jar and extracting
 * pack YAML from it would require network access, which — per requirements.md
 * §14 "No external network access by default" and prompt1.md §7's "Not
 * implemented in v1" precedent for {@code core.discovery.LicenseDiscoveryProvider}
 * — this plugin doesn't do without explicit opt-in. This interface is the
 * extension point a future {@code MavenCoordinatePackSource} would
 * implement; its absence here is a deliberate scope boundary, not an
 * oversight. Git repository distribution is listed as "(future)" in §12
 * itself, so it isn't stubbed at all.
 */
public interface PackSource {

    /**
     * Every pack identity this source currently has available. Order is
     * not guaranteed to be meaningful; callers that need "the latest
     * version of pack X" should use {@link PackVersionResolver} rather than
     * relying on list order.
     *
     * @throws PackSourceException if the source can't be enumerated (e.g.
     *                             an I/O failure, or a malformed directory
     *                             layout)
     */
    List<PackIdentity> list();

    /**
     * Opens the raw YAML content for one specific pack identity. The
     * caller is responsible for closing the returned stream.
     *
     * @throws PackSourceException if {@code id} isn't available from this
     *                             source, or its content can't be opened
     */
    InputStream open(PackIdentity id);
}
