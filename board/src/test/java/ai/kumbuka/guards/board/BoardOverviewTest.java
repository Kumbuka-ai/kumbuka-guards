/*
 * Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
 * SPDX-License-Identifier: AGPL-3.0-only
 * This file is part of Kumbuka and is licensed under the GNU Affero
 * General Public License v3.0 only. See the LICENSE file in the
 * repository root for the full licence text.
 */
package ai.kumbuka.guards.board;

import ai.kumbuka.guards.core.ProfileKind;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * The overview of many entries: per repository its kit version, how far it is
 * behind the newest version among the entries, its profile, and the probes
 * that do not pass, in Markdown and in JSON.
 */
class BoardOverviewTest {

    private static final BoardEntry MEMORY = new BoardEntry("Kumbuka-ai/kumbuka-memory", "0.1.0", ProfileKind.SERVICE,
        List.of("ClockUsageProbe", "SharedCodeTableProbe"), List.of());
    private static final BoardEntry WORKLIST = new BoardEntry("Kumbuka-ai/kumbuka-worklist", "0.2.0",
        ProfileKind.SERVICE, List.of(), List.of(new BoardEntry.SkippedProbe("IdempotencyProbe", "no remove")));
    private static final BoardEntry PLATFORM = new BoardEntry("Kumbuka-ai/platform", "0.1.1", ProfileKind.ROUTER,
        List.of("LogFacadeAccessProbe"), List.of());

    @TempDir
    Path work;

    @Test
    void each_repository_with_its_version_its_distance_its_profile_and_its_failing_probes() {
        BoardOverview.Overview overview = BoardOverview.overview(List.of(PLATFORM, WORKLIST, MEMORY));

        assertThat(overview.newestKitVersion()).isEqualTo("0.2.0");
        assertThat(overview.repositories()).extracting(BoardOverview.Row::repository)
            .containsExactly("Kumbuka-ai/kumbuka-memory", "Kumbuka-ai/kumbuka-worklist", "Kumbuka-ai/platform");
        assertThat(overview.repositories()).extracting(BoardOverview.Row::versionsBehind).containsExactly(2, 0, 1);
        assertThat(overview.repositories().get(0).failingCount()).isEqualTo(2);
        assertThat(overview.repositories().get(2).profile()).isEqualTo("router");

        String markdown = BoardOverview.markdown(overview);
        assertThat(markdown)
            .contains("The newest kit version among the entries is `0.2.0`.")
            .contains("| Kumbuka-ai/kumbuka-memory | `0.1.0` | 2 | service | 2 | `ClockUsageProbe`, "
                + "`SharedCodeTableProbe` | 0 |")
            .contains("| Kumbuka-ai/platform | `0.1.1` | 1 | router | 1 | `LogFacadeAccessProbe` | 0 |")
            .contains("| Kumbuka-ai/kumbuka-worklist | `IdempotencyProbe` | no remove |");
    }

    @Test
    void the_tool_reads_entries_from_files_and_directories_and_writes_both_forms() throws IOException {
        Path entries = Files.createDirectories(work.resolve("entries"));
        BoardReport.write(MEMORY, entries.resolve("memory.json"));
        BoardReport.write(WORKLIST, entries.resolve("worklist.json"));
        Files.writeString(entries.resolve("README.txt"), "not an entry");
        Path platform = work.resolve("platform-board-entry.json");
        BoardReport.write(PLATFORM, platform);

        BoardOverview.main(new String[] {"--out", work.resolve("out").toString(), entries.toString(), platform.toString()});

        JsonNode json = new ObjectMapper().readTree(work.resolve("out/overview.json").toFile());
        assertThat(json.get("newestKitVersion").asText()).isEqualTo("0.2.0");
        assertThat(json.get("repositories")).hasSize(3);
        assertThat(json.get("repositories").get(0).get("failingProbes").get(1).asText()).isEqualTo("SharedCodeTableProbe");
        assertThat(Files.readString(work.resolve("out/overview.md"))).startsWith("# Conformance board\n");
    }

    @Test
    void two_entries_of_one_repository_and_no_entry_at_all_are_refused() {
        assertThatThrownBy(() -> BoardOverview.overview(List.of(MEMORY, MEMORY)))
            .hasMessageContaining("two entries of Kumbuka-ai/kumbuka-memory");
        assertThatThrownBy(() -> BoardOverview.overview(List.of())).hasMessageContaining("no board entry given");
        assertThatThrownBy(() -> BoardOverview.main(new String[] {"entries"}))
            .hasMessageContaining("BoardOverview --out <directory>");
    }

    @Test
    void kit_versions_are_ordered_as_numbers_with_a_qualifier_before_its_release() {
        assertThat(KitVersions.compare("0.10.0", "0.9.1")).isPositive();
        assertThat(KitVersions.compare("0.1.0-SNAPSHOT", "0.1.0")).isNegative();
        assertThat(KitVersions.compare("0.1", "0.1.0")).isZero();
        assertThatThrownBy(() -> KitVersions.compare("latest", "0.1.0")).hasMessageContaining("'latest' is no kit version");
    }
}
