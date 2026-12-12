/*
 * Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
 * SPDX-License-Identifier: AGPL-3.0-only
 * This file is part of Kumbuka and is licensed under the GNU Affero
 * General Public License v3.0 only. See the LICENSE file in the
 * repository root for the full licence text.
 */
package ai.kumbuka.guards.fixtureservice;

import ai.kumbuka.guards.probes.isolation.MissingGrantProbe;
import org.junit.jupiter.api.Test;
import org.testcontainers.junit.jupiter.Testcontainers;

/**
 * {@link MissingGrantProbe} against the fixture service: red against a refused grant answered as nothing there
 * ({@code FIXTURE_DEFECT=grant-swallowed}), green against the sound service,
 * and red where the profile declares a departure. Needs Docker; stands down without it.
 */
@Testcontainers(disabledWithoutDocker = true)
class MissingGrantRedProofIT {

    @Test
    void red_against_grant_swallowed() {
        RedProof.red(MissingGrantProbe.class, "profiles/grant-swallowed.yaml",
            "REST list of the visible scope with the grants revoked: answered 200",
            "with the grants revoked");
    }

    @Test
    void green_against_the_sound_service() {
        RedProof.green(MissingGrantProbe.class);
    }

    @Test
    void a_declared_departure_is_reported_for_it_admits_none() {
        RedProof.admitsNone(MissingGrantProbe.class);
    }
}
