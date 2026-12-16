/*
 * Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
 * SPDX-License-Identifier: AGPL-3.0-only
 * This file is part of Kumbuka and is licensed under the GNU Affero
 * General Public License v3.0 only. See the LICENSE file in the
 * repository root for the full licence text.
 */
package ai.kumbuka.guards.fixtures.copiedprobe;

import ai.kumbuka.guards.core.GuardProfileException;
import ai.kumbuka.guards.harness.ProbeOutcome;
import ai.kumbuka.guards.harness.ProbeRunner;
import ai.kumbuka.guards.statics.kit.CopiedProbeProbe;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * The red proof of {@link CopiedProbeProbe}: red against a guard under the
 * name of a guard the kit replaces, a nested class under the name of a probe,
 * a probe copied as it stands under a name of the service's own, and a probe
 * copied, cut down and with its messages rewritten under such a name; a
 * departure declared without its reason refuses the profile; green against a
 * test of the service's own in the same package, and with the copies by name
 * declared with their reasons.
 */
class CopiedProbeRedProofTest {

    private static final String PROFILES = "ai/kumbuka/guards/fixtures/copiedprobe/";
    private static final String PACKAGE = "ai.kumbuka.guards.fixtures.copiedprobe.architecture";
    private static final String COPIED = "ai/kumbuka/guards/statics/layers/LockedReadRefreshProbe.java";

    @Test
    void the_probe_is_green_beside_a_test_of_the_services_own() {
        ProbeOutcome outcome = ProbeRunner.run(CopiedProbeProbe.class, PROFILES + "good.yaml");

        assertThat(outcome.messages()).isEmpty();
        assertThat(outcome.verdict()).isEqualTo(ProbeOutcome.Verdict.PASSED);
        assertThat(outcome.testsRun()).isEqualTo(1);
    }

    @Test
    void the_probe_is_red_against_copies_by_name() {
        ProbeOutcome outcome = ProbeRunner.run(CopiedProbeProbe.class, PROFILES + "name.yaml");

        assertThat(outcome.verdict()).isEqualTo(ProbeOutcome.Verdict.FAILED);
        assertThat(outcome.messages()).singleElement().asString()
            .contains("CopiedProbeProbe (kit/no-copied-probe) against fixture: no class of the test tree copies a probe of "
                + "the kit")
            .contains("  - " + PACKAGE + ".TenancyTemplateDriftTest: declares TenancyTemplateDriftTest, the name of a "
                + "guard the kit's probe templates.TemplateDriftProbe replaces")
            .contains("  - " + PACKAGE + ".NoteGuards: declares ClockUsageProbe, the name of the kit's probe "
                + "time.ClockUsageProbe")
            .doesNotContain("NoteRuleTest");
    }

    @Test
    void the_probe_is_green_against_copies_by_name_declared_with_their_reasons() {
        ProbeOutcome outcome = ProbeRunner.run(CopiedProbeProbe.class, PROFILES + "name-declared.yaml");

        assertThat(outcome.messages()).isEmpty();
        assertThat(outcome.verdict()).isEqualTo(ProbeOutcome.Verdict.PASSED);
    }

    @Test
    void a_departure_declared_without_its_reason_is_refused() {
        assertThatThrownBy(() -> ProbeRunner.run(CopiedProbeProbe.class, PROFILES + "name-unreasoned.yaml"))
            .isInstanceOf(GuardProfileException.class)
            .hasMessageContaining("exceptions[0].reason: the exception from CopiedProbeProbe for " + PACKAGE
                + ".TenancyTemplateDriftTest has no reason; a departure is declared with its written reason");
    }

    @Test
    void the_probe_is_red_against_a_probe_copied_as_it_stands_under_a_name_of_the_services_own() throws IOException {
        String source = kitSource();
        write("untouched", "RowLockRuleTest", rename(source, "RowLockRuleTest"));

        ProbeOutcome outcome = ProbeRunner.run(CopiedProbeProbe.class, PROFILES + "body-untouched.yaml");

        assertThat(outcome.verdict()).isEqualTo(ProbeOutcome.Verdict.FAILED);
        assertThat(outcome.messages()).singleElement().asString()
            .containsPattern("  - " + PACKAGE.replace(".", "\\.") + "\\.RowLockRuleTest: its body shares (\\d+) of its "
                + "\\1 runs of 10 tokens with the kit's probe layers\\.LockedReadRefreshProbe \\(\\1 of that probe's "
                + "\\1\\)")
            .doesNotContain("declares");
    }

    @Test
    void the_probe_is_red_against_a_probe_copied_cut_down_and_rewritten_under_a_name_of_the_services_own()
            throws IOException {
        String adapted = rename(kitSource(), "RowLockRuleTest")
            .replaceAll("\"(?:\\\\.|[^\"\\\\\\n])*\"", "\"the service's own wording\"")
            .replace("Findings findings", "Findings found")
            .replace("findings.", "found.");
        List<String> lines = Arrays.asList(adapted.split("\n", -1));
        String cut = String.join("\n", lines.subList(0, lines.size() * 2 / 3)) + "\n}\n";
        write("body", "RowLockRuleTest", cut);

        ProbeOutcome outcome = ProbeRunner.run(CopiedProbeProbe.class, PROFILES + "body.yaml");

        assertThat(outcome.verdict()).isEqualTo(ProbeOutcome.Verdict.FAILED);
        assertThat(outcome.messages()).singleElement().asString()
            .contains("  - " + PACKAGE + ".RowLockRuleTest: its body shares ")
            .contains("with the kit's probe layers.LockedReadRefreshProbe")
            .doesNotContain("declares");
    }

    /** The kit's source of the probe the copies are taken from, as the artefact carries it. */
    private static String kitSource() throws IOException {
        try (InputStream in = CopiedProbeProbe.class.getClassLoader()
                .getResourceAsStream(CopiedProbeProbe.SOURCES + COPIED)) {
            assertThat(in).as("the artefact carries the source of the probe it is copied from").isNotNull();
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }
    }

    /** The source in the fixture's package, under the class name {@code name}. */
    private static String rename(String source, String name) {
        return source.replace("package ai.kumbuka.guards.statics.layers;", "package " + PACKAGE + ";")
            .replace("LockedReadRefreshProbe", name);
    }

    private static void write(String tree, String name, String source) throws IOException {
        Path root = Path.of("target", "copiedprobe", tree);
        if (Files.exists(root)) {
            try (Stream<Path> files = Files.walk(root)) {
                for (Path file : files.sorted(Comparator.reverseOrder()).toList()) {
                    Files.delete(file);
                }
            }
        }
        Path file = root.resolve(PACKAGE.replace('.', '/')).resolve(name + ".java");
        Files.createDirectories(file.getParent());
        Files.writeString(file, source, StandardCharsets.UTF_8);
    }
}
