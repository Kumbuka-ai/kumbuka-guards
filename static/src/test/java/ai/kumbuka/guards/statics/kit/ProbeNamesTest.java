/*
 * Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
 * SPDX-License-Identifier: AGPL-3.0-only
 * This file is part of Kumbuka and is licensed under the GNU Affero
 * General Public License v3.0 only. See the LICENSE file in the
 * repository root for the full licence text.
 */
package ai.kumbuka.guards.statics.kit;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * The list of names the copy check reads is the catalogue's: every probe of
 * every probe table of CATALOGUE.md and every guard its column Origin names,
 * no more and no fewer; and every probe the kit builds is in it.
 */
class ProbeNamesTest {

    private static final Path CATALOGUE = Path.of("../CATALOGUE.md");
    private static final Pattern PROBE = Pattern.compile("`([a-z]+\\.[A-Za-z0-9]+Probe)`");
    private static final Pattern NAMED = Pattern.compile("`([^`]+)`");
    private static final Pattern GUARD = Pattern.compile("[A-Z][A-Za-z0-9]*(Test|IT)");

    @Test
    void the_list_is_the_catalogue_in_both_directions() throws IOException {
        List<ProbeNames.Entry> read = fromCatalogue(Files.readString(CATALOGUE));

        assertThat(ProbeNames.load()).containsExactlyInAnyOrderElementsOf(read);
    }

    @Test
    void every_probe_the_kit_builds_is_in_the_list_and_every_probe_of_the_list_is_built() throws IOException {
        List<String> built = new ArrayList<>();
        built.addAll(probes(Path.of("src/main/java/ai/kumbuka/guards/statics")));
        built.addAll(probes(Path.of("../probes/src/main/java/ai/kumbuka/guards/probes")));

        assertThat(ProbeNames.load().stream().filter(e -> e.kind() == ProbeNames.Kind.PROBE)
                .map(ProbeNames.Entry::probe))
            .containsExactlyInAnyOrderElementsOf(built);
    }

    @Test
    void the_derivation_reports_a_name_on_either_side_alone() {
        String catalogue = """
            | Probe | What it checks | Origin |
            |---|---|---|
            | `time.ClockUsageProbe` | the clock | `ClockUsageTest` m, `tenancy/ClockIT` d, `contract/schema.json` |

            """;
        List<ProbeNames.Entry> derived = fromCatalogue(catalogue);

        assertThat(derived).containsExactly(
            new ProbeNames.Entry("ClockUsageProbe", ProbeNames.Kind.PROBE, "time.ClockUsageProbe"),
            new ProbeNames.Entry("ClockUsageTest", ProbeNames.Kind.PREDECESSOR, "time.ClockUsageProbe"),
            new ProbeNames.Entry("ClockIT", ProbeNames.Kind.PREDECESSOR, "time.ClockUsageProbe"));
        assertThat(ProbeNames.parse("name\tkind\tprobe\nClockUsageProbe\tprobe\ttime.ClockUsageProbe\n"))
            .as("RED STATE, observed: a list without a predecessor the catalogue names differs from it")
            .isNotEqualTo(derived);
        assertThatThrownBy(() -> ProbeNames.parse("name\tkind\tprobe\nClockUsageTest\tguard\ttime.ClockUsageProbe\n"))
            .hasMessageContaining("'guard' is no kind");
    }

    /** Every probe table of the catalogue: its probes, and the guards its column Origin names. */
    static List<ProbeNames.Entry> fromCatalogue(String text) {
        List<ProbeNames.Entry> entries = new ArrayList<>();
        List<String> lines = Arrays.asList(text.split("\n"));
        for (int i = 0; i < lines.size(); i++) {
            if (!lines.get(i).startsWith("| Probe |")) {
                continue;
            }
            List<String> header = cells(lines.get(i));
            int origin = header.indexOf("Origin");
            assertThat(origin).as("the probe table at line %d has a column Origin", i + 1).isNotNegative();
            for (i += 2; i < lines.size() && lines.get(i).startsWith("| `"); i++) {
                List<String> cells = cells(lines.get(i));
                assertThat(cells).as("line %d has the columns of its header", i + 1).hasSameSizeAs(header);
                Matcher probe = PROBE.matcher(cells.get(0));
                assertThat(probe.matches()).as("line %d names a probe", i + 1).isTrue();
                String name = probe.group(1);
                add(entries, new ProbeNames.Entry(name.substring(name.indexOf('.') + 1), ProbeNames.Kind.PROBE, name));
                Matcher named = NAMED.matcher(cells.get(origin));
                while (named.find()) {
                    String[] parts = named.group(1).split("/");
                    String last = parts[parts.length - 1];
                    if (GUARD.matcher(last).matches()) {
                        add(entries, new ProbeNames.Entry(last, ProbeNames.Kind.PREDECESSOR, name));
                    }
                }
            }
        }
        return entries;
    }

    private static void add(List<ProbeNames.Entry> entries, ProbeNames.Entry entry) {
        if (!entries.contains(entry)) {
            entries.add(entry);
        }
    }

    private static List<String> cells(String line) {
        String inner = line.strip();
        inner = inner.substring(1, inner.length() - 1);
        return Arrays.stream(inner.split("\\|", -1)).map(String::strip).toList();
    }

    private static List<String> probes(Path root) throws IOException {
        try (Stream<Path> files = Files.walk(root)) {
            return files.filter(f -> f.getFileName().toString().endsWith("Probe.java"))
                .map(f -> root.relativize(f).toString().replace('\\', '/'))
                .map(f -> f.substring(0, f.length() - ".java".length()).replace('/', '.'))
                .toList();
        }
    }
}
