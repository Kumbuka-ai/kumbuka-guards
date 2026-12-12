/*
 * Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
 * SPDX-License-Identifier: AGPL-3.0-only
 * This file is part of Kumbuka and is licensed under the GNU Affero
 * General Public License v3.0 only. See the LICENSE file in the
 * repository root for the full licence text.
 */
package ai.kumbuka.guards.fixtures.vocabulary;

import ai.kumbuka.guards.harness.ProbeOutcome;
import ai.kumbuka.guards.harness.ProbeRunner;
import ai.kumbuka.guards.statics.declaration.VocabularyFormProbe;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The red proof of {@link VocabularyFormProbe}: red against an underscore, a capital and a leading hyphen in a vocabulary value, a hyphen in a value naming a member, malformed member paths and an underscore in a value of an array's items, green against the vocabulary form, the member form and the member path, and green against the planted defects once they are declared.
 */
class VocabularyFormRedProofTest {

    private static final String PROFILES = "ai/kumbuka/guards/fixtures/vocabulary/";

    @Test
    void the_probe_is_red_against_the_planted_defect() {
        ProbeOutcome outcome = ProbeRunner.run(VocabularyFormProbe.class, PROFILES + "bad.yaml");

        assertThat(outcome.verdict()).isEqualTo(ProbeOutcome.Verdict.FAILED);
        assertThat(outcome.messages()).singleElement().asString()
            .contains("VocabularyFormProbe (C7.6) against fixture: every fixed value of the declaration is lowercase words joined by a hyphen, and a value naming a JSON member is written as the member")
            .contains("  - fixture_query kind: 'open_question': is not lowercase words joined by a hyphen")
            .contains("  - fixture_query kind: 'Open': is not lowercase words joined by a hyphen")
            .contains("  - fixture_query kind: '-dash': is not lowercase words joined by a hyphen")
            .contains("  - fixture_query sort: 'created-at': names a JSON member and is not written as one")
            .contains("  - fixture_query sort: 'Fields.<Name>': names a JSON member and is not written as one")
            .contains("  - fixture_query sort: 'fields-<name>': names a JSON member and is not written as one")
            .contains("  - fixture_query items.status: 'in_progress': is not lowercase words joined by a hyphen")
            .doesNotContain("'open-question'")
            .doesNotContain("'created_at'")
            .doesNotContain("'fields.<name>'")
            .doesNotContain("'done'");
    }

    @Test
    void the_probe_is_green_against_the_sound_case() {
        ProbeOutcome outcome = ProbeRunner.run(VocabularyFormProbe.class, PROFILES + "good.yaml");

        assertThat(outcome.messages()).isEmpty();
        assertThat(outcome.verdict()).isEqualTo(ProbeOutcome.Verdict.PASSED);
        assertThat(outcome.testsRun()).isEqualTo(1);
    }

    @Test
    void the_probe_is_green_against_the_planted_defect_once_it_is_declared_with_a_reason() {
        ProbeOutcome outcome = ProbeRunner.run(VocabularyFormProbe.class, PROFILES + "bad-declared.yaml");

        assertThat(outcome.messages()).isEmpty();
        assertThat(outcome.verdict()).isEqualTo(ProbeOutcome.Verdict.PASSED);
        assertThat(outcome.testsRun()).isEqualTo(1);
    }
}
