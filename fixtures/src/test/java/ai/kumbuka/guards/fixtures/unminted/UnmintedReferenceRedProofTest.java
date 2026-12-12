/*
 * Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
 * SPDX-License-Identifier: AGPL-3.0-only
 * This file is part of Kumbuka and is licensed under the GNU Affero
 * General Public License v3.0 only. See the LICENSE file in the
 * repository root for the full licence text.
 */
package ai.kumbuka.guards.fixtures.unminted;

import ai.kumbuka.guards.harness.ProbeOutcome;
import ai.kumbuka.guards.harness.ProbeRunner;
import ai.kumbuka.guards.statics.refusals.UnmintedReferenceProbe;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The red proof of {@link UnmintedReferenceProbe}: red against a mint that draws no UUID, a verb surface that calls the bare factory and a setting that names a factory the mint does not use, green against a mint that draws the reference and the one call of the factory, and red against a declared departure, which the probe admits none of.
 */
class UnmintedReferenceRedProofTest {

    private static final String PROFILES = "ai/kumbuka/guards/fixtures/unminted/";

    @Test
    void the_probe_is_red_against_the_planted_defect() {
        ProbeOutcome outcome = ProbeRunner.run(UnmintedReferenceProbe.class, PROFILES + "bad.yaml");

        assertThat(outcome.verdict()).isEqualTo(ProbeOutcome.Verdict.FAILED);
        assertThat(outcome.messages()).singleElement().asString()
            .contains("UnmintedReferenceProbe (C8.3) against fixture: every reference of an unexpected failure is minted by surface.UnexpectedFailures, where it is logged")
            .contains("  - ai.kumbuka.guards.fixtures.unminted.bad.surface.UnexpectedFailures: draws no fresh UUID (UUID.randomUUID) for the reference it logs")
            .contains("  - ai.kumbuka.guards.fixtures.unminted.bad.surface.VerbSurface: calls surface.Refusal#unexpected, and answers a reference the log does not carry")
            .contains("  - surface.Refusal#other: is not called by surface.UnexpectedFailures")
            .doesNotContain("  - surface.Refusal#unexpected:")
            .doesNotContain("  - ai.kumbuka.guards.fixtures.unminted.bad.surface.Refusal:");
    }

    @Test
    void the_probe_is_green_against_the_sound_case() {
        ProbeOutcome outcome = ProbeRunner.run(UnmintedReferenceProbe.class, PROFILES + "good.yaml");

        assertThat(outcome.messages()).isEmpty();
        assertThat(outcome.verdict()).isEqualTo(ProbeOutcome.Verdict.PASSED);
        assertThat(outcome.testsRun()).isEqualTo(1);
    }

    @Test
    void the_probe_admits_no_declared_departure_and_says_so() {
        ProbeOutcome outcome = ProbeRunner.run(UnmintedReferenceProbe.class, PROFILES + "bad-declared.yaml");

        assertThat(outcome.verdict()).isEqualTo(ProbeOutcome.Verdict.FAILED);
        assertThat(outcome.messages()).singleElement().asString()
            .contains("UnmintedReferenceProbe admits no declared departure");
    }
}
