/*
 * Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
 * SPDX-License-Identifier: AGPL-3.0-only
 * This file is part of Kumbuka and is licensed under the GNU Affero
 * General Public License v3.0 only. See the LICENSE file in the
 * repository root for the full licence text.
 */
package ai.kumbuka.guards.fixtures.impl;

import ai.kumbuka.guards.harness.ProbeOutcome;
import ai.kumbuka.guards.harness.ProbeRunner;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The red proof of the demonstration probe: red against the planted defect with
 * the expected message, green against the sound case, and green against the
 * planted defect once the profile declares it with a reason.
 */
class NoImplSuffixRedProofTest {

    private static final String PROFILES = "ai/kumbuka/guards/fixtures/impl/";

    @Test
    void the_probe_is_red_against_the_planted_impl_class() {
        ProbeOutcome outcome = ProbeRunner.run(NoImplSuffixProbe.class, PROFILES + "bad.yaml");

        assertThat(outcome.verdict()).isEqualTo(ProbeOutcome.Verdict.FAILED);
        assertThat(outcome.messages()).singleElement().asString()
            .contains("[classes named *Impl under ai.kumbuka.guards.fixtures.impl.bad;")
            .contains("ai.kumbuka.guards.fixtures.impl.bad.OrderServiceImpl")
            .doesNotContain("impl.bad.OrderService\"");
    }

    @Test
    void the_probe_is_green_against_the_sound_case() {
        ProbeOutcome outcome = ProbeRunner.run(NoImplSuffixProbe.class, PROFILES + "good.yaml");

        assertThat(outcome.verdict()).isEqualTo(ProbeOutcome.Verdict.PASSED);
        assertThat(outcome.testsRun()).isEqualTo(1);
    }

    @Test
    void the_probe_is_green_against_the_planted_impl_class_once_it_is_declared_with_a_reason() {
        ProbeOutcome outcome = ProbeRunner.run(NoImplSuffixProbe.class, PROFILES + "bad-declared.yaml");

        assertThat(outcome.verdict()).isEqualTo(ProbeOutcome.Verdict.PASSED);
        assertThat(outcome.testsRun()).isEqualTo(1);
    }
}
