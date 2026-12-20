/*
 * Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
 * SPDX-License-Identifier: AGPL-3.0-only
 * This file is part of Kumbuka and is licensed under the GNU Affero
 * General Public License v3.0 only. See the LICENSE file in the
 * repository root for the full licence text.
 */
package ai.kumbuka.guards.fixtureservice;

import ai.kumbuka.guards.probes.wire.NotFoundIdentityProbe;
import org.junit.jupiter.api.Test;
import org.testcontainers.junit.jupiter.Testcontainers;

/**
 * {@link NotFoundIdentityProbe} against the fixture service: red against NOT_FOUND with data for a scope the caller cannot see
 * ({@code FIXTURE_DEFECT=not-found-data}), green against the sound service, and red
 * where the profile declares a departure. Needs Docker; stands down without it.
 */
@Testcontainers(disabledWithoutDocker = true)
class NotFoundIdentityRedProofIT {

    /** The probe fixture that puts the path no route carries two segments below an object. */
    private static final String DEPTH_TWO = "kumbuka-guards-probe-unrouted-depth.yaml";

    @Test
    void red_against_not_found_data() {
        RedProof.red(NotFoundIdentityProbe.class, "profiles/not-found-data.yaml",
            "REST read of the invisible address: answered 404",
            "data");
    }

    @Test
    void green_against_the_sound_service() {
        RedProof.green(NotFoundIdentityProbe.class);
    }

    // The fixture service routes nothing below an object at any depth, so this case shows only that depth 2
    // changes nothing here; that the probe uses the depth is shown by UnroutedDepthTest alone.
    @Test
    void green_against_the_sound_service_with_an_unrouted_depth_of_two() {
        RedProof.green(NotFoundIdentityProbe.class, DEPTH_TWO);
    }

    // The fixture service routes nothing below an object at any depth, so this case shows only that the red proof
    // stays red with depth 2; that the probe uses the depth is shown by UnroutedDepthTest alone.
    @Test
    void red_against_its_defect_with_an_unrouted_depth_of_two() {
        RedProof.red(NotFoundIdentityProbe.class, "profiles/not-found-data.yaml", DEPTH_TWO,
            "REST read of the invisible address: answered 404",
            "data");
    }

    @Test
    void a_declared_departure_is_reported_for_it_admits_none() {
        RedProof.admitsNone(NotFoundIdentityProbe.class);
    }
}
