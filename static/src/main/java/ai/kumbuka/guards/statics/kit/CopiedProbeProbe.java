/*
 * Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
 * SPDX-License-Identifier: AGPL-3.0-only
 * This file is part of Kumbuka and is licensed under the GNU Affero
 * General Public License v3.0 only. See the LICENSE file in the
 * repository root for the full licence text.
 */
package ai.kumbuka.guards.statics.kit;

import ai.kumbuka.guards.core.GuardProfile;
import ai.kumbuka.guards.core.GuardProfileExtension;
import ai.kumbuka.guards.statics.Findings;
import ai.kumbuka.guards.statics.ProbeSettings;
import ai.kumbuka.guards.statics.SourceTree;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

/**
 * No class of the service's test tree is a copy of a probe of the kit
 * (ADR-0027 C11).
 *
 * <p>Read: every Java source of the test tree, {@code settings.SourceTree.testJava},
 * the whole tree and not only the base package, because a copy can stand
 * anywhere a test runs from. A class is reported, by its fully qualified name,
 * where
 *
 * <ol>
 *   <li>it declares a type -- top level or nested -- under the simple name of a
 *       probe of the kit, or of a guard of the services a probe replaces, as
 *       the list {@code probe-names.tsv} carries them ({@link ProbeNames}: the
 *       probes and the column Origin of CATALOGUE.md);</li>
 *   <li>its body is a copy of a probe of the kit under any name: after the
 *       normalisation of {@link ProbeBodies}, at least {@link #MINIMUM_SHARED}
 *       runs of ten tokens are shared with one probe, and they are at least
 *       {@link #OVERLAP} of the class's runs or of the probe's. A copy taken as
 *       it stands shares all its runs; a copy cut down, renamed and with its
 *       messages rewritten still shares the runs of the code it kept. The
 *       measurement over the test trees of memory, worklist and dispatch on
 *       2026-12-12 set the bounds: their tests under no name of the list share
 *       at most 0.11 of either side with any probe (a long test of dispatch
 *       shares 122 runs with a long probe, a twelfth of each), the guards the
 *       kit replaced between 0.29 and 0.57, up to 566 runs. The share
 *       separates the two; the count keeps a class of a few lines from
 *       counting as a copy for a handful of runs.</li>
 * </ol>
 *
 * <p>The sources of the probes are read from the artefacts of the kit on the
 * class path, which carry them under {@code META-INF/kumbuka-guards/probe-sources/}:
 * those of {@code kumbuka-guards-static} always, those of
 * {@code kumbuka-guards-probes} where the profile artefact brings it. A probe
 * whose artefact is present and whose source is not fails the probe loud,
 * because a check over a missing source finds nothing.
 *
 * <p>A class the kit does not know -- a test of the service's own, in whatever
 * package -- is no finding. Departures are declared per class, by its fully
 * qualified name, with the reason (C11: "where a service departs from a probe,
 * the departure is declared in the service's profile with its written
 * reason"). Settings: none of its own.
 */
@ExtendWith(GuardProfileExtension.class)
public final class CopiedProbeProbe {

    /** Where the artefacts of the kit carry the sources of their probes. */
    public static final String SOURCES = "META-INF/kumbuka-guards/probe-sources/";

    /** The fewest runs a class shares with a probe to be its copy. */
    public static final int MINIMUM_SHARED = 40;

    /** The least share of the class's runs, or of the probe's, that the shared runs make up. */
    public static final double OVERLAP = 0.95;

    @Test
    void the_test_tree_carries_no_copy_of_a_probe_of_the_kit(GuardProfile profile) {
        ProbeSettings.of(profile, CopiedProbeProbe.class.getSimpleName());
        List<ProbeNames.Entry> names = ProbeNames.load();
        Map<String, Set<String>> bodies = bodies(names);
        Map<String, Integer> index = new HashMap<>();
        Map<String, List<String>> owners = new HashMap<>();
        bodies.forEach((probe, runs) -> runs.forEach(run -> owners.computeIfAbsent(run, r -> new ArrayList<>())
            .add(probe)));
        bodies.forEach((probe, runs) -> index.put(probe, runs.size()));
        Findings findings = Findings.of(profile, CopiedProbeProbe.class, "ADR-0027 C11");
        Path root = SourceTree.of(profile).testJava();
        for (Path file : SourceTree.javaFiles(root)) {
            String target = SourceTree.fqcn(root, file);
            String source = SourceTree.text(file);
            for (String declared : ProbeBodies.declaredTypes(source)) {
                for (ProbeNames.Entry entry : names) {
                    if (entry.name().equals(declared)) {
                        findings.add(target, entry.kind() == ProbeNames.Kind.PROBE
                            ? "declares " + declared + ", the name of the kit's probe " + entry.probe()
                            : "declares " + declared + ", the name of a guard the kit's probe " + entry.probe()
                                + " replaces");
                    }
                }
            }
            Set<String> runs = ProbeBodies.runs(source);
            Map<String, Integer> shared = new TreeMap<>();
            for (String run : runs) {
                for (String probe : owners.getOrDefault(run, List.of())) {
                    shared.merge(probe, 1, Integer::sum);
                }
            }
            shared.forEach((probe, count) -> {
                if (count >= MINIMUM_SHARED
                        && (count >= OVERLAP * runs.size() || count >= OVERLAP * index.get(probe))) {
                    findings.add(target, "its body shares " + count + " of its " + runs.size() + " runs of "
                        + ProbeBodies.RUN + " tokens with the kit's probe " + probe + " (" + count + " of that probe's "
                        + index.get(probe) + ")");
                }
            });
        }
        findings.assertNone("no class of the test tree copies a probe of the kit",
            "Delete the copy and let the kit's probe run against the service (README.md, \"Running the probes\"); "
                + "a test the service keeps for its own behaviour takes a name and a body of its own.");
    }

    /** The runs of every probe whose artefact is on the class path, by the probe's catalogue name. */
    static Map<String, Set<String>> bodies(List<ProbeNames.Entry> names) {
        ClassLoader loader = CopiedProbeProbe.class.getClassLoader();
        List<ProbeNames.Entry> probes = names.stream().filter(e -> e.kind() == ProbeNames.Kind.PROBE).toList();
        Set<String> present = new HashSet<>(Set.of("statics"));
        probes.stream().filter(e -> loader.getResource(e.probeClass().replace('.', '/') + ".class") != null)
            .forEach(e -> present.add(artefact(e)));
        Map<String, Set<String>> bodies = new LinkedHashMap<>();
        List<String> missing = new ArrayList<>();
        for (ProbeNames.Entry entry : probes) {
            try (InputStream in = loader.getResourceAsStream(path(entry))) {
                if (in == null) {
                    if (present.contains(artefact(entry))) {
                        missing.add(path(entry));
                    }
                    continue;
                }
                bodies.put(entry.probe(), ProbeBodies.runs(new String(in.readAllBytes(), StandardCharsets.UTF_8)));
            } catch (IOException e) {
                throw new UncheckedIOException(e);
            }
        }
        if (!missing.isEmpty()) {
            throw new IllegalStateException("the sources of these probes of the kit are not on the class path, though "
                + "their artefact is: " + missing + "; a copy check over a missing source finds nothing");
        }
        return bodies;
    }

    /** The artefact a probe ships in: {@code statics} (kumbuka-guards-static) or {@code probes}. */
    private static String artefact(ProbeNames.Entry entry) {
        return entry.probeClass().startsWith("ai.kumbuka.guards.probes.") ? "probes" : "statics";
    }

    private static String path(ProbeNames.Entry entry) {
        return SOURCES + entry.probeClass().replace('.', '/') + ".java";
    }
}
