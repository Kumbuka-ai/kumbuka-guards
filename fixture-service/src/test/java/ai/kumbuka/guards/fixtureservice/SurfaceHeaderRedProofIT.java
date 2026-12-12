/*
 * Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
 * SPDX-License-Identifier: AGPL-3.0-only
 * This file is part of Kumbuka and is licensed under the GNU Affero
 * General Public License v3.0 only. See the LICENSE file in the
 * repository root for the full licence text.
 */
package ai.kumbuka.guards.fixtureservice;

import ai.kumbuka.guards.probes.wire.SurfaceHeaderProbe;
import org.junit.jupiter.api.Test;
import org.testcontainers.junit.jupiter.Testcontainers;

/**
 * {@link SurfaceHeaderProbe} against the fixture service: red against an unknown value of Kumbuka-Surface ignored
 * ({@code FIXTURE_DEFECT=surface-header}), green against the sound service, and red
 * where the profile declares a departure. Needs Docker; stands down without it.
 */
@Testcontainers(disabledWithoutDocker = true)
class SurfaceHeaderRedProofIT {

    @Test
    void red_against_surface_header() {
        RedProof.red(SurfaceHeaderProbe.class, "profiles/surface-header.yaml",
            "REST create under Kumbuka-Surface: 'mcp': answered 201",
            "HEADER_INVALID 400");
    }

    @Test
    void green_against_the_sound_service() {
        RedProof.green(SurfaceHeaderProbe.class);
    }

    @Test
    void a_declared_departure_is_reported_for_it_admits_none() {
        RedProof.admitsNone(SurfaceHeaderProbe.class);
    }
}
