/*
 * Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
 * SPDX-License-Identifier: AGPL-3.0-only
 * This file is part of Kumbuka and is licensed under the GNU Affero
 * General Public License v3.0 only. See the LICENSE file in the
 * repository root for the full licence text.
 */
package ai.kumbuka.guards.fixtureservice;

import ai.kumbuka.guards.probes.wire.NullIsAbsentProbe;
import org.junit.jupiter.api.Test;
import org.testcontainers.junit.jupiter.Testcontainers;

/**
 * {@link NullIsAbsentProbe} against the fixture service: red against a null member under fields that clears the field
 * ({@code FIXTURE_DEFECT=null-clears}), green against the sound service, and red
 * where the profile declares a departure. Needs Docker; stands down without it.
 */
@Testcontainers(disabledWithoutDocker = true)
class NullIsAbsentRedProofIT {

    @Test
    void red_against_null_clears() {
        RedProof.red(NullIsAbsentProbe.class, "profiles/null-clears.yaml",
            "MCP update with fields.title sent as null: answered {reason=ARGUMENT_INVALID",
            "fields.title sent as null");
    }

    @Test
    void green_against_the_sound_service() {
        RedProof.green(NullIsAbsentProbe.class);
    }

    @Test
    void a_declared_departure_is_reported_for_it_admits_none() {
        RedProof.admitsNone(NullIsAbsentProbe.class);
    }
}
