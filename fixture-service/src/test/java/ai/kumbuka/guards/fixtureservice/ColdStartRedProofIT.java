/*
 * Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
 * SPDX-License-Identifier: AGPL-3.0-only
 * This file is part of Kumbuka and is licensed under the GNU Affero
 * General Public License v3.0 only. See the LICENSE file in the
 * repository root for the full licence text.
 */
package ai.kumbuka.guards.fixtureservice;

import ai.kumbuka.guards.probes.isolation.ColdStartProbe;
import org.junit.jupiter.api.Test;
import org.testcontainers.junit.jupiter.Testcontainers;

/**
 * {@link ColdStartProbe} against the fixture service: red against a migration that does not create its schema
 * ({@code FIXTURE_DEFECT=cold-start}), green against the sound service,
 * and red where the profile declares a departure. Needs Docker; stands down without it.
 */
@Testcontainers(disabledWithoutDocker = true)
class ColdStartRedProofIT {

    @Test
    void red_against_cold_start() {
        RedProof.red(ColdStartProbe.class, "profiles/cold-start.yaml",
            "start against an empty database: the image did not become ready",
            "start against an empty database");
    }

    @Test
    void green_against_the_sound_service() {
        RedProof.green(ColdStartProbe.class);
    }

    @Test
    void a_declared_departure_is_reported_for_it_admits_none() {
        RedProof.admitsNone(ColdStartProbe.class);
    }
}
