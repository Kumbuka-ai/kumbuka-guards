/*
 * Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
 * SPDX-License-Identifier: AGPL-3.0-only
 * This file is part of Kumbuka and is licensed under the GNU Affero
 * General Public License v3.0 only. See the LICENSE file in the
 * repository root for the full licence text.
 */
package ai.kumbuka.guards.board;

import ai.kumbuka.guards.core.ProfileKind;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/** A board entry has one JSON form, and reads back from it unchanged. */
class BoardEntryTest {

    private static final ObjectMapper JSON = new ObjectMapper();

    private final BoardEntry entry = new BoardEntry("Kumbuka-ai/kumbuka-memory", "0.1.0", ProfileKind.SERVICE,
        List.of("ClockUsageProbe", "NativeSqlProbe"),
        List.of(new BoardEntry.SkippedProbe("IdempotencyProbe", "the probe fixture names no remove")));

    @Test
    void serialises_to_its_json_form() throws Exception {
        assertThat(JSON.writeValueAsString(entry)).isEqualTo("{\"repository\":\"Kumbuka-ai/kumbuka-memory\","
            + "\"kitVersion\":\"0.1.0\",\"profile\":\"service\","
            + "\"failingProbes\":[\"ClockUsageProbe\",\"NativeSqlProbe\"],"
            + "\"skippedProbes\":[{\"probe\":\"IdempotencyProbe\",\"reason\":\"the probe fixture names no remove\"}]}");
    }

    @Test
    void reads_back_from_its_json_form() throws Exception {
        assertThat(JSON.readValue(JSON.writeValueAsString(entry), BoardEntry.class)).isEqualTo(entry);
    }

    @Test
    void serialises_an_entry_without_failing_probes_with_an_empty_list() throws Exception {
        BoardEntry clean = new BoardEntry("Kumbuka-ai/composed-memory", "0.1.0", ProfileKind.EDITION, List.of(), List.of());

        assertThat(JSON.writeValueAsString(clean))
            .endsWith("\"profile\":\"edition\",\"failingProbes\":[],\"skippedProbes\":[]}");
    }
}
