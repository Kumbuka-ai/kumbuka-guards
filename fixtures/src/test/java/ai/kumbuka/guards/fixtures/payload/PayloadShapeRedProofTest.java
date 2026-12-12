/*
 * Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
 * SPDX-License-Identifier: AGPL-3.0-only
 * This file is part of Kumbuka and is licensed under the GNU Affero
 * General Public License v3.0 only. See the LICENSE file in the
 * repository root for the full licence text.
 */
package ai.kumbuka.guards.fixtures.payload;

import ai.kumbuka.guards.harness.ProbeOutcome;
import ai.kumbuka.guards.harness.ProbeRunner;
import ai.kumbuka.guards.statics.layers.PayloadShapeProbe;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The red proof of {@link PayloadShapeProbe}: red against a resource method that answers a map and a public method that answers a list of maps, green against an answer that is a record, and green against the planted defects once they are declared.
 */
class PayloadShapeRedProofTest {

    private static final String PROFILES = "ai/kumbuka/guards/fixtures/payload/";

    @Test
    void the_probe_is_red_against_the_planted_defect() {
        ProbeOutcome outcome = ProbeRunner.run(PayloadShapeProbe.class, PROFILES + "bad.yaml");

        assertThat(outcome.verdict()).isEqualTo(ProbeOutcome.Verdict.FAILED);
        assertThat(outcome.messages()).singleElement().asString()
            .contains("PayloadShapeProbe (C7.1) against fixture: no adapter hands out a hand-built map as an answer")
            .contains("  - ai.kumbuka.guards.fixtures.payload.bad.adapter.rest.NoteResource.answer: hands out java.util.Map<java.lang.String, java.lang.Object> as an answer")
            .contains("  - ai.kumbuka.guards.fixtures.payload.bad.adapter.rest.NoteResource.listing: hands out java.util.List<java.util.Map<java.lang.String, java.lang.Object>> as an answer")
            .doesNotContain("readRequest")
            .doesNotContain("NotePayload.fields");
    }

    @Test
    void the_probe_is_green_against_the_sound_case() {
        ProbeOutcome outcome = ProbeRunner.run(PayloadShapeProbe.class, PROFILES + "good.yaml");

        assertThat(outcome.messages()).isEmpty();
        assertThat(outcome.verdict()).isEqualTo(ProbeOutcome.Verdict.PASSED);
        assertThat(outcome.testsRun()).isEqualTo(1);
    }

    @Test
    void the_probe_is_green_against_the_planted_defect_once_it_is_declared_with_a_reason() {
        ProbeOutcome outcome = ProbeRunner.run(PayloadShapeProbe.class, PROFILES + "bad-declared.yaml");

        assertThat(outcome.messages()).isEmpty();
        assertThat(outcome.verdict()).isEqualTo(ProbeOutcome.Verdict.PASSED);
    }
}
