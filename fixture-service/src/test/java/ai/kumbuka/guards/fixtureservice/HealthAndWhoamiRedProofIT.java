/*
 * Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
 * SPDX-License-Identifier: AGPL-3.0-only
 * This file is part of Kumbuka and is licensed under the GNU Affero
 * General Public License v3.0 only. See the LICENSE file in the
 * repository root for the full licence text.
 */
package ai.kumbuka.guards.fixtureservice;

import ai.kumbuka.guards.probes.wire.HealthAndWhoamiProbe;
import org.junit.jupiter.api.Test;
import org.testcontainers.junit.jupiter.Testcontainers;

/**
 * {@link HealthAndWhoamiProbe} against the fixture service: red against whoami answering without a token
 * ({@code FIXTURE_DEFECT=whoami-open}), green against the sound service, and red
 * where the profile declares a departure. Needs Docker; stands down without it.
 */
@Testcontainers(disabledWithoutDocker = true)
class HealthAndWhoamiRedProofIT {

    @Test
    void red_against_whoami_open() {
        RedProof.red(HealthAndWhoamiProbe.class, "profiles/whoami-open.yaml",
            "GET /api/whoami without a token: answered 200",
            "GET /api/whoami without a token");
    }

    @Test
    void green_against_the_sound_service() {
        RedProof.green(HealthAndWhoamiProbe.class);
    }

    @Test
    void a_declared_departure_is_reported_for_it_admits_none() {
        RedProof.admitsNone(HealthAndWhoamiProbe.class);
    }
}
