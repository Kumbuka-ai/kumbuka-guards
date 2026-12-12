/*
 * Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
 * SPDX-License-Identifier: AGPL-3.0-only
 * This file is part of Kumbuka and is licensed under the GNU Affero
 * General Public License v3.0 only. See the LICENSE file in the
 * repository root for the full licence text.
 */
package ai.kumbuka.guards.fixtureservice;

import ai.kumbuka.guards.probes.isolation.ServiceRolePrivilegeProbe;
import org.junit.jupiter.api.Test;
import org.testcontainers.junit.jupiter.Testcontainers;

/**
 * {@link ServiceRolePrivilegeProbe} against the fixture service: red against TRUNCATE granted on the notes beside
 * what the service needs
 * ({@code FIXTURE_DEFECT=grant-excess}), green against the sound service,
 * and red where the profile declares a departure. Needs Docker; stands down without it.
 */
@Testcontainers(disabledWithoutDocker = true)
class ServiceRolePrivilegeRedProofIT {

    @Test
    void red_against_grant_excess() {
        RedProof.red(ServiceRolePrivilegeProbe.class, "profiles/grant-excess.yaml",
            "fixture.note: the runtime role kumbuka_fixture holds [TRUNCATE]",
            "fixture.note");
    }

    @Test
    void green_against_the_sound_service() {
        RedProof.green(ServiceRolePrivilegeProbe.class);
    }

    @Test
    void a_declared_departure_is_reported_for_it_admits_none() {
        RedProof.admitsNone(ServiceRolePrivilegeProbe.class);
    }
}
