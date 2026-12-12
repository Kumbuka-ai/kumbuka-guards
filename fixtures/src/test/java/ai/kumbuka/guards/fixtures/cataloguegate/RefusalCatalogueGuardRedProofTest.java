/*
 * Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
 * SPDX-License-Identifier: AGPL-3.0-only
 * This file is part of Kumbuka and is licensed under the GNU Affero
 * General Public License v3.0 only. See the LICENSE file in the
 * repository root for the full licence text.
 */
package ai.kumbuka.guards.fixtures.cataloguegate;

import ai.kumbuka.guards.harness.ProbeOutcome;
import ai.kumbuka.guards.harness.ProbeRunner;
import ai.kumbuka.guards.statics.declaration.RefusalCatalogueGuardProbe;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The red proof of {@link RefusalCatalogueGuardProbe}: red against a code without a reason, a code without a message and a remedy and a missing start check, green against a catalogue every code of which is worded and a start check that observes the start, and red against a declared departure, which the probe admits none of.
 */
class RefusalCatalogueGuardRedProofTest {

    private static final String PROFILES = "ai/kumbuka/guards/fixtures/cataloguegate/";

    @Test
    void the_probe_is_red_against_the_planted_defect() {
        ProbeOutcome outcome = ProbeRunner.run(RefusalCatalogueGuardProbe.class, PROFILES + "bad.yaml");

        assertThat(outcome.verdict()).isEqualTo(ProbeOutcome.Verdict.FAILED);
        assertThat(outcome.messages()).singleElement().asString()
            .contains("RefusalCatalogueGuardProbe (C8.5) against fixture: every code of ai.kumbuka.guards.fixtures.cataloguegate.bad.surface.RefusalCode is declared with a message and a remedy")
            .contains("  - ai.kumbuka.guards.fixtures.cataloguegate.bad.surface.RefusalCatalogueGuard: is absent; C8.5 has the start refused by this class")
            .contains("  - SCOPE_LOCKED: is declared without a message")
            .contains("  - SCOPE_LOCKED: is declared without a remedy")
            .contains("  - CLAIM_HELD: is a code of the catalogue and the declaration declares no reason for it")
            .doesNotContain("  - NOT_FOUND");
    }

    @Test
    void the_probe_is_green_against_the_sound_case() {
        ProbeOutcome outcome = ProbeRunner.run(RefusalCatalogueGuardProbe.class, PROFILES + "good.yaml");

        assertThat(outcome.messages()).isEmpty();
        assertThat(outcome.verdict()).isEqualTo(ProbeOutcome.Verdict.PASSED);
        assertThat(outcome.testsRun()).isEqualTo(1);
    }

    @Test
    void the_probe_admits_no_declared_departure_and_says_so() {
        ProbeOutcome outcome = ProbeRunner.run(RefusalCatalogueGuardProbe.class, PROFILES + "bad-declared.yaml");

        assertThat(outcome.verdict()).isEqualTo(ProbeOutcome.Verdict.FAILED);
        assertThat(outcome.messages()).singleElement().asString()
            .contains("RefusalCatalogueGuardProbe admits no declared departure");
    }
}
