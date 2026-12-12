/*
 * Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
 * SPDX-License-Identifier: AGPL-3.0-only
 * This file is part of Kumbuka and is licensed under the GNU Affero
 * General Public License v3.0 only. See the LICENSE file in the
 * repository root for the full licence text.
 */
package ai.kumbuka.guards.fixtureservice;

import ai.kumbuka.guards.probes.isolation.ReadOnlySurfaceHeaderProbe;
import org.junit.jupiter.api.Test;
import org.testcontainers.junit.jupiter.Testcontainers;

/**
 * {@link ReadOnlySurfaceHeaderProbe} against the fixture service: red against the read-only permission left unchecked
 * under Kumbuka-Surface: assistant
 * ({@code FIXTURE_DEFECT=read-only-header}), green against the sound service,
 * and red where the profile declares a departure. Needs Docker; stands down without it.
 */
@Testcontainers(disabledWithoutDocker = true)
class ReadOnlySurfaceHeaderRedProofIT {

    @Test
    void red_against_read_only_header() {
        RedProof.red(ReadOnlySurfaceHeaderProbe.class, "profiles/read-only-header.yaml",
            "REST create by the reader under the header: answered 201",
            "the reader");
    }

    @Test
    void green_against_the_sound_service() {
        RedProof.green(ReadOnlySurfaceHeaderProbe.class);
    }

    @Test
    void a_declared_departure_is_reported_for_it_admits_none() {
        RedProof.admitsNone(ReadOnlySurfaceHeaderProbe.class);
    }
}
