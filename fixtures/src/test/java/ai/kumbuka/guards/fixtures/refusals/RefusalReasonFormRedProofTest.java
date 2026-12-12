/*
 * Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
 * SPDX-License-Identifier: AGPL-3.0-only
 * This file is part of Kumbuka and is licensed under the GNU Affero
 * General Public License v3.0 only. See the LICENSE file in the
 * repository root for the full licence text.
 */
package ai.kumbuka.guards.fixtures.refusals;

import ai.kumbuka.guards.harness.ProbeOutcome;
import ai.kumbuka.guards.harness.ProbeRunner;
import ai.kumbuka.guards.statics.refusals.RefusalReasonFormProbe;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The red proof of {@link RefusalReasonFormProbe}: red against a single word, a leading quantifier, a leading ALREADY and a code in lower case, green against codes that name their subject first and the two codes a node fixes, and red against a declared departure, which the probe admits none of.
 */
class RefusalReasonFormRedProofTest {

    private static final String PROFILES = "ai/kumbuka/guards/fixtures/refusals/";

    @Test
    void the_probe_is_red_against_the_planted_defect() {
        ProbeOutcome outcome = ProbeRunner.run(RefusalReasonFormProbe.class, PROFILES + "bad.yaml");

        assertThat(outcome.verdict()).isEqualTo(ProbeOutcome.Verdict.FAILED);
        assertThat(outcome.messages()).singleElement().asString()
            .contains("RefusalReasonFormProbe (C8.6) against fixture: every refusal code is <SUBJECT>_<STATE>")
            .contains("  - CONFLICT: is one word: it names a state and no subject (ai.kumbuka.guards.fixtures.refusals.bad.domain.FixtureException$Reason)")
            .contains("  - NOTHING_TO_CLAIM: leads with NOTHING, where the subject belongs (ai.kumbuka.guards.fixtures.refusals.bad.domain.FixtureException$Reason)")
            .contains("  - ALREADY_EXISTS: leads with ALREADY, where the subject belongs (ai.kumbuka.guards.fixtures.refusals.bad.domain.FixtureException$Reason)")
            .contains("  - Payload_Malformed: is not written in upper case with underscores (ai.kumbuka.guards.fixtures.refusals.bad.surface.RefusalCode)")
            .doesNotContain("  - SCOPE_LOCKED")
            .doesNotContain("  - NOT_FOUND")
            .doesNotContain("  - UNEXPECTED_FAILURE");
    }

    @Test
    void the_probe_is_green_against_the_sound_case() {
        ProbeOutcome outcome = ProbeRunner.run(RefusalReasonFormProbe.class, PROFILES + "good.yaml");

        assertThat(outcome.messages()).isEmpty();
        assertThat(outcome.verdict()).isEqualTo(ProbeOutcome.Verdict.PASSED);
        assertThat(outcome.testsRun()).isEqualTo(1);
    }

    @Test
    void the_probe_admits_no_declared_departure_and_says_so() {
        ProbeOutcome outcome = ProbeRunner.run(RefusalReasonFormProbe.class, PROFILES + "bad-declared.yaml");

        assertThat(outcome.verdict()).isEqualTo(ProbeOutcome.Verdict.FAILED);
        assertThat(outcome.messages()).singleElement().asString()
            .contains("RefusalReasonFormProbe admits no declared departure");
    }
}
