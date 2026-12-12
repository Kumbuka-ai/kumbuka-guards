/*
 * Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
 * SPDX-License-Identifier: AGPL-3.0-only
 * This file is part of Kumbuka and is licensed under the GNU Affero
 * General Public License v3.0 only. See the LICENSE file in the
 * repository root for the full licence text.
 */
package ai.kumbuka.guards.fixtures.toolname;

import ai.kumbuka.guards.harness.ProbeOutcome;
import ai.kumbuka.guards.harness.ProbeRunner;
import ai.kumbuka.guards.statics.declaration.ToolNameProbe;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The red proof of {@link ToolNameProbe}: red against a tool list with a bare verb and a call declared under another service's name, green against the sound case, green against the planted defects once they are declared, and red against a catalogue the service does not carry in full.
 */
class ToolNameRedProofTest {

    private static final String PROFILES = "ai/kumbuka/guards/fixtures/toolname/";

    @Test
    void the_probe_is_red_against_the_planted_defect() {
        ProbeOutcome outcome = ProbeRunner.run(ToolNameProbe.class, PROFILES + "bad.yaml");

        assertThat(outcome.verdict()).isEqualTo(ProbeOutcome.Verdict.FAILED);
        assertThat(outcome.messages()).singleElement().asString()
            .contains("ToolNameProbe (C4.2) against fixture: every tool is named <service>_<verb>")
            .contains("  - other_claim: the identity is not 'fixture_claim', the service name and the REST name")
            .contains("  - send: is listed as a tool and is not an identity of the declaration")
            .contains("  - fixture_send: is an identity of the declaration and is not listed as a tool")
            .doesNotContain("fixture_query:");
    }

    @Test
    void the_probe_is_green_against_the_sound_case() {
        ProbeOutcome outcome = ProbeRunner.run(ToolNameProbe.class, PROFILES + "good.yaml");

        assertThat(outcome.messages()).isEmpty();
        assertThat(outcome.verdict()).isEqualTo(ProbeOutcome.Verdict.PASSED);
        assertThat(outcome.testsRun()).isEqualTo(1);
    }

    @Test
    void the_probe_is_green_against_the_planted_defect_once_it_is_declared_with_a_reason() {
        ProbeOutcome outcome = ProbeRunner.run(ToolNameProbe.class, PROFILES + "bad-declared.yaml");

        assertThat(outcome.messages()).isEmpty();
        assertThat(outcome.verdict()).isEqualTo(ProbeOutcome.Verdict.PASSED);
    }

    @Test
    void the_probe_is_red_against_a_catalogue_the_service_does_not_carry_in_full() {
        ProbeOutcome outcome = ProbeRunner.run(ToolNameProbe.class, PROFILES + "good-catalogue.yaml");

        assertThat(outcome.verdict()).isEqualTo(ProbeOutcome.Verdict.FAILED);
        assertThat(outcome.messages()).singleElement().asString()
            .contains("  - fixture_read: is a call of the catalogue and is not declared")
            .contains("  - fixture_read: is a call of the catalogue and is not listed as a tool");
    }
}
