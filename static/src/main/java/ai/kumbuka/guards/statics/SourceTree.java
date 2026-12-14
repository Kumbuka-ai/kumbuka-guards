/*
 * Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
 * SPDX-License-Identifier: AGPL-3.0-only
 * This file is part of Kumbuka and is licensed under the GNU Affero
 * General Public License v3.0 only. See the LICENSE file in the
 * repository root for the full licence text.
 */
package ai.kumbuka.guards.statics;

import ai.kumbuka.guards.core.GuardProfile;

import java.io.IOException;
import java.io.Reader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Properties;
import java.util.stream.Stream;

/**
 * The files of a service module that the text probes read, and nothing they
 * decide.
 *
 * <p>Every path is relative to the module directory of the service, the
 * directory its build runs from, and can be set in the profile under
 * {@code settings.SourceTree}:
 *
 * <table>
 *   <caption>The keys of settings.SourceTree</caption>
 *   <tr><th>Key</th><th>Default</th><th>What it is</th></tr>
 *   <tr><td>{@code module}</td><td>{@code .}</td><td>the module directory, relative to the working directory</td></tr>
 *   <tr><td>{@code mainJava}</td><td>{@code src/main/java}</td><td>the main sources</td></tr>
 *   <tr><td>{@code mainResources}</td><td>{@code src/main/resources}</td><td>the main resources</td></tr>
 *   <tr><td>{@code testJava}</td><td>{@code src/test/java}</td><td>the test sources</td></tr>
 *   <tr><td>{@code configuration}</td><td>{@code application.properties}</td><td>the main configuration, under {@code mainResources}</td></tr>
 *   <tr><td>{@code migrationLines}</td><td>the locations of {@code quarkus.flyway.locations}, else {@code db/migration}</td><td>the migration directories, under {@code mainResources} unless written {@code module:<path>}</td></tr>
 *   <tr><td>{@code declaration}</td><td>{@code target/declaration.json}</td><td>the declaration the build writes</td></tr>
 *   <tr><td>{@code tools}</td><td>{@code target/tools.json}</td><td>the tool list the build writes, the result of {@code tools/list}</td></tr>
 * </table>
 *
 * <p>A directory that does not exist is refused rather than read as empty: a
 * probe that walks a missing tree finds nothing, and finding nothing reads as a
 * clean bill of health. A walk takes only the files under the directory of the
 * base package, so a probe judges the service and nothing beside it.
 */
public final class SourceTree {

    /** The section of the profile's settings this helper reads. */
    public static final String SECTION = "SourceTree";

    private final GuardProfile profile;
    private final ProbeSettings settings;
    private final Path module;

    private SourceTree(GuardProfile profile) {
        this.profile = profile;
        this.settings = ProbeSettings.of(profile, SECTION, "module", "mainJava", "mainResources", "testJava",
            "configuration", "migrationLines", "declaration", "tools");
        this.module = Path.of(settings.string("module", "."));
    }

    /** The source tree of the service the profile describes. */
    public static SourceTree of(GuardProfile profile) {
        return new SourceTree(profile);
    }

    /** The base package of the profile. */
    public String basePackage() {
        return profile.basePackage();
    }

    /** The module directory. */
    public Path module() {
        return directory(module, "the module directory (settings.SourceTree.module)");
    }

    /** The root of the main sources. */
    public Path mainJava() {
        return directory(module.resolve(settings.string("mainJava", "src/main/java")),
            "the main sources (settings.SourceTree.mainJava)");
    }

    /** The root of the main resources. */
    public Path mainResources() {
        return directory(module.resolve(settings.string("mainResources", "src/main/resources")),
            "the main resources (settings.SourceTree.mainResources)");
    }

    /** The root of the test sources. */
    public Path testJava() {
        return directory(module.resolve(settings.string("testJava", "src/test/java")),
            "the test sources (settings.SourceTree.testJava)");
    }

    /** The path of the declaration the build writes; it is not required to exist. */
    public Path declaration() {
        return module.resolve(settings.string("declaration", "target/declaration.json"));
    }

    /** The path of the tool list the build writes; it is not required to exist. */
    public Path tools() {
        return module.resolve(settings.string("tools", "target/tools.json"));
    }

    /** The path of the main configuration file. */
    public Path configurationFile() {
        return mainResources().resolve(settings.string("configuration", "application.properties"));
    }

    /** The main configuration, read as properties; refused when it is missing or empty. */
    public Properties configuration() {
        Path file = configurationFile();
        if (!Files.isRegularFile(file)) {
            throw new IllegalStateException("the main configuration " + file + " does not exist; set "
                + "settings.SourceTree.configuration to the file the service starts with");
        }
        Properties properties = properties(file);
        if (properties.isEmpty()) {
            throw new IllegalStateException("the main configuration " + file + " holds no key");
        }
        return properties;
    }

    /**
     * The migration directories of the service, in the order of the setting.
     * Without a setting, the locations Flyway is configured with: each
     * {@code classpath:} location under the main resources, each
     * {@code filesystem:} location under the module.
     */
    public List<Path> migrationLines() {
        List<String> lines = settings.list("migrationLines", List.of());
        List<Path> directories = new ArrayList<>();
        if (lines.isEmpty()) {
            String locations = configuration().getProperty("quarkus.flyway.locations", "classpath:db/migration");
            for (String location : locations.split(",")) {
                String trimmed = location.strip();
                if (trimmed.startsWith("filesystem:")) {
                    directories.add(directory(module.resolve(trimmed.substring("filesystem:".length())),
                        "the Flyway location " + trimmed));
                } else {
                    directories.add(directory(mainResources().resolve(trimmed.replaceFirst("^classpath:", "")),
                        "the Flyway location " + trimmed));
                }
            }
            return directories;
        }
        for (String line : lines) {
            Path path = line.startsWith("module:")
                ? module.resolve(line.substring("module:".length()))
                : mainResources().resolve(line);
            directories.add(directory(path, "the migration line " + line + " (settings.SourceTree.migrationLines)"));
        }
        return directories;
    }

    /**
     * Whether the module carries a migration line: one set under
     * {@code migrationLines}, a location {@code quarkus.flyway.locations}
     * names, or the default {@code db/migration} under the main resources. A
     * line that is named counts whether or not its directory exists, so
     * {@link #migrationLines()} refuses a missing one; only the default line,
     * named nowhere and absent, is no line.
     */
    public boolean carriesMigrationLines() {
        if (!settings.list("migrationLines", List.of()).isEmpty()) {
            return true;
        }
        Path file = configurationFile();
        if (Files.isRegularFile(file) && properties(file).containsKey("quarkus.flyway.locations")) {
            return true;
        }
        return Files.isDirectory(mainResources().resolve("db/migration"));
    }

    /** Every Java source under the base package of the main sources, in a stable order. */
    public List<Path> mainSources() {
        return sourcesUnderBase(mainJava());
    }

    /** Every Java source under the base package of the test sources, in a stable order. */
    public List<Path> testSources() {
        return sourcesUnderBase(testJava());
    }

    private List<Path> sourcesUnderBase(Path root) {
        Path base = root.resolve(basePackage().replace('.', '/'));
        if (!Files.isDirectory(base)) {
            throw new IllegalStateException("no source directory " + base + " for the base package '"
                + basePackage() + "' of " + profile.service() + "; a probe over no sources would pass "
                + "whatever the service does");
        }
        return javaFiles(base);
    }

    /** Every {@code .java} file under {@code directory}, in a stable order. */
    public static List<Path> javaFiles(Path directory) {
        try (Stream<Path> found = Files.walk(directory)) {
            return found.filter(f -> f.toString().endsWith(".java") && Files.isRegularFile(f)).sorted().toList();
        } catch (IOException unreadable) {
            throw new UncheckedIOException(unreadable);
        }
    }

    /** The fully qualified name a file declares, derived from its path under {@code root}. */
    public static String fqcn(Path root, Path file) {
        StringBuilder name = new StringBuilder();
        for (Path part : root.relativize(file)) {
            if (!name.isEmpty()) {
                name.append('.');
            }
            name.append(part);
        }
        return name.substring(0, name.length() - ".java".length());
    }

    /** The package a file sits in, as its directory says. */
    public static String packageOf(Path root, Path file) {
        String name = fqcn(root, file);
        int dot = name.lastIndexOf('.');
        return dot < 0 ? "" : name.substring(0, dot);
    }

    /**
     * The package of a file relative to the base package: {@code adapter.rest}
     * rather than the whole name, empty for a file directly in the base package.
     */
    public String layerOf(Path root, Path file) {
        return layerOf(basePackage(), packageOf(root, file));
    }

    /** The package {@code pkg} relative to {@code base}; empty where they are the same. */
    public static String layerOf(String base, String pkg) {
        if (pkg.equals(base)) {
            return "";
        }
        return pkg.startsWith(base + ".") ? pkg.substring(base.length() + 1) : pkg;
    }

    /** A file's text. */
    public static String text(Path file) {
        try {
            return Files.readString(file, StandardCharsets.UTF_8);
        } catch (IOException unreadable) {
            throw new UncheckedIOException(unreadable);
        }
    }

    /** A properties file, read as UTF-8. */
    public static Properties properties(Path file) {
        Properties properties = new Properties();
        try (Reader in = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
            properties.load(in);
        } catch (IOException unreadable) {
            throw new UncheckedIOException(unreadable);
        }
        return properties;
    }

    /** A file's text with its comments removed; string literals stay as they are. */
    public static String code(Path file) {
        return JavaText.withoutComments(text(file));
    }

    private static Path directory(Path path, String what) {
        if (!Files.isDirectory(path)) {
            throw new IllegalStateException(what + " is " + path.toAbsolutePath().normalize()
                + ", which is no directory; a probe over a missing tree would pass whatever the service does");
        }
        return path;
    }
}
