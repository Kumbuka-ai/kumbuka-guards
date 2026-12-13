/*
 * Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
 * SPDX-License-Identifier: AGPL-3.0-only
 * This file is part of Kumbuka and is licensed under the GNU Affero
 * General Public License v3.0 only. See the LICENSE file in the
 * repository root for the full licence text.
 */
package ai.kumbuka.guards.skeletonproof;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.TreeMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Reads what the build of the generated service wrote, after it ran: that it
 * succeeded, that every probe the manifest of the profile {@code service} binds
 * ran green against it in the execution a service runs it in, and, where
 * Docker was reachable, that its board entry names no failing probe and skips
 * none but the conditional probe whose condition the skeleton does not have.
 */
class GeneratedSkeletonTest {

    /** The conditional probe of the profile service whose condition the skeleton does not have. */
    static final String CONDITIONAL = "VerbSurfaceConformanceProbe";

    private static final Pattern COUNTS = Pattern.compile(
        "<testsuite[^>]*?tests=\"(\\d+)\"[^>]*?errors=\"(\\d+)\"[^>]*?skipped=\"(\\d+)\"[^>]*?failures=\"(\\d+)\"");

    private final Path root = Path.of(System.getProperty("kumbuka.guards.skeleton.proof", "target/it"));
    private final Path backend = root.resolve(ProofSetup.SERVICE).resolve("backend");

    @Test
    void the_generated_build_succeeded() throws IOException {
        String log = Files.readString(backend.resolve("build.log"), StandardCharsets.UTF_8);
        assertThat(log).as("the log of the generated build").contains("BUILD SUCCESS");
    }

    @Test
    void every_static_probe_of_the_profile_ran_green_against_the_generated_tree() throws IOException {
        Map<String, int[]> reports = reports(backend.resolve("target/surefire-reports"));
        reports.putAll(reports(backend.resolve("target/surefire-reports-packaged")));
        for (String probe : bound()) {
            String family = probe.substring(0, probe.indexOf('.'));
            if (family.equals("wire") || family.equals("isolation") || (family.equals("declaration") && !docker())) {
                continue;
            }
            String name = "ai.kumbuka.guards.statics." + probe;
            assertThat(reports).as("the report of %s in the generated build", probe).containsKey(name);
            int[] counts = reports.get(name);
            assertThat(counts[1] + counts[3]).as("errors and failures of %s", probe).isZero();
            if (probe.endsWith("." + CONDITIONAL)) {
                assertThat(counts[2]).as("%s, whose condition the skeleton does not have", probe).isEqualTo(counts[0]);
            } else {
                assertThat(counts[0]).as("tests of %s", probe).isPositive();
                assertThat(counts[2]).as("skipped tests of %s", probe).isZero();
            }
        }
    }

    @Test
    void every_black_box_probe_ran_green_against_the_image_of_the_generated_tree() throws IOException {
        Assumptions.assumeTrue(docker(), "no Docker was reachable, so the generated build ran with -DskipITs: "
            + "the black-box probes, the probes of the declaration and the board entry were not run");
        Map<String, int[]> reports = reports(backend.resolve("target/failsafe-reports"));
        for (String probe : bound()) {
            if (!probe.startsWith("wire.") && !probe.startsWith("isolation.")) {
                continue;
            }
            String name = "ai.kumbuka.guards.probes." + probe;
            assertThat(reports).as("the report of %s in the generated build", probe).containsKey(name);
            int[] counts = reports.get(name);
            assertThat(counts[0]).as("tests of %s", probe).isPositive();
            assertThat(counts[1] + counts[3]).as("errors and failures of %s", probe).isZero();
            assertThat(counts[2]).as("skipped tests of %s", probe).isZero();
        }
    }

    @Test
    void the_board_entry_names_no_failing_probe_and_skips_only_the_unmet_condition() throws IOException {
        Assumptions.assumeTrue(docker(), "no Docker was reachable, so the generated build wrote no board entry");
        Path written = backend.resolve("target/kumbuka-guards/board-entry.json");
        System.out.println("the board entry of the generated service, " + written + ":");
        System.out.println(Files.readString(written, StandardCharsets.UTF_8));
        JsonNode entry = new ObjectMapper().readTree(written.toFile());
        assertThat(entry.path("repository").asText()).isEqualTo("Kumbuka-ai/kumbuka-" + ProofSetup.SERVICE);
        assertThat(entry.path("profile").asText()).isEqualTo("service");
        assertThat(entry.path("failingProbes")).as("the failing probes of the board entry").isEmpty();
        List<String> skipped = new ArrayList<>();
        List<String> reasons = new ArrayList<>();
        entry.path("skippedProbes").forEach(node -> {
            skipped.add(node.path("probe").asText());
            reasons.add(node.path("reason").asText());
        });
        assertThat(skipped).as("the skipped probes of the board entry").containsExactly(CONDITIONAL);
        assertThat(reasons).as("the reason %s is skipped, as its report gives it", CONDITIONAL).singleElement()
            .asString().contains("administration surface");
    }

    private boolean docker() throws IOException {
        Properties mode = new Properties();
        try (InputStream in = Files.newInputStream(root.resolve("mode.properties"))) {
            mode.load(in);
        }
        return Boolean.parseBoolean(mode.getProperty("docker"));
    }

    /** The probes the manifest of the profile service binds, as {@code family.Name}. */
    private static List<String> bound() throws IOException {
        try (InputStream in = GeneratedSkeletonTest.class.getClassLoader()
                .getResourceAsStream("ai/kumbuka/guards/core/profiles/service.tsv")) {
            assertThat(in).as("the manifest of the profile service").isNotNull();
            List<String> probes = new String(in.readAllBytes(), StandardCharsets.UTF_8).lines()
                .filter(line -> !line.isBlank() && !line.startsWith("#") && !line.startsWith("probe\t"))
                .map(line -> line.substring(0, line.indexOf('\t')))
                .toList();
            assertThat(probes).hasSizeGreaterThan(50);
            return probes;
        }
    }

    /** Per test class, its counts: tests, errors, skipped, failures. */
    private static Map<String, int[]> reports(Path directory) throws IOException {
        Map<String, int[]> reports = new TreeMap<>();
        if (!Files.isDirectory(directory)) {
            return reports;
        }
        try (Stream<Path> files = Files.list(directory)) {
            for (Path file : files.filter(f -> f.getFileName().toString().startsWith("TEST-")).toList()) {
                String name = file.getFileName().toString();
                Matcher counts = COUNTS.matcher(Files.readString(file, StandardCharsets.UTF_8));
                if (counts.find()) {
                    reports.put(name.substring("TEST-".length(), name.length() - ".xml".length()), new int[] {
                        Integer.parseInt(counts.group(1)), Integer.parseInt(counts.group(2)),
                        Integer.parseInt(counts.group(3)), Integer.parseInt(counts.group(4))});
                }
            }
        }
        return reports;
    }
}
