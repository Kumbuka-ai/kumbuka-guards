/*
 * Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
 * SPDX-License-Identifier: AGPL-3.0-only
 * This file is part of Kumbuka and is licensed under the GNU Affero
 * General Public License v3.0 only. See the LICENSE file in the
 * repository root for the full licence text.
 */
package ai.kumbuka.guards.fixtures.lockedread;

import ai.kumbuka.guards.harness.ProbeOutcome;
import ai.kumbuka.guards.harness.ProbeRunner;
import ai.kumbuka.guards.statics.layers.LockedReadRefreshProbe;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The red proof of {@link LockedReadRefreshProbe}: red against locking reads without a refresh, the one in a subpackage of repository included, green against reads that refresh through underLock, and green against the planted reads once they are declared.
 */
class LockedReadRefreshRedProofTest {

    private static final String PROFILES = "ai/kumbuka/guards/fixtures/lockedread/";

    @Test
    void the_probe_is_red_against_the_planted_defect() {
        ProbeOutcome outcome = ProbeRunner.run(LockedReadRefreshProbe.class, PROFILES + "bad.yaml");

        assertThat(outcome.verdict()).isEqualTo(ProbeOutcome.Verdict.FAILED);
        assertThat(outcome.messages()).singleElement().asString()
            .contains("LockedReadRefreshProbe (C11.1) against fixture: every locking read of the repository refreshes the row under the lock")
            .contains("  - ai.kumbuka.guards.fixtures.lockedread.bad.repository.NoteRepository#lockedJpql: locks a row and answers what the persistence context holds, without a refresh under the lock")
            .contains("  - ai.kumbuka.guards.fixtures.lockedread.bad.repository.NoteRepository#lockedNative: locks a row")
            .contains("  - ai.kumbuka.guards.fixtures.lockedread.bad.repository.sub.SubRepository#lockedInSubpackage: locks a row")
            .contains("Answer the locked row through a refresh under the lock (underLock or EntityManager.refresh)")
            .doesNotContain("lockedAndRefreshed")
            .doesNotContain("#at:");
    }

    @Test
    void the_probe_is_green_against_the_sound_case() {
        ProbeOutcome outcome = ProbeRunner.run(LockedReadRefreshProbe.class, PROFILES + "good.yaml");

        assertThat(outcome.messages()).isEmpty();
        assertThat(outcome.verdict()).isEqualTo(ProbeOutcome.Verdict.PASSED);
        assertThat(outcome.testsRun()).isEqualTo(1);
    }

    @Test
    void the_probe_is_green_against_the_planted_defect_once_it_is_declared_with_a_reason() {
        ProbeOutcome outcome = ProbeRunner.run(LockedReadRefreshProbe.class, PROFILES + "bad-declared.yaml");

        assertThat(outcome.messages()).isEmpty();
        assertThat(outcome.verdict()).isEqualTo(ProbeOutcome.Verdict.PASSED);
    }
}
