/*
 * Copyright (c) 2026-2027 JBAConsult - Architekturberatung Johannes Bayer-Albert
 * SPDX-License-Identifier: AGPL-3.0-only
 * This file is part of Kumbuka and is licensed under the GNU Affero
 * General Public License v3.0 only. See the LICENSE file in the
 * repository root for the full licence text.
 */
package ai.kumbuka.guards.fixtures.testscope;

import ai.kumbuka.guards.harness.ProbeOutcome;
import ai.kumbuka.guards.harness.ProbeRunner;
import ai.kumbuka.guards.statics.packaged.TestScopeProbe;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.stream.Stream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The red proof of {@link TestScopeProbe}: red against the kit in scope
 * {@code compile}, the kit without a scope, the kit in scope {@code compile} in the
 * parent's management, a library of the kit in the packaged program, a class
 * of the kit in an archive inside a packaged JAR, a missing program, and a
 * declared departure, which C9 does not admit; green against the kit in test
 * scope and a program of the module's own classes in the package
 * {@code ai.kumbuka.guards}, compiled and generated, in an archive whose name
 * begins like the kit's.
 */
class TestScopeRedProofTest {

    private static final String PROFILES = "ai/kumbuka/guards/fixtures/testscope/";
    private static final String KIT = """
                <dependency>
                    <groupId>ai.kumbuka</groupId>
                    <artifactId>kumbuka-guards-service</artifactId>
                    <version>${kumbuka-guards.version}</version>
                    %s
                </dependency>
        """;
    private static final String OWN = "ai/kumbuka/guards/fixtures/testscope/app/Note";

    @Test
    void the_probe_is_green_against_the_kit_in_test_scope_and_a_program_of_its_own() throws IOException {
        Path module = module("good", "<scope>${kit.scope}</scope>", "<scope>test</scope>");
        quarkusApp(module, Map.of());

        ProbeOutcome outcome = ProbeRunner.run(TestScopeProbe.class, PROFILES + "good.yaml");

        assertThat(outcome.messages()).isEmpty();
        assertThat(outcome.verdict()).isEqualTo(ProbeOutcome.Verdict.PASSED);
        assertThat(outcome.testsRun()).isEqualTo(2);
    }

    @Test
    void the_probe_is_red_against_the_kit_in_scope_compile() throws IOException {
        quarkusApp(module("compile", "<scope>compile</scope>", "<scope>test</scope>"), Map.of());

        ProbeOutcome outcome = ProbeRunner.run(TestScopeProbe.class, PROFILES + "compile.yaml");

        assertThat(outcome.verdict()).isEqualTo(ProbeOutcome.Verdict.FAILED);
        assertThat(outcome.messages()).singleElement().asString()
            .contains("TestScopeProbe (ADR-0027 C9) against fixture: every artefact of the kit is declared in test "
                + "scope")
            .contains("  - pom.xml ai.kumbuka:kumbuka-guards-service: is declared in scope compile, not test")
            .doesNotContain("../pom.xml");
    }

    @Test
    void the_probe_is_red_against_the_kit_without_a_scope() throws IOException {
        quarkusApp(module("noscope", "", "<scope>test</scope>"), Map.of());

        ProbeOutcome outcome = ProbeRunner.run(TestScopeProbe.class, PROFILES + "noscope.yaml");

        assertThat(outcome.verdict()).isEqualTo(ProbeOutcome.Verdict.FAILED);
        assertThat(outcome.messages()).singleElement().asString()
            .contains("  - pom.xml ai.kumbuka:kumbuka-guards-service: is declared without a scope, which is compile "
                + "scope or the scope a management entry gives it");
    }

    @Test
    void the_probe_is_red_against_the_kit_in_scope_compile_in_the_parents_management() throws IOException {
        quarkusApp(module("parent", "<scope>test</scope>", "<scope>compile</scope>"), Map.of());

        ProbeOutcome outcome = ProbeRunner.run(TestScopeProbe.class, PROFILES + "parent.yaml");

        assertThat(outcome.verdict()).isEqualTo(ProbeOutcome.Verdict.FAILED);
        assertThat(outcome.messages()).singleElement().asString()
            .contains("  - ../pom.xml ai.kumbuka:kumbuka-guards-service: is managed in scope compile, not test")
            .doesNotContain("  - pom.xml");
    }

    @Test
    void the_probe_is_green_against_a_management_entry_without_a_scope() throws IOException {
        quarkusApp(module("good", "<scope>test</scope>", ""), Map.of());

        ProbeOutcome outcome = ProbeRunner.run(TestScopeProbe.class, PROFILES + "good.yaml");

        assertThat(outcome.messages()).isEmpty();
        assertThat(outcome.verdict()).isEqualTo(ProbeOutcome.Verdict.PASSED);
    }

    @Test
    void the_probe_is_red_against_a_library_of_the_kit_in_the_packaged_program() throws IOException {
        Path module = module("library", "<scope>test</scope>", "<scope>test</scope>");
        quarkusApp(module, Map.of("lib/main/ai.kumbuka.kumbuka-guards-core-0.1.0.jar",
            jar(Map.of("ai/kumbuka/guards/core/GuardProfile.class", new byte[] {1}))));

        ProbeOutcome outcome = ProbeRunner.run(TestScopeProbe.class, PROFILES + "library.yaml");

        assertThat(outcome.verdict()).isEqualTo(ProbeOutcome.Verdict.FAILED);
        assertThat(outcome.messages()).singleElement().asString()
            .contains("the packaged program holds no class of the kit")
            .contains("  - target/quarkus-app!lib/main/ai.kumbuka.kumbuka-guards-core-0.1.0.jar: is an artefact of "
                + "the kit")
            .contains("  - target/quarkus-app!lib/main/ai.kumbuka.kumbuka-guards-core-0.1.0.jar!ai/kumbuka/guards/core/"
                + "GuardProfile.class: is the class ai.kumbuka.guards.core.GuardProfile of the kit")
            .doesNotContain("Note");
    }

    @Test
    void the_probe_is_red_against_a_class_of_the_kit_in_an_archive_inside_the_packaged_jar() throws IOException {
        Path module = module("nested", "<scope>test</scope>", "<scope>test</scope>");
        Map<String, byte[]> runner = new LinkedHashMap<>();
        runner.put("BOOT-INF/classes/" + OWN + ".class", new byte[] {1});
        runner.put("BOOT-INF/lib/support-1.0.jar", jar(Map.of("ai/kumbuka/guards/statics/Findings.class",
            new byte[] {1})));
        write(module.resolve("target/fixture-runner.jar"), jar(runner));

        ProbeOutcome outcome = ProbeRunner.run(TestScopeProbe.class, PROFILES + "nested.yaml");

        assertThat(outcome.verdict()).isEqualTo(ProbeOutcome.Verdict.FAILED);
        assertThat(outcome.messages()).singleElement().asString()
            .contains("  - target/fixture-runner.jar!BOOT-INF/lib/support-1.0.jar!ai/kumbuka/guards/statics/Findings.class: "
                + "is the class ai.kumbuka.guards.statics.Findings of the kit")
            .doesNotContain("Note")
            .doesNotContain("is an artefact of the kit");
    }

    @Test
    void the_probe_is_red_where_the_packaged_program_is_missing() throws IOException {
        module("missing", "<scope>test</scope>", "<scope>test</scope>");

        ProbeOutcome outcome = ProbeRunner.run(TestScopeProbe.class, PROFILES + "missing.yaml");

        assertThat(outcome.verdict()).isEqualTo(ProbeOutcome.Verdict.FAILED);
        assertThat(outcome.messages()).singleElement().asString()
            .contains("  - target/quarkus-app: does not exist; the probe runs after the build packaged the program");
    }

    @Test
    void the_probe_admits_no_declared_departure() throws IOException {
        quarkusApp(module("good-declared", "<scope>test</scope>", "<scope>test</scope>"), Map.of());

        ProbeOutcome outcome = ProbeRunner.run(TestScopeProbe.class, PROFILES + "good-declared.yaml");

        assertThat(outcome.verdict()).isEqualTo(ProbeOutcome.Verdict.FAILED);
        assertThat(outcome.messages()).hasSize(2).allSatisfy(message -> assertThat(message)
            .contains("TestScopeProbe admits no declared departure, because ADR-0027 C9 holds for every service alike"));
    }

    /**
     * A parent POM and its module under {@code target/testscope/<name>}, the
     * module declaring the kit with {@code moduleScope}, the parent managing
     * it with {@code parentScope}, and a main source of the module's own.
     */
    private static Path module(String name, String moduleScope, String parentScope) throws IOException {
        Path root = Path.of("target", "testscope", name);
        if (Files.exists(root)) {
            try (Stream<Path> files = Files.walk(root)) {
                for (Path file : files.sorted(Comparator.reverseOrder()).toList()) {
                    Files.delete(file);
                }
            }
        }
        Files.createDirectories(root);
        Files.writeString(root.resolve("pom.xml"), """
            <?xml version="1.0" encoding="UTF-8"?>
            <project xmlns="http://maven.apache.org/POM/4.0.0">
                <modelVersion>4.0.0</modelVersion>
                <groupId>ai.kumbuka.fixture</groupId>
                <artifactId>fixture-parent</artifactId>
                <version>1.0.0</version>
                <packaging>pom</packaging>
                <dependencyManagement>
                    <dependencies>
            """ + KIT.formatted(parentScope) + """
                    </dependencies>
                </dependencyManagement>
            </project>
            """, StandardCharsets.UTF_8);
        Path module = root.resolve("module");
        Files.createDirectories(module);
        Files.writeString(module.resolve("pom.xml"), """
            <?xml version="1.0" encoding="UTF-8"?>
            <project xmlns="http://maven.apache.org/POM/4.0.0">
                <modelVersion>4.0.0</modelVersion>
                <parent>
                    <groupId>ai.kumbuka.fixture</groupId>
                    <artifactId>fixture-parent</artifactId>
                    <version>1.0.0</version>
                </parent>
                <artifactId>fixture</artifactId>
                <properties>
                    <kit.scope>test</kit.scope>
                    <kumbuka-guards.version>0.1.0</kumbuka-guards.version>
                </properties>
                <dependencies>
                    <dependency>
                        <groupId>io.quarkus</groupId>
                        <artifactId>quarkus-core</artifactId>
                    </dependency>
            """ + KIT.formatted(moduleScope) + """
                </dependencies>
                <build>
                    <plugins>
                        <plugin>
                            <groupId>org.codehaus.mojo</groupId>
                            <artifactId>exec-maven-plugin</artifactId>
                            <dependencies>
                                <dependency>
                                    <groupId>ai.kumbuka</groupId>
                                    <artifactId>kumbuka-guards-templates</artifactId>
                                    <version>0.1.0</version>
                                </dependency>
                            </dependencies>
                        </plugin>
                    </plugins>
                </build>
            </project>
            """, StandardCharsets.UTF_8);
        write(module.resolve("src/main/java/" + OWN + ".java"),
            "package ai.kumbuka.guards.fixtures.testscope.app;\n\npublic final class Note {\n}\n"
                .getBytes(StandardCharsets.UTF_8));
        return module;
    }

    /** The program Quarkus packs, under {@code target/quarkus-app}, with the module's class and {@code more}. */
    private static void quarkusApp(Path module, Map<String, byte[]> more) throws IOException {
        Path app = module.resolve("target/quarkus-app");
        write(app.resolve("quarkus-run.jar"), jar(Map.of("META-INF/MANIFEST.MF", new byte[] {1})));
        write(app.resolve("app/kumbuka-guards-fixture-1.0.0.jar"), jar(Map.of(OWN + ".class", new byte[] {1},
            OWN + "$Title.class", new byte[] {1})));
        write(app.resolve("quarkus/generated-bytecode.jar"), jar(Map.of(OWN + "_Bean.class", new byte[] {1})));
        write(app.resolve("lib/main/io.quarkus.quarkus-core-3.33.5.1.jar"),
            jar(Map.of("io/quarkus/runtime/Quarkus.class", new byte[] {1})));
        for (Map.Entry<String, byte[]> entry : more.entrySet()) {
            write(app.resolve(entry.getKey()), entry.getValue());
        }
    }

    private static byte[] jar(Map<String, byte[]> entries) throws IOException {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (ZipOutputStream zip = new ZipOutputStream(bytes)) {
            for (Map.Entry<String, byte[]> entry : entries.entrySet()) {
                zip.putNextEntry(new ZipEntry(entry.getKey()));
                zip.write(entry.getValue());
                zip.closeEntry();
            }
        }
        return bytes.toByteArray();
    }

    private static void write(Path file, byte[] content) throws IOException {
        Files.createDirectories(file.getParent());
        try (OutputStream out = Files.newOutputStream(file)) {
            out.write(content);
        }
    }
}
