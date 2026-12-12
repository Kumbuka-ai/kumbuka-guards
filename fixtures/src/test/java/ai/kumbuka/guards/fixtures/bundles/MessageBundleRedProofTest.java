/*
 * Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
 * SPDX-License-Identifier: AGPL-3.0-only
 * This file is part of Kumbuka and is licensed under the GNU Affero
 * General Public License v3.0 only. See the LICENSE file in the
 * repository root for the full licence text.
 */
package ai.kumbuka.guards.fixtures.bundles;

import ai.kumbuka.guards.harness.ProbeOutcome;
import ai.kumbuka.guards.harness.ProbeRunner;
import ai.kumbuka.guards.statics.texts.MessageBundleProbe;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The red proof of {@link MessageBundleProbe}: red against a text written in @Message, a bundle of no kind, a file that lacks a text, a file for another locale, sentences in a refusal and a constant, and a repository that constructs a refusal; green against the sound case; green against the planted defects once they are declared.
 */
class MessageBundleRedProofTest {

    private static final String PROFILES = "ai/kumbuka/guards/fixtures/bundles/";

    @Test
    void the_probe_is_red_against_the_planted_defect() {
        ProbeOutcome outcome = ProbeRunner.run(MessageBundleProbe.class, PROFILES + "bad.yaml");

        assertThat(outcome.verdict()).isEqualTo(ProbeOutcome.Verdict.FAILED);
        assertThat(outcome.messages()).singleElement().asString()
            .contains("MessageBundleProbe (C12.1, C12.2, C12.4) against fixture: every text addressed to a caller lives in a message bundle")
            .contains("  - ai.kumbuka.guards.fixtures.bundles.bad.surface.RefusalMessages: scopeLocked carries its text in Java, in @Message")
            .contains("  - ai.kumbuka.guards.fixtures.bundles.bad.surface.RefusalMessages: refusal.properties lacks [notFound] and holds texts no method renders []")
            .contains("  - ai.kumbuka.guards.fixtures.bundles.bad.surface.Hints: is no kind C12.2 names")
            .contains("  - refusal_de.properties: is a bundle file for another locale, a second set of texts")
            .contains("  - ai.kumbuka.guards.fixtures.bundles.bad.domain.NoteService: line ")
            .contains(" holds the sentence \"Send the type again with a hyphen\"")
            .contains(" holds the sentence \"the scope is locked for writes\"")
            .contains("  - ai.kumbuka.guards.fixtures.bundles.bad.repository.NoteRepository: writes SQL and reaches a caller through FixtureException")
            .doesNotContain("FixtureException: line")
            .doesNotContain("Der Bereich");
    }

    @Test
    void the_probe_is_green_against_the_sound_case() {
        ProbeOutcome outcome = ProbeRunner.run(MessageBundleProbe.class, PROFILES + "good.yaml");

        assertThat(outcome.messages()).isEmpty();
        assertThat(outcome.verdict()).isEqualTo(ProbeOutcome.Verdict.PASSED);
        assertThat(outcome.testsRun()).isEqualTo(1);
    }

    @Test
    void the_probe_is_green_against_the_planted_defect_once_it_is_declared_with_a_reason() {
        ProbeOutcome outcome = ProbeRunner.run(MessageBundleProbe.class, PROFILES + "bad-declared.yaml");

        assertThat(outcome.messages()).isEmpty();
        assertThat(outcome.verdict()).isEqualTo(ProbeOutcome.Verdict.PASSED);
    }
}
