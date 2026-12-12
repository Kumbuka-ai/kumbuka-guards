/*
 * Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
 * SPDX-License-Identifier: AGPL-3.0-only
 * This file is part of Kumbuka and is licensed under the GNU Affero
 * General Public License v3.0 only. See the LICENSE file in the
 * repository root for the full licence text.
 */
package ai.kumbuka.guards.fixtures.entrypath;

import ai.kumbuka.guards.harness.ProbeOutcome;
import ai.kumbuka.guards.harness.ProbeRunner;
import ai.kumbuka.guards.statics.layers.EntryPathProbe;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The red proof of {@link EntryPathProbe}: red against a router in the surface, an adapter that calls it and an MCP adapter that reaches the administration surface, green against adapters that call the entry classes, and green against the planted defects once they are declared.
 */
class EntryPathRedProofTest {

    private static final String PROFILES = "ai/kumbuka/guards/fixtures/entrypath/";

    @Test
    void the_probe_is_red_against_the_planted_defect() {
        ProbeOutcome outcome = ProbeRunner.run(EntryPathProbe.class, PROFILES + "bad.yaml");

        assertThat(outcome.verdict()).isEqualTo(ProbeOutcome.Verdict.FAILED);
        assertThat(outcome.messages()).singleElement().asString()
            .contains("EntryPathProbe (C1.1, C1.6, C4.8) against fixture: no class but VerbSurface and AdministrationSurface makes a call")
            .contains("  - surface.CallDispatcher: makes a call beside the entry classes: CallDispatcher uses NoteService")
            .contains("  - adapter.rest.NoteResource -> surface.CallDispatcher: the adapter passes the entry classes by a class that makes a call (NoteResource uses CallDispatcher)")
            .contains("  - adapter.mcp.McpAdapter -> surface.AdministrationSurface: the MCP adapter reaches the administration surface (McpAdapter uses AdministrationSurface)")
            .doesNotContain("surface.Bound")
            .doesNotContain("  - surface.VerbSurface")
            .doesNotContain("VocabularyResource");
    }

    @Test
    void the_probe_is_green_against_the_sound_case() {
        ProbeOutcome outcome = ProbeRunner.run(EntryPathProbe.class, PROFILES + "good.yaml");

        assertThat(outcome.messages()).isEmpty();
        assertThat(outcome.verdict()).isEqualTo(ProbeOutcome.Verdict.PASSED);
        assertThat(outcome.testsRun()).isEqualTo(1);
    }

    @Test
    void the_probe_is_green_against_the_planted_defect_once_it_is_declared_with_a_reason() {
        ProbeOutcome outcome = ProbeRunner.run(EntryPathProbe.class, PROFILES + "bad-declared.yaml");

        assertThat(outcome.messages()).isEmpty();
        assertThat(outcome.verdict()).isEqualTo(ProbeOutcome.Verdict.PASSED);
        assertThat(outcome.testsRun()).isEqualTo(1);
    }
}
