/*
 * Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
 * SPDX-License-Identifier: AGPL-3.0-only
 * This file is part of Kumbuka and is licensed under the GNU Affero
 * General Public License v3.0 only. See the LICENSE file in the
 * repository root for the full licence text.
 */
package ai.kumbuka.guards.fixtureservice;

import ai.kumbuka.guards.probes.wire.SerialisationProbe;
import org.junit.jupiter.api.Test;
import org.testcontainers.junit.jupiter.Testcontainers;

/**
 * {@link SerialisationProbe} against the fixture service: red against a field without a value written as null
 * ({@code FIXTURE_DEFECT=nulls}), green against the sound service, and red
 * where the profile declares a departure. Needs Docker; stands down without it.
 */
@Testcontainers(disabledWithoutDocker = true)
class SerialisationRedProofIT {

    @Test
    void red_against_nulls() {
        RedProof.red(SerialisationProbe.class, "profiles/nulls.yaml",
            "REST read $.fields.body: is null; a member without a value is absent (C7.2)",
            "fields.body: is null");
    }

    @Test
    void green_against_the_sound_service() {
        RedProof.green(SerialisationProbe.class);
    }

    @Test
    void a_declared_departure_is_reported_for_it_admits_none() {
        RedProof.admitsNone(SerialisationProbe.class);
    }
}
