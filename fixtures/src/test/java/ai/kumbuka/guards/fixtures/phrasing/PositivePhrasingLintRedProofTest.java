/*
 * Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
 * SPDX-License-Identifier: AGPL-3.0-only
 * This file is part of Kumbuka and is licensed under the GNU Affero
 * General Public License v3.0 only. See the LICENSE file in the
 * repository root for the full licence text.
 */
package ai.kumbuka.guards.fixtures.phrasing;

import ai.kumbuka.guards.harness.ProbeOutcome;
import ai.kumbuka.guards.harness.ProbeRunner;
import ai.kumbuka.guards.statics.texts.PositivePhrasingLintProbe;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The red proof of {@link PositivePhrasingLintProbe}: red against a prohibition, a contraction and a phrase across a line break, green against texts that state the act, red against a declared departure, which the probe admits none of, and red where it reads no more texts than the floor.
 */
class PositivePhrasingLintRedProofTest {

    private static final String PROFILES = "ai/kumbuka/guards/fixtures/phrasing/";

    @Test
    void the_probe_is_red_against_the_planted_defect() {
        ProbeOutcome outcome = ProbeRunner.run(PositivePhrasingLintProbe.class, PROFILES + "bad.yaml");

        assertThat(outcome.verdict()).isEqualTo(ProbeOutcome.Verdict.FAILED);
        assertThat(outcome.messages()).singleElement().asString()
            .contains("PositivePhrasingLintProbe (C12.5) against fixture: every instructing text states the act to perform")
            .contains("  - remedy.scopeLocked: says 'not' in \"Do not send the call again.\"")
            .contains("  - next.read: says 'n't' in ")
            .contains("  - next.read: says 'instead of' in ")
            .contains("Rephrase the text as what to do")
            .doesNotContain("refusal.notFound")
            .doesNotContain("remedy.notFound");
    }

    @Test
    void the_probe_is_green_against_the_sound_case() {
        ProbeOutcome outcome = ProbeRunner.run(PositivePhrasingLintProbe.class, PROFILES + "good.yaml");

        assertThat(outcome.messages()).isEmpty();
        assertThat(outcome.verdict()).isEqualTo(ProbeOutcome.Verdict.PASSED);
        assertThat(outcome.testsRun()).isEqualTo(1);
    }

    @Test
    void the_probe_admits_no_declared_departure_and_says_so() {
        ProbeOutcome outcome = ProbeRunner.run(PositivePhrasingLintProbe.class, PROFILES + "bad-declared.yaml");

        assertThat(outcome.verdict()).isEqualTo(ProbeOutcome.Verdict.FAILED);
        assertThat(outcome.messages()).singleElement().asString()
            .contains("PositivePhrasingLintProbe admits no declared departure");
    }

    @Test
    void the_probe_is_red_where_it_reads_no_more_texts_than_the_floor() {
        ProbeOutcome outcome = ProbeRunner.run(PositivePhrasingLintProbe.class, PROFILES + "good-floor.yaml");

        assertThat(outcome.verdict()).isEqualTo(ProbeOutcome.Verdict.FAILED);
        assertThat(outcome.messages()).singleElement().asString()
            .contains("read 4 instructing text(s)")
            .contains("not more than the floor of 4");
    }
}
