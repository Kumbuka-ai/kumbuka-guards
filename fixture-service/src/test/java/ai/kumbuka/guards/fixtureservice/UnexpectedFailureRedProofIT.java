/*
 * Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
 * SPDX-License-Identifier: AGPL-3.0-only
 * This file is part of Kumbuka and is licensed under the GNU Affero
 * General Public License v3.0 only. See the LICENSE file in the
 * repository root for the full licence text.
 */
package ai.kumbuka.guards.fixtureservice;

import ai.kumbuka.guards.probes.wire.UnexpectedFailureProbe;
import org.junit.jupiter.api.Test;
import org.testcontainers.junit.jupiter.Testcontainers;

/**
 * {@link UnexpectedFailureProbe} against the fixture service: red against an unexpected failure answered without its reference
 * ({@code FIXTURE_DEFECT=failure-reference}), green against the sound service, and red
 * where the profile declares a departure. Needs Docker; stands down without it.
 */
@Testcontainers(disabledWithoutDocker = true)
class UnexpectedFailureRedProofIT {

    @Test
    void red_against_failure_reference() {
        RedProof.red(UnexpectedFailureProbe.class, "profiles/failure-reference.yaml",
            "REST read with the database gone: answered 500",
            "data.reference");
    }

    @Test
    void green_against_the_sound_service() {
        RedProof.green(UnexpectedFailureProbe.class);
    }

    @Test
    void a_declared_departure_is_reported_for_it_admits_none() {
        RedProof.admitsNone(UnexpectedFailureProbe.class);
    }
}
