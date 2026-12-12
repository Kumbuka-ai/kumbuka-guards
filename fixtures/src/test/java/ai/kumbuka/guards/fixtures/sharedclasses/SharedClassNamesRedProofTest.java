/*
 * Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
 * SPDX-License-Identifier: AGPL-3.0-only
 * This file is part of Kumbuka and is licensed under the GNU Affero
 * General Public License v3.0 only. See the LICENSE file in the
 * repository root for the full licence text.
 */
package ai.kumbuka.guards.fixtures.sharedclasses;

import ai.kumbuka.guards.harness.ProbeOutcome;
import ai.kumbuka.guards.harness.ProbeRunner;
import ai.kumbuka.guards.statics.layers.SharedClassNamesProbe;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The red proof of {@link SharedClassNamesProbe}: red against a tree without three shared classes and with the keyset clause outside repository, the administration surface asked for only where the profile says the service keeps scope vocabulary, green against the full list, and green against the planted defects once they are declared.
 */
class SharedClassNamesRedProofTest {

    private static final String PROFILES = "ai/kumbuka/guards/fixtures/sharedclasses/";

    @Test
    void the_probe_is_red_against_the_planted_defect() {
        ProbeOutcome outcome = ProbeRunner.run(SharedClassNamesProbe.class, PROFILES + "bad.yaml");

        assertThat(outcome.verdict()).isEqualTo(ProbeOutcome.Verdict.FAILED);
        assertThat(outcome.messages()).singleElement().asString()
            .contains("SharedClassNamesProbe (C2.4, C9.3) against fixture: every class of C2.4 and the tenancy template of C19.1 is present by its shared name")
            .contains("  - RefusalCatalogueGuard: is absent; every service carries it under this name")
            .contains("  - AdministrationSurface: is absent; every service carries it under this name")
            .contains("  - TenantRequestFilter: is absent; every service carries it under this name")
            .contains("  - KeysetClause: sits in [domain]; C9.3 keeps it in repository")
            .doesNotContain("  - VerbSurface")
            .doesNotContain("  - ScopeDirectory");
    }

    @Test
    void the_administration_surface_is_asked_for_only_where_the_profile_keeps_scope_vocabulary() {
        ProbeOutcome outcome = ProbeRunner.run(SharedClassNamesProbe.class, PROFILES + "bad-without-administration.yaml");

        assertThat(outcome.verdict()).isEqualTo(ProbeOutcome.Verdict.FAILED);
        assertThat(outcome.messages()).singleElement().asString()
            .contains("SharedClassNamesProbe (C2.4, C9.3) against fixture")
            .contains("  - RefusalCatalogueGuard: is absent")
            .doesNotContain("AdministrationSurface");
    }

    @Test
    void the_probe_is_green_against_the_sound_case() {
        ProbeOutcome outcome = ProbeRunner.run(SharedClassNamesProbe.class, PROFILES + "good.yaml");

        assertThat(outcome.messages()).isEmpty();
        assertThat(outcome.verdict()).isEqualTo(ProbeOutcome.Verdict.PASSED);
        assertThat(outcome.testsRun()).isEqualTo(1);
    }

    @Test
    void the_probe_is_green_against_the_planted_defect_once_it_is_declared_with_a_reason() {
        ProbeOutcome outcome = ProbeRunner.run(SharedClassNamesProbe.class, PROFILES + "bad-declared.yaml");

        assertThat(outcome.messages()).isEmpty();
        assertThat(outcome.verdict()).isEqualTo(ProbeOutcome.Verdict.PASSED);
        assertThat(outcome.testsRun()).isEqualTo(1);
    }
}
