/*
 * Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
 * SPDX-License-Identifier: AGPL-3.0-only
 * This file is part of Kumbuka and is licensed under the GNU Affero
 * General Public License v3.0 only. See the LICENSE file in the
 * repository root for the full licence text.
 */
package ai.kumbuka.guards.fixtures.validation;

import ai.kumbuka.guards.harness.ProbeOutcome;
import ai.kumbuka.guards.harness.ProbeRunner;
import ai.kumbuka.guards.statics.layers.ValidationPlacementProbe;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The red proof of {@link ValidationPlacementProbe}: red against a constraint on an entity and one on a payload that names a selector, green against form checks on the payload, and green against the planted defects once they are declared.
 */
class ValidationPlacementRedProofTest {

    private static final String PROFILES = "ai/kumbuka/guards/fixtures/validation/";

    @Test
    void the_probe_is_red_against_the_planted_defect() {
        ProbeOutcome outcome = ProbeRunner.run(ValidationPlacementProbe.class, PROFILES + "bad.yaml");

        assertThat(outcome.verdict()).isEqualTo(ProbeOutcome.Verdict.FAILED);
        assertThat(outcome.messages()).singleElement().asString()
            .contains("ValidationPlacementProbe (C1.2) against fixture: Bean Validation stands only on the adapter's payloads and knows no scope")
            .contains("  - ai.kumbuka.guards.fixtures.validation.bad.domain.Note: carries @NotBlank outside ")
            .contains("  - ai.kumbuka.guards.fixtures.validation.bad.adapter.payload.NotePayload: carries @Pattern(regexp = \"^(decision|open-question)$\", message = \"not a declared selector\"), which has to know a scope to decide")
            .doesNotContain("NotePayload: carries @Pattern(regexp = \"^(decision|open-question)$\", message = \"not a declared selector\") outside");
    }

    @Test
    void the_probe_is_green_against_the_sound_case() {
        ProbeOutcome outcome = ProbeRunner.run(ValidationPlacementProbe.class, PROFILES + "good.yaml");

        assertThat(outcome.messages()).isEmpty();
        assertThat(outcome.verdict()).isEqualTo(ProbeOutcome.Verdict.PASSED);
        assertThat(outcome.testsRun()).isEqualTo(1);
    }

    @Test
    void the_probe_is_green_against_the_planted_defect_once_it_is_declared_with_a_reason() {
        ProbeOutcome outcome = ProbeRunner.run(ValidationPlacementProbe.class, PROFILES + "bad-declared.yaml");

        assertThat(outcome.messages()).isEmpty();
        assertThat(outcome.verdict()).isEqualTo(ProbeOutcome.Verdict.PASSED);
    }
}
