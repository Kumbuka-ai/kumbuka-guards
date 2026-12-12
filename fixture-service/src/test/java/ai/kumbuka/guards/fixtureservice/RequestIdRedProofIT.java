/*
 * Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
 * SPDX-License-Identifier: AGPL-3.0-only
 * This file is part of Kumbuka and is licensed under the GNU Affero
 * General Public License v3.0 only. See the LICENSE file in the
 * repository root for the full licence text.
 */
package ai.kumbuka.guards.fixtureservice;

import ai.kumbuka.guards.probes.wire.RequestIdProbe;
import org.junit.jupiter.api.Test;
import org.testcontainers.junit.jupiter.Testcontainers;

/**
 * {@link RequestIdProbe} against the fixture service: red against a request id that is no UUID adopted
 * ({@code FIXTURE_DEFECT=request-id}), green against the sound service, and red
 * where the profile declares a departure. Needs Docker; stands down without it.
 */
@Testcontainers(disabledWithoutDocker = true)
class RequestIdRedProofIT {

    @Test
    void red_against_request_id() {
        RedProof.red(RequestIdProbe.class, "profiles/request-id.yaml",
            "REST list with the request id 'zzprobe7781': returned zzprobe7781 where a fresh UUID is due",
            "REST list with the request id");
    }

    @Test
    void green_against_the_sound_service() {
        RedProof.green(RequestIdProbe.class);
    }

    @Test
    void a_declared_departure_is_reported_for_it_admits_none() {
        RedProof.admitsNone(RequestIdProbe.class);
    }
}
