/*
 * Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
 * SPDX-License-Identifier: AGPL-3.0-only
 * This file is part of Kumbuka and is licensed under the GNU Affero
 * General Public License v3.0 only. See the LICENSE file in the
 * repository root for the full licence text.
 */
package ai.kumbuka.guards.fixtureservice;

import ai.kumbuka.guards.probes.isolation.FailClosedProbe;
import org.junit.jupiter.api.Test;
import org.testcontainers.junit.jupiter.Testcontainers;

/**
 * {@link FailClosedProbe} against the fixture service: red against a policy that lets a session without a binding
 * read every note
 * ({@code FIXTURE_DEFECT=binding-open}), green against the sound service,
 * and red where the profile declares a departure the service no longer makes. Needs Docker; stands down without it.
 */
@Testcontainers(disabledWithoutDocker = true)
class FailClosedRedProofIT {

    @Test
    void red_against_binding_open() {
        RedProof.red(FailClosedProbe.class, "profiles/binding-open.yaml",
            "fixture.note: the runtime role kumbuka_fixture sees",
            "fixture.note");
    }

    @Test
    void green_against_the_sound_service() {
        RedProof.green(FailClosedProbe.class);
    }

    @Test
    void a_declared_departure_that_no_longer_exists_is_reported() {
        RedProof.declared(FailClosedProbe.class,
            "declares departures from FailClosedProbe that the service no longer makes");
    }
}
