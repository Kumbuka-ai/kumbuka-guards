/*
 * Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
 * SPDX-License-Identifier: AGPL-3.0-only
 * This file is part of Kumbuka and is licensed under the GNU Affero
 * General Public License v3.0 only. See the LICENSE file in the
 * repository root for the full licence text.
 */
package ai.kumbuka.guards.fixtures.surfacedecl;

import ai.kumbuka.guards.harness.ProbeOutcome;
import ai.kumbuka.guards.harness.ProbeRunner;
import ai.kumbuka.guards.statics.declaration.SurfaceDeclarationGuardProbe;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The red proof of {@link SurfaceDeclarationGuardProbe}: red against two calls under one name, a blank description, one over the budget, an argument without a description, a refusal the reasons lack and a start check nothing runs, green against a complete declaration and a start check that observes the start, and red against a declared departure, which the probe admits none of.
 */
class SurfaceDeclarationGuardRedProofTest {

    private static final String PROFILES = "ai/kumbuka/guards/fixtures/surfacedecl/";

    @Test
    void the_probe_is_red_against_the_planted_defect() {
        ProbeOutcome outcome = ProbeRunner.run(SurfaceDeclarationGuardProbe.class, PROFILES + "bad.yaml");

        assertThat(outcome.verdict()).isEqualTo(ProbeOutcome.Verdict.FAILED);
        assertThat(outcome.messages()).singleElement().asString()
            .contains("SurfaceDeclarationGuardProbe (C5.6) against fixture: the declaration has distinct call names, a description for every call and argument within the budget, and every refusal declared")
            .contains("  - fixture_read: is declared as the name of two calls")
            .contains("  - fixture_query: is declared without a description")
            .contains("  - fixture_update: has a description of 46 characters, over the budget of 20")
            .contains("  - fixture_update fields: is declared without a description")
            .contains("  - fixture_update: is declared to refuse with [SCOPE_VANISHED], which reasons does not declare")
            .contains("  - ai.kumbuka.guards.fixtures.surfacedecl.bad.surface.DeclarationGuard: observes no StartupEvent and carries no @Startup")
            .doesNotContain("fixture_read: is declared without")
            .doesNotContain("fixture_query scope")
            .doesNotContain("[NOT_FOUND");
    }

    @Test
    void the_probe_is_green_against_the_sound_case() {
        ProbeOutcome outcome = ProbeRunner.run(SurfaceDeclarationGuardProbe.class, PROFILES + "good.yaml");

        assertThat(outcome.messages()).isEmpty();
        assertThat(outcome.verdict()).isEqualTo(ProbeOutcome.Verdict.PASSED);
        assertThat(outcome.testsRun()).isEqualTo(1);
    }

    @Test
    void the_probe_admits_no_declared_departure_and_says_so() {
        ProbeOutcome outcome = ProbeRunner.run(SurfaceDeclarationGuardProbe.class, PROFILES + "bad-declared.yaml");

        assertThat(outcome.verdict()).isEqualTo(ProbeOutcome.Verdict.FAILED);
        assertThat(outcome.messages()).singleElement().asString()
            .contains("SurfaceDeclarationGuardProbe admits no declared departure");
    }
}
