/*
 * Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
 * SPDX-License-Identifier: AGPL-3.0-only
 * This file is part of Kumbuka and is licensed under the GNU Affero
 * General Public License v3.0 only. See the LICENSE file in the
 * repository root for the full licence text.
 */
package ai.kumbuka.guards.fixtureservice;

import ai.kumbuka.guards.probes.isolation.ServiceRoleConformanceProbe;
import org.junit.jupiter.api.Test;
import org.testcontainers.junit.jupiter.Testcontainers;

/**
 * {@link ServiceRoleConformanceProbe} against the fixture service: red against the pool connecting as the migrator
 * ({@code FIXTURE_DEFECT=runtime-owner}), green against the sound service,
 * and red where the profile declares a departure. Needs Docker; stands down without it.
 */
@Testcontainers(disabledWithoutDocker = true)
class ServiceRoleConformanceRedProofIT {

    @Test
    void red_against_runtime_owner() {
        RedProof.red(ServiceRoleConformanceProbe.class, "profiles/runtime-owner.yaml",
            "runtime role fixture_migrator: the service's sessions run under the role that migrated its schema",
            "runtime role fixture_migrator");
    }

    @Test
    void green_against_the_sound_service() {
        RedProof.green(ServiceRoleConformanceProbe.class);
    }

    @Test
    void a_declared_departure_is_reported_for_it_admits_none() {
        RedProof.admitsNone(ServiceRoleConformanceProbe.class);
    }
}
