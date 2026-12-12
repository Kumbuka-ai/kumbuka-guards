/*
 * Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
 * SPDX-License-Identifier: AGPL-3.0-only
 * This file is part of Kumbuka and is licensed under the GNU Affero
 * General Public License v3.0 only. See the LICENSE file in the
 * repository root for the full licence text.
 */
package ai.kumbuka.guards.fixtureservice;

import ai.kumbuka.guards.probes.wire.CheckOrderConformanceProbe;
import org.junit.jupiter.api.Test;
import org.testcontainers.junit.jupiter.Testcontainers;

/**
 * {@link CheckOrderConformanceProbe} against the fixture service: red against the conflict token decided before the scope's visibility
 * ({@code FIXTURE_DEFECT=check-order}), green against the sound service, and red
 * where the profile declares a departure. Needs Docker; stands down without it.
 */
@Testcontainers(disabledWithoutDocker = true)
class CheckOrderConformanceRedProofIT {

    @Test
    void red_against_check_order() {
        RedProof.red(CheckOrderConformanceProbe.class, "profiles/check-order.yaml",
            "REST update of the invisible object without a conflict token: answered 428",
            "without a conflict token: answered");
    }

    @Test
    void green_against_the_sound_service() {
        RedProof.green(CheckOrderConformanceProbe.class);
    }

    @Test
    void a_declared_departure_is_reported_for_it_admits_none() {
        RedProof.admitsNone(CheckOrderConformanceProbe.class);
    }
}
