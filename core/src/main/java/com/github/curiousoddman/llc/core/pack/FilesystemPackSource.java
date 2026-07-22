package com.github.curiousoddman.llc.core.pack;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * A {@link PackSource} backed by plain files on disk, laid out exactly like
 * {@link ClasspathPackSource}'s bundled convention —
 * {@code <root>/<id>/<version>.yml} — but rooted at an arbitrary directory
 * instead of a classpath resource root. This is how an organization
 * publishes its own Knowledge or Policy Packs without needing to build a
 * jar at all (requirements-policy-packs.md §11 "Organizations should be
 * able to publish policy packs", §12 "filesystem" distribution).
 */
public final class FilesystemPackSource implements PackSource {

    private final Path root;

    public FilesystemPackSource(Path root) {
        this.root = Objects.requireNonNull(root, "root must not be null");
    }

    @Override
    public List<PackIdentity> list() {
        List<PackIdentity> result = new ArrayList<>();
        if (!Files.isDirectory(root)) {
            return result;
        }
        try (Stream<Path> idDirs = Files.list(root)) {
            for (Path idDir : idDirs.filter(Files::isDirectory)
                                    .collect(Collectors.toList())) {
                String id = idDir.getFileName()
                                 .toString();
                try (Stream<Path> versionFiles = Files.list(idDir)) {
                    for (Path versionFile : versionFiles.filter(FilesystemPackSource::isYamlFile)
                                                        .collect(Collectors.toList())) {
                        result.add(new PackIdentity(id, stripYamlExtension(versionFile.getFileName()
                                                                                      .toString())));
                    }
                }
            }
        } catch (IOException e) {
            throw new PackSourceException("Could not list filesystem pack root: " + root, e);
        }
        return result;
    }

    @Override
    public InputStream open(PackIdentity id) {
        Objects.requireNonNull(id, "id must not be null");
        Path file = root.resolve(id.getId())
                        .resolve(id.getVersion() + ".yml");
        try {
            return Files.newInputStream(file);
        } catch (NoSuchFileException e) {
            throw new PackSourceException("No such pack file: " + file, e);
        } catch (IOException e) {
            throw new PackSourceException("Could not open pack file: " + file, e);
        }
    }

    private static boolean isYamlFile(Path path) {
        String fileName = path.getFileName()
                              .toString();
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
