/*
 * Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
 * SPDX-License-Identifier: AGPL-3.0-only
 * This file is part of Kumbuka and is licensed under the GNU Affero
 * General Public License v3.0 only. See the LICENSE file in the
 * repository root for the full licence text.
 */
package ai.kumbuka.guards.fixtureservice;

import ai.kumbuka.guards.probes.isolation.PermissionRefusalProbe;
import org.junit.jupiter.api.Test;
import org.testcontainers.junit.jupiter.Testcontainers;

/**
 * {@link PermissionRefusalProbe} against the fixture service: red against a caller with read permissions only refused
 * with ROLE_INSUFFICIENT
 * ({@code FIXTURE_DEFECT=refusal-code}), green against the sound service,
 * and red where the profile declares a departure. Needs Docker; stands down without it.
 */
@Testcontainers(disabledWithoutDocker = true)
class PermissionRefusalRedProofIT {

    @Test
    void red_against_refusal_code() {
        RedProof.red(PermissionRefusalProbe.class, "profiles/refusal-code.yaml",
            "REST create by the reader: answered 403",
            "by the reader");
    }

    @Test
    void green_against_the_sound_service() {
        RedProof.green(PermissionRefusalProbe.class);
    }

    @Test
    void a_declared_departure_is_reported_for_it_admits_none() {
        RedProof.admitsNone(PermissionRefusalProbe.class);
    }
}
