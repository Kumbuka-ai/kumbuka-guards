/*
 * Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
 * SPDX-License-Identifier: AGPL-3.0-only
 * This file is part of Kumbuka and is licensed under the GNU Affero
 * General Public License v3.0 only. See the LICENSE file in the
 * repository root for the full licence text.
 */
package ai.kumbuka.guards.fixtures.placeholders;

import ai.kumbuka.guards.harness.ProbeOutcome;
import ai.kumbuka.guards.harness.ProbeRunner;
import ai.kumbuka.guards.statics.texts.MessagePlaceholderTypeProbe;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The red proof of {@link MessagePlaceholderTypeProbe}: red against a String placeholder and a placeholder type with a public constructor, green against placeholders the declaration builds, and green against the planted defects once they are declared.
 */
class MessagePlaceholderTypeRedProofTest {

    private static final String PROFILES = "ai/kumbuka/guards/fixtures/placeholders/";

    @Test
    void the_probe_is_red_against_the_planted_defect() {
        ProbeOutcome outcome = ProbeRunner.run(MessagePlaceholderTypeProbe.class, PROFILES + "bad.yaml");

        assertThat(outcome.verdict()).isEqualTo(ProbeOutcome.Verdict.FAILED);
        assertThat(outcome.messages()).singleElement().asString()
            .contains("MessagePlaceholderTypeProbe (C12.3) against fixture: every placeholder takes ArgumentName")
            .contains("  - RefusalMessages.echo: takes java.lang.String, which is none of the placeholder types of C12.3 in ai.kumbuka.guards.fixtures.placeholders.bad.surface")
            .contains("  - VerbName: has a public constructor (String)")
            .contains("Take the type the declaration builds")
            .doesNotContain("RefusalMessages.argumentMissing")
            .doesNotContain("ArgumentName:");
    }

    @Test
    void the_probe_is_green_against_the_sound_case() {
        ProbeOutcome outcome = ProbeRunner.run(MessagePlaceholderTypeProbe.class, PROFILES + "good.yaml");

        assertThat(outcome.messages()).isEmpty();
        assertThat(outcome.verdict()).isEqualTo(ProbeOutcome.Verdict.PASSED);
        assertThat(outcome.testsRun()).isEqualTo(1);
    }

    @Test
    void the_probe_is_green_against_the_planted_defect_once_it_is_declared_with_a_reason() {
        ProbeOutcome outcome = ProbeRunner.run(MessagePlaceholderTypeProbe.class, PROFILES + "bad-declared.yaml");

        assertThat(outcome.messages()).isEmpty();
        assertThat(outcome.verdict()).isEqualTo(ProbeOutcome.Verdict.PASSED);
    }
}
