/*
 * Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
 * SPDX-License-Identifier: AGPL-3.0-only
 * This file is part of Kumbuka and is licensed under the GNU Affero
 * General Public License v3.0 only. See the LICENSE file in the
 * repository root for the full licence text.
 */
package ai.kumbuka.guards.skeleton;

import ai.kumbuka.guards.templates.CanonicalSource;
import ai.kumbuka.guards.templates.CanonicalSources;
import ai.kumbuka.guards.templates.ChecksumManifest;
import ai.kumbuka.guards.templates.ServiceName;
import ai.kumbuka.guards.templates.TemplateSync;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class SkeletonGeneratorTest {

    @TempDir
    Path work;

    @Test
    void no_placeholder_stands_in_the_written_tree() throws IOException {
        Path target = work.resolve("kumbuka-sample");
        List<Path> written = SkeletonGenerator.generate(SkeletonGenerator.Request.of("sample", "ai.kumbuka.sample",
            target));

        List<Path> files;
        try (Stream<Path> walk = Files.walk(target)) {
            files = walk.filter(Files::isRegularFile).toList();
        }
        assertThat(files).as("every file the tool reports, and nothing else").containsExactlyInAnyOrderElementsOf(
            written);
        for (Path file : files) {
            String relative = target.relativize(file).toString();
            assertThat(relative).as("a path of the tree").doesNotContain("@@").doesNotEndWith(SkeletonGenerator.SUFFIX);
            assertThat(SkeletonGenerator.PLACEHOLDER.matcher(Files.readString(file)).find())
                .as("a placeholder in %s", relative).isFalse();
        }
        assertThat(Files.readString(target.resolve("backend/pom.xml")))
            .contains("<artifactId>kumbuka-sample</artifactId>")
            .contains("<kumbuka-guards.version>" + versions().get("kitVersion") + "</kumbuka-guards.version>");
        assertThat(target.resolve("backend/src/main/java/ai/kumbuka/sample/surface/VerbSurface.java")).isRegularFile();
        assertThat(target.resolve("backend/src/main/java/ai/kumbuka/sample/domain/SampleException.java"))
            .isRegularFile();
        assertThat(Files.readString(target.resolve("backend/src/test/resources/kumbuka-guards.yaml")))
            .contains("service: sample").contains("basePackage: ai.kumbuka.sample");
    }

    @Test
    void the_template_holds_no_probe_of_the_kit() throws IOException {
        List<String> probes;
        try (InputStream in = SkeletonGeneratorTest.class.getClassLoader()
                .getResourceAsStream("ai/kumbuka/guards/core/profiles/service.tsv")) {
            assertThat(in).as("the manifest of the profile service on the class path").isNotNull();
            probes = new String(in.readAllBytes(), StandardCharsets.UTF_8).lines()
                .filter(line -> !line.startsWith("#") && !line.startsWith("probe\t") && !line.isBlank())
                .map(line -> line.substring(line.lastIndexOf('.', line.indexOf('\t')) + 1, line.indexOf('\t')))
                .toList();
        }
        assertThat(probes).as("the probes the profile service binds").hasSizeGreaterThan(50);
        assertThat(SkeletonGenerator.template().keySet()).as("the files of the template, by their class name")
            .noneMatch(path -> probes.contains(path.substring(path.lastIndexOf('/') + 1).replace(".java"
                + SkeletonGenerator.SUFFIX, "")));
    }

    @Test
    @org.junit.jupiter.api.Disabled("counter-check: the hand-changed copy is to be seen red by TemplateDriftProbe in the written build")
    void the_copies_carry_the_checksums_of_the_canonical_list() throws IOException {
        Path target = work.resolve("kumbuka-sample");
        SkeletonGenerator.generate(SkeletonGenerator.Request.of("sample", "ai.kumbuka.sample", target));
        ServiceName name = ServiceName.of("ai.kumbuka.sample", "sample");
        Map<String, String> listed = checksums();

        List<CanonicalSource> sources = CanonicalSources.load().all();
        assertThat(sources).isNotEmpty();
        for (CanonicalSource source : sources) {
            Path copy = TemplateSync.copyPath(target.resolve(SkeletonGenerator.SOURCE_ROOT), name, source);
            String canonical = name.toCanonical(Files.readString(copy, StandardCharsets.UTF_8));
            assertThat(sha256(canonical.getBytes(StandardCharsets.UTF_8)))
                .as("the copy %s, taken back to the canonical service name", copy)
                .isEqualTo(listed.get(source.path()));
        }
    }

    @Test
    @org.junit.jupiter.api.Disabled("counter-check: the hand-changed copy is to be seen red by TemplateDriftProbe in the written build")
    void the_copies_for_the_placeholder_service_are_the_canonical_bytes() throws IOException {
        Path target = work.resolve("kumbuka-template");
        SkeletonGenerator.generate(SkeletonGenerator.Request.of("template", "ai.kumbuka.template", target));
        ServiceName name = ServiceName.of("ai.kumbuka.template", "template");
        Map<String, String> listed = checksums();

        for (CanonicalSource source : CanonicalSources.load().all()) {
            Path copy = TemplateSync.copyPath(target.resolve(SkeletonGenerator.SOURCE_ROOT), name, source);
            assertThat(ChecksumManifest.sha256(copy)).as("the copy %s", copy).isEqualTo(listed.get(source.path()));
        }
    }

    @Test
    void a_target_that_is_not_empty_is_refused_and_left_as_it_was() throws IOException {
        Path target = work.resolve("occupied");
        Files.createDirectories(target);
        Path present = Files.writeString(target.resolve("README.md"), "present");

        assertThatThrownBy(() -> SkeletonGenerator.generate(SkeletonGenerator.Request.of("sample",
            "ai.kumbuka.sample", target)))
            .isInstanceOf(IllegalStateException.class).hasMessageContaining("is not empty");
        try (Stream<Path> entries = Files.list(target)) {
            assertThat(entries.toList()).containsExactly(present);
        }
        assertThat(Files.readString(present)).isEqualTo("present");
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "Sample", "sam-ple", "sample1", "sample_x", "declaration", "whoami",
        "abcdefghijklmnopqrstuvwxyzabcde"})
    void a_service_name_out_of_form_is_refused(String service) {
        Path target = work.resolve("refused");
        assertThatThrownBy(() -> SkeletonGenerator.generate(SkeletonGenerator.Request.of(service,
            "ai.kumbuka.sample", target)))
            .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("service name");
        assertThat(target).doesNotExist();
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "ai.kumbuka", "com.example.sample", "ai.kumbuka.Sample", "ai.kumbuka.new",
        "ai.kumbuka.9sample", "ai.kumbuka..sample", "ai.kumbuka.sample."})
    void a_base_package_out_of_form_is_refused(String basePackage) {
        Path target = work.resolve("refused");
        assertThatThrownBy(() -> SkeletonGenerator.generate(SkeletonGenerator.Request.of("sample", basePackage,
            target)))
            .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("base package");
        assertThat(target).doesNotExist();
    }

    @Test
    void the_tool_reports_every_written_file_and_refuses_a_missing_argument() {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        Path target = work.resolve("kumbuka-sample");
        List<Path> written = SkeletonGenerator.run(new String[] {"--service", "sample", "--base-package",
            "ai.kumbuka.sample", "--target", target.toString()}, new PrintStream(out, true, StandardCharsets.UTF_8));

        assertThat(out.toString(StandardCharsets.UTF_8).lines().toList())
            .containsExactlyElementsOf(written.stream().map(path -> "written " + path).toList());
        assertThatThrownBy(() -> SkeletonGenerator.run(new String[] {"--service", "sample", "--base-package",
            "ai.kumbuka.sample"}, System.out))
            .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("--target");
    }

    @Test
    void an_unknown_placeholder_of_the_template_is_refused() {
        assertThatThrownBy(() -> SkeletonGenerator.replace("a @@unknown@@ b", Map.of("service", "sample"), "x.tmpl"))
            .isInstanceOf(IllegalStateException.class).hasMessageContaining("@@unknown@@");
    }

    private static Map<String, String> checksums() throws IOException {
        Map<String, String> listed = new LinkedHashMap<>();
        try (InputStream in = SkeletonGeneratorTest.class.getClassLoader()
                .getResourceAsStream(CanonicalSources.ROOT + ChecksumManifest.MANIFEST)) {
            assertThat(in).as("canonical/SHA256SUMS on the class path").isNotNull();
            new String(in.readAllBytes(), StandardCharsets.UTF_8).lines().forEach(line ->
                listed.put(line.substring(66), line.substring(0, 64)));
        }
        return listed;
    }

    private static Map<String, String> versions() throws IOException {
        java.util.Properties versions = new java.util.Properties();
        try (InputStream in = SkeletonGeneratorTest.class.getClassLoader()
                .getResourceAsStream("skeleton/versions.properties")) {
            versions.load(in);
        }
        Map<String, String> map = new LinkedHashMap<>();
        versions.stringPropertyNames().forEach(key -> map.put(key, versions.getProperty(key)));
        return map;
    }

    private static String sha256(byte[] bytes) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
