/*
 * Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
 * SPDX-License-Identifier: AGPL-3.0-only
 * This file is part of Kumbuka and is licensed under the GNU Affero
 * General Public License v3.0 only. See the LICENSE file in the
 * repository root for the full licence text.
 */
package ai.kumbuka.guards.fixtureservice;

import ai.kumbuka.guards.harness.ProbeOutcome;
import ai.kumbuka.guards.probes.isolation.MigrationCallbackWitnessProbe;
import org.junit.jupiter.api.Test;
import org.testcontainers.junit.jupiter.Testcontainers;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * {@link MigrationCallbackWitnessProbe} against the fixture service: red against a callback that binds no tenant
 * before a migration
 * ({@code FIXTURE_DEFECT=callback-unbound}), each command found at the file of the migration it ran in, green
 * against the sound service, and red where the profile declares a departure for a target that is no file of a
 * migration line. Needs Docker; stands down without it.
 */
@Testcontainers(disabledWithoutDocker = true)
class MigrationCallbackWitnessRedProofIT {

    @Test
    void red_against_callback_unbound() {
        ProbeOutcome outcome = RedProof.red(MigrationCallbackWitnessProbe.class, "profiles/callback-unbound.yaml",
            "DDL commands of the migrations ran with app.tenant_id",
            "migrations");
        assertThat(outcome.messages()).as("the finding stands at the file of the migration it ran in")
            .anySatisfy(message -> assertThat(message)
                .contains("\n  - src/main/resources/db/migration/V1__create_note.sql: "));
    }

    @Test
    void green_against_the_sound_service() {
        RedProof.green(MigrationCallbackWitnessProbe.class);
    }

    @Test
    void a_declared_departure_is_reported_for_it_admits_none() {
        RedProof.admitsNone(MigrationCallbackWitnessProbe.class);
    }
}
