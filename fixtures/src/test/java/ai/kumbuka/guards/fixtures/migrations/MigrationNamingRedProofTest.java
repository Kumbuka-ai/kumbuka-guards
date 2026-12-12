/*
 * Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
 * SPDX-License-Identifier: AGPL-3.0-only
 * This file is part of Kumbuka and is licensed under the GNU Affero
 * General Public License v3.0 only. See the LICENSE file in the
 * repository root for the full licence text.
 */
package ai.kumbuka.guards.fixtures.migrations;

import ai.kumbuka.guards.harness.ProbeOutcome;
import ai.kumbuka.guards.harness.ProbeRunner;
import ai.kumbuka.guards.statics.migrations.MigrationNamingProbe;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The red proof of {@link MigrationNamingProbe}: red against a file name out of form, names against their table given and renamed, and a callback nobody registered; green against the sound case, where a name given against the rule is renamed by a step, an index dropped again and a foreign key dropped with its column; green against the planted defects once they are declared.
 */
class MigrationNamingRedProofTest {

    private static final String PROFILES = "ai/kumbuka/guards/fixtures/migrations/";

    @Test
    void the_probe_is_red_against_the_planted_defect() {
        ProbeOutcome outcome = ProbeRunner.run(MigrationNamingProbe.class, PROFILES + "bad.yaml");

        assertThat(outcome.verdict()).isEqualTo(ProbeOutcome.Verdict.FAILED);
        assertThat(outcome.messages()).singleElement().asString()
            .contains("MigrationNamingProbe (C18.1, C18.3) against fixture: every migration has the versioned form")
            .contains("  - V2__Rename-Things.sql: is not V<n>__<snake_case>.sql nor V<n>_<m>__<snake_case>.sql")
            .contains("  - note_once: a unique constraint of note is named uq_note_... (V1)")
            .contains("  - fk_note_owner: a foreign key of note to task is named fk_note_task... (V1)")
            .contains("  - note_owner: an index of note is named idx_note_... (V1)")
            .contains("  - note_positive: a check of note is named ck_note_... (V2)")
            .contains("  - note_owner_index: an index of note is named idx_note_... (V2)")
            .contains("  - ai.kumbuka.guards.fixtures.migrations.bad.tenancy.TenantMigrationCallback registration: is not named in quarkus.flyway.callbacks")
            .doesNotContain("ck_task_positive")
            .doesNotContain("commented_out")
            .doesNotContain("idx_note_owner_ok")
            .doesNotContain("TenantMigrationCallback: is absent");
    }

    @Test
    void the_probe_is_green_against_the_sound_case() {
        ProbeOutcome outcome = ProbeRunner.run(MigrationNamingProbe.class, PROFILES + "good.yaml");

        assertThat(outcome.messages()).isEmpty();
        assertThat(outcome.verdict()).isEqualTo(ProbeOutcome.Verdict.PASSED);
        assertThat(outcome.testsRun()).isEqualTo(1);
    }

    @Test
    void the_probe_is_green_against_the_planted_defect_once_it_is_declared_with_a_reason() {
        ProbeOutcome outcome = ProbeRunner.run(MigrationNamingProbe.class, PROFILES + "bad-declared.yaml");

        assertThat(outcome.messages()).isEmpty();
        assertThat(outcome.verdict()).isEqualTo(ProbeOutcome.Verdict.PASSED);
    }
}
