/*
 * Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
 * SPDX-License-Identifier: AGPL-3.0-only
 * This file is part of Kumbuka and is licensed under the GNU Affero
 * General Public License v3.0 only. See the LICENSE file in the
 * repository root for the full licence text.
 */
package ai.kumbuka.guards.fixtures.redstate;

import ai.kumbuka.guards.harness.ProbeOutcome;
import ai.kumbuka.guards.harness.ProbeRunner;
import ai.kumbuka.guards.statics.tests.RedStateAnnotationProbe;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The red proof of {@link RedStateAnnotationProbe}: red against a gate with no marker and one whose marker stands outside every assertion description, green against gates whose red run is observed, and green against the planted gates once they are declared.
 */
class RedStateAnnotationRedProofTest {

    private static final String PROFILES = "ai/kumbuka/guards/fixtures/redstate/";

    @Test
    void the_probe_is_red_against_the_planted_defect() {
        ProbeOutcome outcome = ProbeRunner.run(RedStateAnnotationProbe.class, PROFILES + "bad.yaml");

        assertThat(outcome.verdict()).isEqualTo(ProbeOutcome.Verdict.FAILED);
        assertThat(outcome.messages()).singleElement().asString()
            .contains("RedStateAnnotationProbe (C22.4) against fixture: every gate carries an assertion")
            .contains("  - ai.kumbuka.guards.fixtures.redstate.bad.architecture.WithoutTest: judges a rule and carries no assertion whose description is marked RED STATE")
            .contains("  - ai.kumbuka.guards.fixtures.redstate.bad.architecture.OutsideTest: judges a rule and carries no assertion whose description is marked RED STATE")
            .doesNotContain("NoteServiceTest");
    }

    @Test
    void the_probe_is_green_against_the_sound_case() {
        ProbeOutcome outcome = ProbeRunner.run(RedStateAnnotationProbe.class, PROFILES + "good.yaml");

        assertThat(outcome.messages()).isEmpty();
        assertThat(outcome.verdict()).isEqualTo(ProbeOutcome.Verdict.PASSED);
        assertThat(outcome.testsRun()).isEqualTo(1);
    }

    @Test
    void the_probe_is_green_against_the_planted_defect_once_it_is_declared_with_a_reason() {
        ProbeOutcome outcome = ProbeRunner.run(RedStateAnnotationProbe.class, PROFILES + "bad-declared.yaml");

        assertThat(outcome.messages()).isEmpty();
        assertThat(outcome.verdict()).isEqualTo(ProbeOutcome.Verdict.PASSED);
    }
}
