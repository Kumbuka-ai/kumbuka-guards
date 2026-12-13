/*
 * Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
 * SPDX-License-Identifier: AGPL-3.0-only
 * This file is part of Kumbuka and is licensed under the GNU Affero
 * General Public License v3.0 only. See the LICENSE file in the
 * repository root for the full licence text.
 */
package ai.kumbuka.guards.templates;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * The sync tool writes every copy where the drift probe reads it, with the
 * service name in exactly the places the rewriting names, overwrites a copy
 * that drifted, writes nothing on a second run, touches nothing beside the
 * copies, refuses a base package that no service of the platform has, and
 * refuses, writing nothing, a path that a symbolic link would lead out of the
 * source root.
 */
class TemplateSyncTest {

    private static final ServiceName MEMORY = ServiceName.of("ai.kumbuka.memory", "memory");

    @Test
    void writes_every_copy_under_the_base_package_at_its_copy_path(@TempDir Path root) {
        CanonicalSources sources = CanonicalSources.load();

        List<TemplateSync.Copy> copies = TemplateSync.sync(MEMORY, root, sources);

        assertThat(copies).hasSize(sources.all().size())
            .allSatisfy(copy -> assertThat(copy.outcome()).isEqualTo(TemplateSync.Outcome.WRITTEN));
        assertThat(copies).extracting(TemplateSync.Copy::path).contains(
            root.resolve("ai/kumbuka/memory/tenancy/TenancyConfigurationGuard.java"),
            root.resolve("ai/kumbuka/memory/tenancy/TenantBound.java"),
            root.resolve("ai/kumbuka/memory/surface/CanonicalJson.java"),
            root.resolve("ai/kumbuka/memory/surface/Count.java"),
            root.resolve("ai/kumbuka/memory/domain/Page.java"));
        for (CanonicalSource source : sources.all()) {
            assertThat(root.resolve("ai/kumbuka/memory").resolve(source.copyPath())).isRegularFile();
        }
    }

    @Test
    void replaces_the_declarations_and_the_site_and_nothing_else(@TempDir Path root) throws IOException {
        CanonicalSources sources = CanonicalSources.load();
        TemplateSync.sync(MEMORY, root, sources);

        for (CanonicalSource source : sources.all()) {
            List<String> canonical = source.text().lines().toList();
            List<String> copy = Files.readAllLines(TemplateSync.copyPath(root, MEMORY, source), StandardCharsets.UTF_8);
            assertThat(copy).as(source.path()).hasSameSizeAs(canonical);
            for (int i = 0; i < canonical.size(); i++) {
                String expected = canonical.get(i);
                String written = copy.get(i);
                if (expected.startsWith("package ai.kumbuka.template.") || expected.startsWith("import ai.kumbuka.template.")
                        || expected.startsWith("import static ai.kumbuka.template.")) {
                    assertThat(written).as("%s line %d", source.path(), i + 1)
                        .isEqualTo(expected.replace("ai.kumbuka.template.", "ai.kumbuka.memory."));
                } else if (expected.equals(ServiceName.canonicalSite())) {
                    assertThat(source.copyPath()).isEqualTo("tenancy/TenancyConfigurationGuard.java");
                    assertThat(written).isEqualTo("    public static final String SERVICE = \"memory\";");
                } else {
                    assertThat(written).as("%s line %d is the canonical line", source.path(), i + 1).isEqualTo(expected);
                }
            }
            assertThat(String.join("\n", copy)).doesNotContain("ai.kumbuka.template").doesNotContain("\"template\"");
        }
    }

    @Test
    void a_second_run_writes_nothing_new(@TempDir Path root) throws IOException {
        CanonicalSources sources = CanonicalSources.load();
        TemplateSync.sync(MEMORY, root, sources);
        List<String> before = snapshot(root);

        List<TemplateSync.Copy> second = TemplateSync.sync(MEMORY, root, sources);

        assertThat(second).allSatisfy(copy -> assertThat(copy.outcome()).isEqualTo(TemplateSync.Outcome.UNCHANGED));
        assertThat(snapshot(root)).isEqualTo(before);
    }

    @Test
    void overwrites_a_copy_that_drifted_and_only_that_one(@TempDir Path root) throws IOException {
        CanonicalSources sources = CanonicalSources.load();
        TemplateSync.sync(MEMORY, root, sources);
        Path guard = root.resolve("ai/kumbuka/memory/tenancy/TenancyConfigurationGuard.java");
        String written = Files.readString(guard);
        Files.writeString(guard, written.replace("SERVICE = \"memory\"", "SERVICE = \"worklist\""));

        List<TemplateSync.Copy> again = TemplateSync.sync(MEMORY, root, sources);

        assertThat(again).filteredOn(copy -> copy.outcome() == TemplateSync.Outcome.WRITTEN)
            .extracting(TemplateSync.Copy::path).containsExactly(guard);
        assertThat(Files.readString(guard)).isEqualTo(written);
    }

    @Test
    void touches_nothing_beside_the_copies(@TempDir Path root) throws IOException {
        Path own = root.resolve("ai/kumbuka/memory/tenancy/OwnClass.java");
        Path beside = root.resolve("ai/kumbuka/other/Thing.java");
        Files.createDirectories(own.getParent());
        Files.createDirectories(beside.getParent());
        Files.writeString(own, "own\n");
        Files.writeString(beside, "beside\n");
        CanonicalSources sources = CanonicalSources.load();

        List<TemplateSync.Copy> copies = TemplateSync.sync(MEMORY, root, sources);

        assertThat(Files.readString(own)).isEqualTo("own\n");
        assertThat(Files.readString(beside)).isEqualTo("beside\n");
        try (Stream<Path> files = Files.walk(root)) {
            assertThat(files.filter(Files::isRegularFile).toList())
                .containsExactlyInAnyOrderElementsOf(Stream.concat(copies.stream().map(TemplateSync.Copy::path),
                    Stream.of(own, beside)).toList());
        }
    }

    @Test
    void the_tool_reads_the_profile_and_reports_every_written_file(@TempDir Path dir) throws IOException {
        Path profile = dir.resolve("kumbuka-guards.yaml");
        Path root = Files.createDirectories(dir.resolve("src/main/java"));
        Files.writeString(profile, "profile: service\nservice: memory\nbasePackage: ai.kumbuka.memory\n");
        ByteArrayOutputStream out = new ByteArrayOutputStream();

        List<TemplateSync.Copy> copies = TemplateSync.run(
            new String[] {"--profile", profile.toString(), "--source-root", root.toString()},
            new PrintStream(out, true, StandardCharsets.UTF_8));

        List<String> lines = out.toString(StandardCharsets.UTF_8).lines().toList();
        assertThat(lines).hasSize(copies.size()).allSatisfy(line -> assertThat(line).startsWith("written "));
        assertThat(lines).contains("written " + root.resolve("ai/kumbuka/memory/tenancy/TenancyConfigurationGuard.java"));

        out.reset();
        TemplateSync.run(new String[] {"--profile", profile.toString(), "--source-root", root.toString()},
            new PrintStream(out, true, StandardCharsets.UTF_8));
        assertThat(out.toString(StandardCharsets.UTF_8).lines())
            .allSatisfy(line -> assertThat(line).startsWith("unchanged "));
    }

    @Test
    void the_tool_refuses_a_profile_whose_base_package_is_outside_ai_kumbuka(@TempDir Path dir) throws IOException {
        Path profile = dir.resolve("kumbuka-guards.yaml");
        Path root = Files.createDirectories(dir.resolve("src/main/java"));
        Files.writeString(profile, "profile: service\nservice: memory\nbasePackage: com.example.memory\n");

        assertThatThrownBy(() -> TemplateSync.run(
            new String[] {"--profile", profile.toString(), "--source-root", root.toString()}, System.out))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessageContaining("is not a package under ai.kumbuka.");
        try (Stream<Path> files = Files.walk(root)) {
            assertThat(files.filter(Files::isRegularFile)).as("a refused run writes nothing").isEmpty();
        }
    }

    @Test
    void the_tool_refuses_an_unknown_argument_and_a_source_root_that_is_a_file(@TempDir Path dir) throws IOException {
        Path file = Files.writeString(dir.resolve("file"), "no directory\n");

        assertThatThrownBy(() -> TemplateSync.run(new String[] {"--base", "ai.kumbuka.x"}, System.out))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessageContaining("unknown argument '--base'");
        assertThatThrownBy(() -> TemplateSync.sync(MEMORY, file, CanonicalSources.load()))
            .isInstanceOf(IllegalStateException.class)
            .hasMessageContaining("is no directory");
    }

    /**
     * A package directory of the tree that is a symbolic link to a directory
     * outside it: a write through it would land outside the source root. The
     * tool refuses before it writes anything, inside the tree or out.
     */
    @Test
    void refuses_a_package_directory_that_links_outside_the_source_root(@TempDir Path dir) throws IOException {
        Path root = Files.createDirectories(dir.resolve("src/main/java"));
        Path outside = Files.createDirectories(dir.resolve("outside"));
        Files.createDirectories(root.resolve("ai/kumbuka/memory"));
        Files.createSymbolicLink(root.resolve("ai/kumbuka/memory/tenancy"), outside);

        assertThatThrownBy(() -> TemplateSync.sync(MEMORY, root, CanonicalSources.load()))
            .as("RED STATE, observed: without the confinement the copies of tenancy are written into " + outside)
            .isInstanceOf(IllegalStateException.class)
            .hasMessageContaining("runs through the symbolic link " + root.resolve("ai/kumbuka/memory/tenancy"));
        try (Stream<Path> files = Files.walk(outside)) {
            assertThat(files.filter(Files::isRegularFile)).as("nothing was written outside the source root").isEmpty();
        }
        try (Stream<Path> files = Files.walk(root)) {
            assertThat(files.filter(Files::isRegularFile)).as("and no copy inside it either").isEmpty();
        }
    }

    /** A copy that is itself a link to a file outside the tree is not written through. */
    @Test
    void refuses_a_copy_that_is_a_link_to_a_file_outside_the_source_root(@TempDir Path dir) throws IOException {
        Path root = Files.createDirectories(dir.resolve("src/main/java"));
        Path outside = Files.writeString(dir.resolve("outside.java"), "outside\n");
        Path copy = root.resolve("ai/kumbuka/memory/surface/Count.java");
        Files.createDirectories(copy.getParent());
        Files.createSymbolicLink(copy, outside);

        assertThatThrownBy(() -> TemplateSync.sync(MEMORY, root, CanonicalSources.load()))
            .isInstanceOf(IllegalStateException.class)
            .hasMessageContaining("runs through the symbolic link " + copy);
        assertThat(Files.readString(outside)).isEqualTo("outside\n");
    }

    /** The source root itself may be reached through a link: it is the measure, and the copies land below it. */
    @Test
    void a_source_root_reached_through_a_link_is_written_below_its_real_path(@TempDir Path dir) throws IOException {
        Path real = Files.createDirectories(dir.resolve("real"));
        Path root = Files.createSymbolicLink(dir.resolve("linked"), real);

        List<TemplateSync.Copy> copies = TemplateSync.sync(MEMORY, root, CanonicalSources.load());

        assertThat(copies).allSatisfy(copy -> assertThat(copy.outcome()).isEqualTo(TemplateSync.Outcome.WRITTEN));
        assertThat(real.resolve("ai/kumbuka/memory/surface/Count.java")).isRegularFile();
    }

    private static List<String> snapshot(Path root) throws IOException {
        try (Stream<Path> files = Files.walk(root)) {
            return files.filter(Files::isRegularFile).sorted().map(file -> {
                try {
                    return file + " " + Files.getLastModifiedTime(file).toMillis() + " "
                        + ChecksumManifest.sha256(file);
                } catch (IOException e) {
                    throw new java.io.UncheckedIOException(e);
                }
            }).toList();
        }
    }
}
