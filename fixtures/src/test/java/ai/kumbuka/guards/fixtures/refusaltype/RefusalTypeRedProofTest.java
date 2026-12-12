/*
 * Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
 * SPDX-License-Identifier: AGPL-3.0-only
 * This file is part of Kumbuka and is licensed under the GNU Affero
 * General Public License v3.0 only. See the LICENSE file in the
 * repository root for the full licence text.
 */
package ai.kumbuka.guards.fixtures.refusaltype;

import ai.kumbuka.guards.harness.ProbeOutcome;
import ai.kumbuka.guards.harness.ProbeRunner;
import ai.kumbuka.guards.statics.refusals.RefusalTypeProbe;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The red proof of {@link RefusalTypeProbe}: red against a third exception type, a nested one, a domain refusal without its reasons and a missing SurfaceException, green against the two refusal types of C8.1, and green against the planted defects once they are declared.
 */
class RefusalTypeRedProofTest {

    private static final String PROFILES = "ai/kumbuka/guards/fixtures/refusaltype/";

    @Test
    void the_probe_is_red_against_the_planted_defect() {
        ProbeOutcome outcome = ProbeRunner.run(RefusalTypeProbe.class, PROFILES + "bad.yaml");

        assertThat(outcome.verdict()).isEqualTo(ProbeOutcome.Verdict.FAILED);
        assertThat(outcome.messages()).singleElement().asString()
            .contains("RefusalTypeProbe (C8.1) against fixture: a refusal is a FixtureException with a reason, or a SurfaceException about grammar and transport, and no third exception type exists")
            .contains("  - ai.kumbuka.guards.fixtures.refusaltype.bad.surface.Refused: is a third exception type beside FixtureException and SurfaceException")
            .contains("  - ai.kumbuka.guards.fixtures.refusaltype.bad.domain.NoteService$Lost: is a third exception type beside FixtureException and SurfaceException")
            .contains("  - ai.kumbuka.guards.fixtures.refusaltype.bad.surface.SurfaceException: is absent; C8.1 names it as one of the two refusal types")
            .contains("  - ai.kumbuka.guards.fixtures.refusaltype.bad.domain.FixtureException$Reason: is absent or no enum")
            .doesNotContain("  - ai.kumbuka.guards.fixtures.refusaltype.bad.domain.FixtureException:");
    }

    @Test
    void the_probe_is_green_against_the_sound_case() {
        ProbeOutcome outcome = ProbeRunner.run(RefusalTypeProbe.class, PROFILES + "good.yaml");

        assertThat(outcome.messages()).isEmpty();
        assertThat(outcome.verdict()).isEqualTo(ProbeOutcome.Verdict.PASSED);
        assertThat(outcome.testsRun()).isEqualTo(1);
    }

    @Test
    void the_probe_is_green_against_the_planted_defect_once_it_is_declared_with_a_reason() {
        ProbeOutcome outcome = ProbeRunner.run(RefusalTypeProbe.class, PROFILES + "bad-declared.yaml");

        assertThat(outcome.messages()).isEmpty();
        assertThat(outcome.verdict()).isEqualTo(ProbeOutcome.Verdict.PASSED);
        assertThat(outcome.testsRun()).isEqualTo(1);
    }
}
