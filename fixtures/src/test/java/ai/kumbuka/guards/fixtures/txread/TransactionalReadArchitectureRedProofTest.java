/*
 * Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
 * SPDX-License-Identifier: AGPL-3.0-only
 * This file is part of Kumbuka and is licensed under the GNU Affero
 * General Public License v3.0 only. See the LICENSE file in the
 * repository root for the full licence text.
 */
package ai.kumbuka.guards.fixtures.txread;

import ai.kumbuka.guards.harness.ProbeOutcome;
import ai.kumbuka.guards.harness.ProbeRunner;
import ai.kumbuka.guards.statics.tenancy.TransactionalReadArchitectureProbe;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The red proof of {@link TransactionalReadArchitectureProbe}: red against a public read without a transaction in a bound class with an entity manager, green where every such method carries one, and green against the planted defect once it is declared.
 */
class TransactionalReadArchitectureRedProofTest {

    private static final String PROFILES = "ai/kumbuka/guards/fixtures/txread/";

    @Test
    void the_probe_is_red_against_the_planted_defect() {
        ProbeOutcome outcome = ProbeRunner.run(TransactionalReadArchitectureProbe.class, PROFILES + "bad.yaml");

        assertThat(outcome.verdict()).isEqualTo(ProbeOutcome.Verdict.FAILED);
        assertThat(outcome.messages()).singleElement().asString()
            .contains("TransactionalReadArchitectureProbe (C19.3) against fixture: every public method of a @TenantBound class that holds an EntityManager carries @Transactional")
            .contains("  - ai.kumbuka.guards.fixtures.txread.bad.repository.NoteRepository.read: is public in a @TenantBound class that holds an EntityManager, and carries no @Transactional")
            .doesNotContain("NoteRepository.write")
            .doesNotContain("NoteRepository.table")
            .doesNotContain("TenantBindingInterceptor")
            .doesNotContain("TagRepository");
    }

    @Test
    void the_probe_is_green_against_the_sound_case() {
        ProbeOutcome outcome = ProbeRunner.run(TransactionalReadArchitectureProbe.class, PROFILES + "good.yaml");

        assertThat(outcome.messages()).isEmpty();
        assertThat(outcome.verdict()).isEqualTo(ProbeOutcome.Verdict.PASSED);
        assertThat(outcome.testsRun()).isEqualTo(1);
    }

    @Test
    void the_probe_is_green_against_the_planted_defect_once_it_is_declared_with_a_reason() {
        ProbeOutcome outcome = ProbeRunner.run(TransactionalReadArchitectureProbe.class, PROFILES + "bad-declared.yaml");

        assertThat(outcome.messages()).isEmpty();
        assertThat(outcome.verdict()).isEqualTo(ProbeOutcome.Verdict.PASSED);
        assertThat(outcome.testsRun()).isEqualTo(1);
    }
}
