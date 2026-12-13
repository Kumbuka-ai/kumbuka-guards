/*
 * Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
 * SPDX-License-Identifier: AGPL-3.0-only
 * This file is part of Kumbuka and is licensed under the GNU Affero
 * General Public License v3.0 only. See the LICENSE file in the
 * repository root for the full licence text.
 */
package ai.kumbuka.guards.adoption;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.testcontainers.DockerClientFactory;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The proof of the board entry a service writes about itself: the exec
 * execution {@code kumbuka-guards-board} of this module's POM, configured as
 * README.md tells a service to configure it, wrote
 * {@code target/kumbuka-guards/board-entry.json} after the probes, from their
 * reports. It names this repository, the version of the kit the module pins,
 * the profile it declares, no probe that failed or did not run; and as
 * skipped the black-box probes exactly where no Docker is reachable, each
 * with the reason Testcontainers gave.
 *
 * <p>The expected probes are written here, in the lists of the two tests that
 * prove Surefire and Failsafe ran them, not read from the entry or from the
 * manifest the entry was written by.
 */
class BoardEntryOfThisModuleTest {

    @Test
    void the_build_wrote_its_board_entry_from_the_reports_of_its_probes() throws Exception {
        JsonNode entry = new ObjectMapper().readTree(Path.of("target", "kumbuka-guards", "board-entry.json").toFile());

        assertThat(entry.get("repository").asText()).isEqualTo("Kumbuka-ai/kumbuka-guards");
        assertThat(entry.get("kitVersion").asText()).as("the version of the kit the module pins")
            .isEqualTo(System.getProperty("kumbuka.guards.version"));
        assertThat(entry.get("profile").asText()).isEqualTo("service");
        assertThat(entry.get("failingProbes")).as("no bound probe failed or did not run").isEmpty();

        List<String> skipped = new ArrayList<>();
        entry.get("skippedProbes").forEach(probe -> {
            skipped.add(probe.get("probe").asText());
            assertThat(probe.get("reason").asText()).as("the reason of %s", probe.get("probe")).contains("Docker");
        });
        if (DockerClientFactory.instance().isDockerAvailable()) {
            assertThat(skipped).as("with Docker every black-box probe ran").isEmpty();
        } else {
            assertThat(skipped).as("without Docker the black-box probes stand down, each under its own mark")
                .containsExactlyInAnyOrderElementsOf(FailsafeRanTheProbesTest.PROBES.stream()
                    .map(probe -> probe.substring(probe.indexOf('.') + 1)).toList());
        }
    }
}
