package com.github.curiousoddman.llcc.core.utils;

import com.github.curiousoddman.llcc.core.pack.PackIdentity;
import com.github.curiousoddman.llcc.core.spdx.SpdxExpressionParser;
import com.github.curiousoddman.llcc.core.spdx.SpdxExpressionSyntaxException;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import java.util.stream.Stream;


public class Utils {
    public static void collectVersionFiles(Stream<Path> idDirs, List<PackIdentity> result) throws IOException {
        for (Path idDir : idDirs.filter(Files::isDirectory)
                                .collect(Collectors.toList())) {
            String id = idDir.getFileName()
                             .toString();
            try (Stream<Path> versionFiles = Files.list(idDir)) {
                for (Path versionFile : versionFiles.filter(Utils::isYamlFile)
                                                    .collect(Collectors.toList())) {
                    result.add(new PackIdentity(id, stripYamlExtension(versionFile.getFileName()
                                                                                  .toString())));
                }
            }
        }
    }

    private static boolean isYamlFile(Path path) {
        return isYamlFile(path.getFileName()
                              .toString());
    }

    public static boolean isYamlFile(String fileName) {
        return fileName.endsWith(".yml") || fileName.endsWith(".yaml");
    }

    public static String stripYamlExtension(String fileName) {
        if (fileName.endsWith(".yml")) {
            return fileName.substring(0, fileName.length() - ".yml".length());
        }
        if (fileName.endsWith(".yaml")) {
            return fileName.substring(0, fileName.length() - ".yaml".length());
        }
        return fileName;
    }

    public static void readId(Map<?, ?> document, List<String> errors, HasIdSetter<?> builder) {
        if (!document.containsKey("id")) {
            return;
        }
        Object value = document.get("id");
        if (!(value instanceof String) || ((String) value).trim()
                                                          .isEmpty()) {
            errors.add("'id' must be a non-empty string, but was " + describeType(value));
            return;
        }
        builder.id(((String) value).trim());
    }


    public static String describeType(Object value) {
        if (value == null) {
            return "null";
        }
        if (value instanceof List) {
            return "a list";
        }
        if (value instanceof Map) {
            return "a mapping";
        }
        if (value instanceof Boolean) {
            return "a boolean";
        }
        if (value instanceof Number) {
            return "a number";
        }
        return "'" + value + "'";
    }

    public static void readAliases(SpdxExpressionParser spdxParser, Map<?, ?> document, List<String> errors, HasAliases<?> builder) {
        if (!document.containsKey("aliases")) {
            return;
        }
        Object value = document.get("aliases");
        if (!(value instanceof Map)) {
            errors.add("'aliases' must be a mapping of label to SPDX identifier, but was " + describeType(value));
            return;
        }
        Map<String, String> aliases = new LinkedHashMap<>();
        for (Map.Entry<?, ?> entry : ((Map<?, ?>) value).entrySet()) {
            Object rawKey   = entry.getKey();
            Object rawValue = entry.getValue();
            if (!(rawKey instanceof String) || ((String) rawKey).trim()
                                                                .isEmpty()) {
                errors.add("Alias key '" + rawKey + "' must be a non-empty string");
                continue;
            }
            if (!(rawValue instanceof String) || ((String) rawValue).trim()
                                                                    .isEmpty()) {
                errors.add("Alias target for '" + rawKey + "' must be a non-empty string, but was " + describeType(rawValue));
                continue;
            }
            String label  = (String) rawKey;
            String target = ((String) rawValue).trim();
            validateSpdxSyntax(spdxParser, target, "aliases['" + label + "']", errors);
            aliases.put(label, target);
        }
        builder.aliases(aliases);
    }

    public static void validateSpdxSyntax(SpdxExpressionParser spdxParser, String expression, String context, List<String> errors) {
        try {
            spdxParser.parse(expression);
        } catch (SpdxExpressionSyntaxException e) {
            errors.add("'" + context + "' ('" + expression + "') is not a valid SPDX license expression: " + e.getMessage());
        }
    }
}
