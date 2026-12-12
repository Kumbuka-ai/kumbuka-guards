/*
 * Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
 * SPDX-License-Identifier: AGPL-3.0-only
 * This file is part of Kumbuka and is licensed under the GNU Affero
 * General Public License v3.0 only. See the LICENSE file in the
 * repository root for the full licence text.
 */
package ai.kumbuka.guards.fixtureservice;

import ai.kumbuka.guards.probes.isolation.RowLevelSecurityProbe;
import org.junit.jupiter.api.Test;
import org.testcontainers.junit.jupiter.Testcontainers;

/**
 * {@link RowLevelSecurityProbe} against the fixture service: red against row level security on the notes enabled and
 * not forced
 * ({@code FIXTURE_DEFECT=rls-not-forced}), green against the sound service,
 * and red where the profile declares a departure the service no longer makes. Needs Docker; stands down without it.
 */
@Testcontainers(disabledWithoutDocker = true)
class RowLevelSecurityRedProofIT {

    @Test
    void red_against_rls_not_forced() {
        RedProof.red(RowLevelSecurityProbe.class, "profiles/rls-not-forced.yaml",
            "fixture.note: row level security is not enabled",
            "fixture.note");
    }

    @Test
    void green_against_the_sound_service() {
        RedProof.green(RowLevelSecurityProbe.class);
    }

    @Test
    void a_declared_departure_that_no_longer_exists_is_reported() {
        RedProof.declared(RowLevelSecurityProbe.class,
            "declares departures from RowLevelSecurityProbe that the service no longer makes");
    }
}
