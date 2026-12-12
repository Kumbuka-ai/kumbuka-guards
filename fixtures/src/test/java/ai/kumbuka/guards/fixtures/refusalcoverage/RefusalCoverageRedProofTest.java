/*
 * Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
 * SPDX-License-Identifier: AGPL-3.0-only
 * This file is part of Kumbuka and is licensed under the GNU Affero
 * General Public License v3.0 only. See the LICENSE file in the
 * repository root for the full licence text.
 */
package ai.kumbuka.guards.fixtures.refusalcoverage;

import ai.kumbuka.guards.harness.ProbeOutcome;
import ai.kumbuka.guards.harness.ProbeRunner;
import ai.kumbuka.guards.statics.refusals.RefusalCoverageProbe;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The red proof of {@link RefusalCoverageProbe}: red against a declared code no test raises and a register that names a code the marked test raises, a test that does not name its code and a code the service does not declare, green against codes each raised once, and green against the code nobody raises once it is declared.
 */
class RefusalCoverageRedProofTest {

    private static final String PROFILES = "ai/kumbuka/guards/fixtures/refusalcoverage/";

    @Test
    void the_probe_is_red_against_the_planted_defect() {
        ProbeOutcome outcome = ProbeRunner.run(RefusalCoverageProbe.class, PROFILES + "bad.yaml");

        assertThat(outcome.verdict()).isEqualTo(ProbeOutcome.Verdict.FAILED);
        assertThat(outcome.messages()).singleElement().asString()
            .contains("RefusalCoverageProbe (C8.8) against fixture: every code of ai.kumbuka.guards.fixtures.refusalcoverage.bad.surface.RefusalCode is raised with a marked value, in contract/MarkedIT.java or a test registered for it")
            .contains("  - NEVER_RAISED: is declared, the marked test raises it in no case, and no other test is registered for it")
            .contains("  - elsewhere SCOPE_LOCKED: is raised by the marked test and registered elsewhere too")
            .contains("  - elsewhere SCOPE_LOCKED: is registered as raised by contract/OtherIT.java, which does not name it")
            .contains("  - elsewhere GHOST: is registered and the service does not declare it")
            .doesNotContain("  - NOT_FOUND")
            .doesNotContain("  - CLAIM_HELD")
            .doesNotContain("elsewhere CLAIM_HELD");
    }

    @Test
    void the_probe_is_green_against_the_sound_case() {
        ProbeOutcome outcome = ProbeRunner.run(RefusalCoverageProbe.class, PROFILES + "good.yaml");

        assertThat(outcome.messages()).isEmpty();
        assertThat(outcome.verdict()).isEqualTo(ProbeOutcome.Verdict.PASSED);
        assertThat(outcome.testsRun()).isEqualTo(1);
    }

    @Test
    void the_probe_is_green_against_the_planted_defect_once_it_is_declared_with_a_reason() {
        ProbeOutcome outcome = ProbeRunner.run(RefusalCoverageProbe.class, PROFILES + "bad-declared.yaml");

        assertThat(outcome.messages()).isEmpty();
        assertThat(outcome.verdict()).isEqualTo(ProbeOutcome.Verdict.PASSED);
        assertThat(outcome.testsRun()).isEqualTo(1);
    }
}
