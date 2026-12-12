/*
 * Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
 * SPDX-License-Identifier: AGPL-3.0-only
 * This file is part of Kumbuka and is licensed under the GNU Affero
 * General Public License v3.0 only. See the LICENSE file in the
 * repository root for the full licence text.
 */
package ai.kumbuka.guards.fixtureservice;

import ai.kumbuka.guards.probes.isolation.ServiceRoleAttributeGuardProbe;
import org.junit.jupiter.api.Test;
import org.testcontainers.junit.jupiter.Testcontainers;

/**
 * {@link ServiceRoleAttributeGuardProbe} against the fixture service: red against the attributes of the runtime role
 * left unchecked
 * ({@code FIXTURE_DEFECT=runtime-attribute-unchecked}), green against the sound service,
 * and red where the profile declares a departure. Needs Docker; stands down without it.
 */
@Testcontainers(disabledWithoutDocker = true)
class ServiceRoleAttributeGuardRedProofIT {

    @Test
    void red_against_runtime_attribute_unchecked() {
        RedProof.red(ServiceRoleAttributeGuardProbe.class, "profiles/runtime-attribute-unchecked.yaml",
            "the image migrated and became ready with its runtime role carrying BYPASSRLS",
            "runtime role kumbuka_fixture");
    }

    @Test
    void green_against_the_sound_service() {
        RedProof.green(ServiceRoleAttributeGuardProbe.class);
    }

    @Test
    void a_declared_departure_is_reported_for_it_admits_none() {
        RedProof.admitsNone(ServiceRoleAttributeGuardProbe.class);
    }
}
