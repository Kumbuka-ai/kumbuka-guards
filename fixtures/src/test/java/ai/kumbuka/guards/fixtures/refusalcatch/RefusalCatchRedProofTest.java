/*
 * Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
 * SPDX-License-Identifier: AGPL-3.0-only
 * This file is part of Kumbuka and is licensed under the GNU Affero
 * General Public License v3.0 only. See the LICENSE file in the
 * repository root for the full licence text.
 */
package ai.kumbuka.guards.fixtures.refusalcatch;

import ai.kumbuka.guards.harness.ProbeOutcome;
import ai.kumbuka.guards.harness.ProbeRunner;
import ai.kumbuka.guards.statics.refusals.RefusalCatchProbe;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The red proof of {@link RefusalCatchProbe}: red against a refusal type, a broad type and a multi-catch caught in the middle and a broad catch in tenancy, green where only the two edges catch, and green against the planted defects once they are declared.
 */
class RefusalCatchRedProofTest {

    private static final String PROFILES = "ai/kumbuka/guards/fixtures/refusalcatch/";

    @Test
    void the_probe_is_red_against_the_planted_defect() {
        ProbeOutcome outcome = ProbeRunner.run(RefusalCatchProbe.class, PROFILES + "bad.yaml");

        assertThat(outcome.verdict()).isEqualTo(ProbeOutcome.Verdict.FAILED);
        assertThat(outcome.messages()).singleElement().asString()
            .contains("RefusalCatchProbe (C8.2) against fixture: no class but RefusalMapper and McpAdapter catches a refusal type or a type every refusal extends")
            .contains("  - ai.kumbuka.guards.fixtures.refusalcatch.bad.surface.Router: catches FixtureException refused")
            .contains("  - ai.kumbuka.guards.fixtures.refusalcatch.bad.surface.Router: catches SurfaceException mixed")
            .contains("  - ai.kumbuka.guards.fixtures.refusalcatch.bad.surface.Router: catches RuntimeException failure")
            .contains("  - ai.kumbuka.guards.fixtures.refusalcatch.bad.tenancy.TenantBinding: catches Exception unbound")
            .doesNotContain("IOException")
            .doesNotContain("Throwable")
            .doesNotContain("RefusalMapper:")
            .doesNotContain("McpAdapter:")
            .doesNotContain("IllegalArgumentException");
    }

    @Test
    void the_probe_is_green_against_the_sound_case() {
        ProbeOutcome outcome = ProbeRunner.run(RefusalCatchProbe.class, PROFILES + "good.yaml");

        assertThat(outcome.messages()).isEmpty();
        assertThat(outcome.verdict()).isEqualTo(ProbeOutcome.Verdict.PASSED);
        assertThat(outcome.testsRun()).isEqualTo(1);
    }

    @Test
    void the_probe_is_green_against_the_planted_defect_once_it_is_declared_with_a_reason() {
        ProbeOutcome outcome = ProbeRunner.run(RefusalCatchProbe.class, PROFILES + "bad-declared.yaml");

        assertThat(outcome.messages()).isEmpty();
        assertThat(outcome.verdict()).isEqualTo(ProbeOutcome.Verdict.PASSED);
        assertThat(outcome.testsRun()).isEqualTo(1);
    }
}
