/*
 * Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
 * SPDX-License-Identifier: AGPL-3.0-only
 * This file is part of Kumbuka and is licensed under the GNU Affero
 * General Public License v3.0 only. See the LICENSE file in the
 * repository root for the full licence text.
 */
package ai.kumbuka.guards.statics;

import ai.kumbuka.guards.core.GuardProfile;
import ai.kumbuka.guards.core.ProfileKind;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.io.OutputStream;
import java.net.URL;
import java.net.URLClassLoader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.jar.JarEntry;
import java.util.jar.JarOutputStream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * The composed migration lines of {@code settings.SourceTree}: the
 * {@code .sql} files the class path of the test run holds under each, from a
 * JAR and from a directory outside the module alike, named
 * {@code classpath:<line>/<file>}; a file of the module is left out, and a
 * line under which the class path holds nothing -- a JAR without directory
 * entries for the line among it -- or an entry that is no {@code classpath:}
 * location, is refused naming the key. The migration lines
 * of the module stay as they are.
 */
class ComposedMigrationsTest {

    private static final String KEY = "settings.SourceTree.composedMigrationLines";

    @TempDir
    Path work;

    @Test
    void the_sql_files_of_a_jar_and_of_a_directory_outside_the_module_are_read_by_their_classpath_name()
            throws IOException {
        Path module = module();
        URL[] classPath = {jar(), outside(), module.resolve("target/classes").toUri().toURL()};

        Map<String, String> migrations = composed(classPath, module, "classpath:db/migration");

        assertThat(migrations).containsOnlyKeys(
            "classpath:db/migration/V9__legacy_membership.sql",
            "classpath:db/migration/core/V10__members.sql",
            "classpath:db/migration/V11__labels.sql");
        assertThat(migrations.get("classpath:db/migration/V9__legacy_membership.sql"))
            .isEqualTo("SELECT set_config('app.tenant_id', '', false);\nCREATE TABLE core.membership (id uuid);\n");
        assertThat(migrations.get("classpath:db/migration/V11__labels.sql"))
            .isEqualTo("CREATE TABLE core.label (id uuid);\n");
    }

    @Test
    void a_file_of_the_module_on_the_class_path_is_left_out() throws IOException {
        Path module = module();
        URL[] classPath = {module.resolve("target/classes").toUri().toURL(), jar()};

        Map<String, String> migrations = composed(classPath, module, "classpath:/db/migration/");

        assertThat(migrations).doesNotContainKey("classpath:db/migration/V1__own.sql")
            .containsKey("classpath:db/migration/V9__legacy_membership.sql");
        assertThat(migrations.values()).noneMatch(text -> text.contains("own.note"));
    }

    @Test
    void a_line_under_which_the_class_path_holds_no_sql_file_is_refused_naming_the_key() throws IOException {
        Path module = module();
        URL[] classPath = {jar(), outside()};

        assertThatThrownBy(() -> composed(classPath, module, "classpath:db/migration, classpath:db/elsewhere"))
            .isInstanceOf(IllegalStateException.class)
            .hasMessageContaining("classpath:db/elsewhere (" + KEY + ") holds no .sql file on the class path");
    }

    @Test
    void a_jar_without_directory_entries_for_the_line_is_refused_naming_the_key_and_the_missing_entries()
            throws IOException {
        Path module = module();
        URL[] classPath = {jarWithoutDirectories()};

        assertThatThrownBy(() -> composed(classPath, module, "classpath:db/migration"))
            .isInstanceOf(IllegalStateException.class)
            .hasMessageContaining("classpath:db/migration (" + KEY + ") holds no .sql file on the class path")
            .hasMessageContaining("a probe over an empty line would pass whatever the composed image does")
            .hasMessageContaining("a JAR without directory entries for the location is not read");
    }

    @Test
    void an_entry_without_the_classpath_prefix_is_refused_naming_the_key() throws IOException {
        Path module = module();
        URL[] classPath = {jar()};

        assertThatThrownBy(() -> composed(classPath, module, "db/migration"))
            .isInstanceOf(IllegalStateException.class)
            .hasMessageContaining("'db/migration' (" + KEY + ") names no location on the class path");
        assertThatThrownBy(() -> composed(classPath, module, "classpath:/"))
            .isInstanceOf(IllegalStateException.class)
            .hasMessageContaining("'classpath:/' (" + KEY + ")");
    }

    @Test
    void without_the_key_there_is_no_composed_line_and_with_it_the_module_carries_no_migration_line_of_its_own()
            throws IOException {
        Path bare = Files.createDirectories(work.resolve("edition"));
        Files.createDirectories(bare.resolve("src/main/resources"));

        assertThat(tree(bare, null).composedMigrationLines()).isEmpty();
        assertThat(tree(bare, null).composedMigrations()).isEmpty();
        assertThat(tree(bare, "classpath:db/migration").carriesMigrationLines()).isFalse();
        assertThat(tree(bare, "classpath:db/migration").composedMigrationLines())
            .containsExactly("classpath:db/migration");
    }

    /** Reads the composed migrations with {@code classPath} as the class path of the test run. */
    private static Map<String, String> composed(URL[] classPath, Path module, String lines) throws IOException {
        Thread thread = Thread.currentThread();
        ClassLoader before = thread.getContextClassLoader();
        try (URLClassLoader loader = new URLClassLoader(classPath, null)) {
            thread.setContextClassLoader(loader);
            return tree(module, lines).composedMigrations();
        } finally {
            thread.setContextClassLoader(before);
        }
    }

    private static SourceTree tree(Path module, String lines) {
        Map<String, String> settings = lines == null
            ? Map.of("module", module.toString())
            : Map.of("module", module.toString(), "composedMigrationLines", lines);
        return SourceTree.of(new GuardProfile(ProfileKind.EDITION, "notes", "ai.kumbuka.notes", List.of(),
            Map.of(SourceTree.SECTION, settings)));
    }

    /** A module with a migration line of its own, built into {@code target/classes} as a build does. */
    private Path module() throws IOException {
        Path module = work.resolve("module");
        for (String root : List.of("src/main/resources", "target/classes")) {
            write(module.resolve(root).resolve("db/migration/V1__own.sql"), "CREATE TABLE own.note (id uuid);\n");
        }
        return module;
    }

    /** A JAR of the core, with the directory entries a build writes. */
    private URL jar() throws IOException {
        Path jar = work.resolve("core.jar");
        if (!Files.exists(jar)) {
            try (JarOutputStream out = new JarOutputStream(Files.newOutputStream(jar))) {
                for (String directory : List.of("db/", "db/migration/", "db/migration/core/")) {
                    out.putNextEntry(new JarEntry(directory));
                    out.closeEntry();
                }
                entry(out, "db/migration/V9__legacy_membership.sql",
                    "SELECT set_config('app.tenant_id', '', false);\nCREATE TABLE core.membership (id uuid);\n");
                entry(out, "db/migration/core/V10__members.sql", "CREATE TABLE core.member (id uuid);\n");
                entry(out, "db/migration/README.txt", "not a migration\n");
                entry(out, "db/other/V1__elsewhere.sql", "CREATE TABLE core.other (id uuid);\n");
            }
        }
        return jar.toUri().toURL();
    }

    /** A JAR that holds a migration below the line but no directory entry for it or its parent. */
    private URL jarWithoutDirectories() throws IOException {
        Path jar = work.resolve("bare.jar");
        try (JarOutputStream out = new JarOutputStream(Files.newOutputStream(jar))) {
            entry(out, "db/migration/V1__a.sql", "CREATE TABLE core.a (id uuid);\n");
        }
        return jar.toUri().toURL();
    }

    /** A directory of the class path outside the module. */
    private URL outside() throws IOException {
        Path classes = work.resolve("outside");
        write(classes.resolve("db/migration/V11__labels.sql"), "CREATE TABLE core.label (id uuid);\n");
        Files.createDirectories(classes.resolve("db/elsewhere"));
        write(classes.resolve("db/elsewhere/notes.txt"), "no migration here\n");
        return classes.toUri().toURL();
    }

    private static void entry(JarOutputStream out, String name, String text) throws IOException {
        out.putNextEntry(new JarEntry(name));
        out.write(text.getBytes(StandardCharsets.UTF_8));
        out.closeEntry();
    }

    private static void write(Path file, String text) throws IOException {
        Files.createDirectories(file.getParent());
        try (OutputStream out = Files.newOutputStream(file)) {
            out.write(text.getBytes(StandardCharsets.UTF_8));
        }
    }
}
