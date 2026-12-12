/*
 * Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
 * SPDX-License-Identifier: AGPL-3.0-only
 * This file is part of Kumbuka and is licensed under the GNU Affero
 * General Public License v3.0 only. See the LICENSE file in the
 * repository root for the full licence text.
 */
package ai.kumbuka.guards.fixtures.taxonomy;

import ai.kumbuka.guards.harness.ProbeOutcome;
import ai.kumbuka.guards.harness.ProbeRunner;
import ai.kumbuka.guards.statics.tests.TestTaxonomyProbe;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The red proof of {@link TestTaxonomyProbe}: red against Mockito, a container and CDI in a *Test, a container in a *ModuleTest, a test class without a suffix, an *IT that starts no database and a main test whose resource starts none; green against the three kinds kept, with a repeated test resource, a harness and a container of the test's own; green against the planted classes once they are declared.
 */
class TestTaxonomyRedProofTest {

    private static final String PROFILES = "ai/kumbuka/guards/fixtures/taxonomy/";

    @Test
    void the_probe_is_red_against_the_planted_defect() {
        ProbeOutcome outcome = ProbeRunner.run(TestTaxonomyProbe.class, PROFILES + "bad.yaml");

        assertThat(outcome.verdict()).isEqualTo(ProbeOutcome.Verdict.FAILED);
        assertThat(outcome.messages()).singleElement().asString()
            .contains("TestTaxonomyProbe (C22.1, C22.2, C22.3) against fixture: every test class keeps to the kind its suffix names")
            .contains("  - ai.kumbuka.guards.fixtures.taxonomy.bad.RouterTest: uses Mockito; a *Test is plain (C22.1)")
            .contains("  - ai.kumbuka.guards.fixtures.taxonomy.bad.ConformanceTest: boots the service; a *Test is plain (C22.1)")
            .contains("  - ai.kumbuka.guards.fixtures.taxonomy.bad.ConformanceTest: injects; a *Test is plain (C22.1)")
            .contains("  - ai.kumbuka.guards.fixtures.taxonomy.bad.SurfaceModuleTest: boots the service; a *ModuleTest has no container (C22.2)")
            .contains("  - ai.kumbuka.guards.fixtures.taxonomy.bad.Probe: holds tests and is none of *Test, *ModuleTest, *IT")
            .contains("  - ai.kumbuka.guards.fixtures.taxonomy.bad.FlowIT: is no @QuarkusTest and starts no database; an *IT runs against the real database (C22.3)")
            .contains("  - ai.kumbuka.guards.fixtures.taxonomy.bad.StartIT: boots the service with no test resource that starts the database; an *IT runs against the real database (C22.3)")
            .doesNotContain("Idp");
    }

    @Test
    void the_probe_is_green_against_the_sound_case() {
        ProbeOutcome outcome = ProbeRunner.run(TestTaxonomyProbe.class, PROFILES + "good.yaml");

        assertThat(outcome.messages()).isEmpty();
        assertThat(outcome.verdict()).isEqualTo(ProbeOutcome.Verdict.PASSED);
        assertThat(outcome.testsRun()).isEqualTo(1);
    }

    @Test
    void the_probe_is_green_against_the_planted_defect_once_it_is_declared_with_a_reason() {
        ProbeOutcome outcome = ProbeRunner.run(TestTaxonomyProbe.class, PROFILES + "bad-declared.yaml");

        assertThat(outcome.messages()).isEmpty();
        assertThat(outcome.verdict()).isEqualTo(ProbeOutcome.Verdict.PASSED);
    }
}
