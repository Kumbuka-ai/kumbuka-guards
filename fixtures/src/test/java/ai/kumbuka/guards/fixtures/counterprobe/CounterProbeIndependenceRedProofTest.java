/*
 * Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
 * SPDX-License-Identifier: AGPL-3.0-only
 * This file is part of Kumbuka and is licensed under the GNU Affero
 * General Public License v3.0 only. See the LICENSE file in the
 * repository root for the full licence text.
 */
package ai.kumbuka.guards.fixtures.counterprobe;

import ai.kumbuka.guards.harness.ProbeOutcome;
import ai.kumbuka.guards.harness.ProbeRunner;
import ai.kumbuka.guards.statics.tests.CounterProbeIndependenceProbe;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The red proof of {@link CounterProbeIndependenceProbe}: red against a counter-probe that reaches the production types in each of the three ways, green against one that does not, green against the planted one once it is declared, and red where fewer counter-probes are found than the profile says.
 */
class CounterProbeIndependenceRedProofTest {

    private static final String PROFILES = "ai/kumbuka/guards/fixtures/counterprobe/";

    @Test
    void the_probe_is_red_against_the_planted_defect() {
        ProbeOutcome outcome = ProbeRunner.run(CounterProbeIndependenceProbe.class, PROFILES + "bad.yaml");

        assertThat(outcome.verdict()).isEqualTo(ProbeOutcome.Verdict.FAILED);
        assertThat(outcome.messages()).singleElement().asString()
            .contains("CounterProbeIndependenceProbe (C22.5) against fixture: a counter-probe holds its expectation")
            .contains("  - ai.kumbuka.guards.fixtures.counterprobe.bad.surface.PlantedProbe: imports ai.kumbuka.guards.fixtures.counterprobe.bad.surface.RefusalCode")
            .contains("  - ai.kumbuka.guards.fixtures.counterprobe.bad.surface.PlantedProbe: names ai.kumbuka.guards.fixtures.counterprobe.bad.domain.EntryType")
            .contains("  - ai.kumbuka.guards.fixtures.counterprobe.bad.surface.PlantedProbe: uses Bound of its own package")
            .contains("Write the expectation in the test tree")
            .doesNotContain("CounterProbe of its own package")
            .doesNotContain("imports ai.kumbuka.guards.fixtures.counterprobe.bad.CounterProbe");
    }

    @Test
    void the_probe_is_green_against_the_sound_case() {
        ProbeOutcome outcome = ProbeRunner.run(CounterProbeIndependenceProbe.class, PROFILES + "good.yaml");

        assertThat(outcome.messages()).isEmpty();
        assertThat(outcome.verdict()).isEqualTo(ProbeOutcome.Verdict.PASSED);
        assertThat(outcome.testsRun()).isEqualTo(1);
    }

    @Test
    void the_probe_is_green_against_the_planted_defect_once_it_is_declared_with_a_reason() {
        ProbeOutcome outcome = ProbeRunner.run(CounterProbeIndependenceProbe.class, PROFILES + "bad-declared.yaml");

        assertThat(outcome.messages()).isEmpty();
        assertThat(outcome.verdict()).isEqualTo(ProbeOutcome.Verdict.PASSED);
    }

    @Test
    void the_probe_is_red_where_it_finds_fewer_counter_probes_than_the_floor() {
        ProbeOutcome outcome = ProbeRunner.run(CounterProbeIndependenceProbe.class, PROFILES + "good-floor.yaml");

        assertThat(outcome.verdict()).isEqualTo(ProbeOutcome.Verdict.FAILED);
        assertThat(outcome.messages()).singleElement().asString()
            .contains("found 1 class(es) marked @CounterProbe in the test tree, fewer than the 2 it reads at least");
    }
}
