package com.github.curiousoddman.llc.core.pack;

import java.io.IOException;
import java.io.InputStream;
import java.net.JarURLConnection;
import java.net.URISyntaxException;
import java.net.URL;
import java.net.URLConnection;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Enumeration;
import java.util.List;
import java.util.Objects;
import java.util.jar.JarEntry;
import java.util.jar.JarFile;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * A {@link PackSource} backed by bundled classpath resources laid out as
 * {@code <resourceRoot>/<id>/<version>.yml} — the convention Phase 16 (Knowledge
 * Packs, root {@code "knowledge-packs"}) and Phase 18 (Policy Packs, root
 * {@code "policy-packs"}) both bundle their built-in packs under.
 *
 * <p>Works whether {@code resourceRoot} resolves to an exploded directory
 * (the common case in tests and IDE runs) or to entries inside a jar (the
 * common case once the plugin is actually packaged and published) — both
 * are scanned via {@link ClassLoader#getResources}, since a resource root
 * can legitimately appear more than once across the classpath (e.g. a
 * plugin jar plus a locally-published override); results from every
 * occurrence found are combined.
 */
public final class ClasspathPackSource implements PackSource {

    private final String      resourceRoot;
    private final ClassLoader classLoader;

    /**
     * @param resourceRoot the classpath resource root, e.g.
     *                     {@code "knowledge-packs"} or {@code "policy-packs"}
     *                     — no leading or trailing slash
     */
    public ClasspathPackSource(String resourceRoot) {
        this(resourceRoot, ClasspathPackSource.class.getClassLoader());
    }

    public ClasspathPackSource(String resourceRoot, ClassLoader classLoader) {
        this.resourceRoot = normalizeRoot(Objects.requireNonNull(resourceRoot, "resourceRoot must not be null"));
        this.classLoader = Objects.requireNonNull(classLoader, "classLoader must not be null");
    }

    private static String normalizeRoot(String root) {
        String trimmed = root.trim();
        while (trimmed.startsWith("/")) {
            trimmed = trimmed.substring(1);
        }
        while (trimmed.endsWith("/")) {
            trimmed = trimmed.substring(0, trimmed.length() - 1);
        }
        if (trimmed.isEmpty()) {
            throw new IllegalArgumentException("resourceRoot must not be blank");
        }
        return trimmed;
    }

    @Override
    public List<PackIdentity> list() {
        List<PackIdentity> result = new ArrayList<>();
        try {
            Enumeration<URL> roots = classLoader.getResources(resourceRoot);
            while (roots.hasMoreElements()) {
                result.addAll(listUnder(roots.nextElement()));
            }
        } catch (IOException e) {
            throw new PackSourceException("Could not enumerate classpath resource root '" + resourceRoot + "'", e);
        }
        return result;
    }

    private List<PackIdentity> listUnder(URL root) {
        String protocol = root.getProtocol();
        if ("file".equals(protocol)) {
            return listUnderDirectory(root);
        }
        if ("jar".equals(protocol)) {
            return listUnderJar(root);
        }
        throw new PackSourceException(
                "Unsupported classpath protocol '" + protocol + "' for resource root '" + resourceRoot + "' (" + root + ")");
    }

    private List<PackIdentity> listUnderDirectory(URL root) {
        Path rootDir;
        try {
            rootDir = Path.of(root.toURI());
        } catch (URISyntaxException e) {
            throw new PackSourceException("Malformed classpath resource root URL: " + root, e);
        }
        List<PackIdentity> result = new ArrayList<>();
        if (!Files.isDirectory(rootDir)) {
            return result;
        }
        try (Stream<Path> idDirs = Files.list(rootDir)) {
            for (Path idDir : idDirs.filter(Files::isDirectory)
                                    .collect(Collectors.toList())) {
                String id = idDir.getFileName()
                                 .toString();
                try (Stream<Path> versionFiles = Files.list(idDir)) {
                    for (Path versionFile : versionFiles.filter(ClasspathPackSource::isYamlFile)
                                                        .collect(Collectors.toList())) {
                        result.add(new PackIdentity(id, stripYamlExtension(versionFile.getFileName()
                                                                                      .toString())));
                    }
                }
            }
        } catch (IOException e) {
            throw new PackSourceException("Could not list classpath resource directory: " + rootDir, e);
        }
        return result;
    }

    private List<PackIdentity> listUnderJar(URL root) {
        List<PackIdentity> result = new ArrayList<>();
        try {
            URLConnection connection = root.openConnection();
            if (!(connection instanceof JarURLConnection)) {
                throw new PackSourceException("Expected a jar: URL connection for " + root);
            }
            JarURLConnection jarConnection = (JarURLConnection) connection;
            try (JarFile jarFile = jarConnection.getJarFile()) {
                String                prefix  = resourceRoot + "/";
                Enumeration<JarEntry> entries = jarFile.entries();
                while (entries.hasMoreElements()) {
                    JarEntry entry = entries.nextElement();
                    if (entry.isDirectory() || !entry.getName()
                                                     .startsWith(prefix)) {
                        continue;
                    }
                    String remainder = entry.getName()
                                            .substring(prefix.length());
                    // Expect exactly "<id>/<version>.yml" - one path separator, one .yml file.
                    int separator = remainder.indexOf('/');
                    if (separator < 0 || remainder.indexOf('/', separator + 1) >= 0) {
                        continue;
                    }
                    String id       = remainder.substring(0, separator);
                    String fileName = remainder.substring(separator + 1);
                    if (isYamlFile(fileName)) {
                        result.add(new PackIdentity(id, stripYamlExtension(fileName)));
                    }
                }
            }
        } catch (IOException e) {
            throw new PackSourceException("Could not read jar for classpath resource root '" + resourceRoot + "'", e);
        }
        return result;
    }

    @Override
    public InputStream open(PackIdentity id) {
        Objects.requireNonNull(id, "id must not be null");
        String      path = resourceRoot + "/" + id.getId() + "/" + id.getVersion() + ".yml";
        InputStream in   = classLoader.getResourceAsStream(path);
        if (in == null) {
            throw new PackSourceException("No such classpath pack resource: " + path);
        }
        return in;
    }

    private static boolean isYamlFile(Path path) {
        return isYamlFile(path.getFileName()
                              .toString());
    }

    private static boolean isYamlFile(String fileName) {
        return fileName.endsWith(".yml") || fileName.endsWith(".yaml");
    }

    private static String stripYamlExtension(String fileName) {
        if (fileName.endsWith(".yml")) {
            return fileName.substring(0, fileName.length() - ".yml".length());
        }
        if (fileName.endsWith(".yaml")) {
            return fileName.substring(0, fileName.length() - ".yaml".length());
        }
        return fileName;
    }
}
