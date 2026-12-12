/*
 * Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
 * SPDX-License-Identifier: AGPL-3.0-only
 * This file is part of Kumbuka and is licensed under the GNU Affero
 * General Public License v3.0 only. See the LICENSE file in the
 * repository root for the full licence text.
 */
package ai.kumbuka.guards.fixtureservice;

import ai.kumbuka.guards.probes.isolation.ForeignTenantCursorProbe;
import org.junit.jupiter.api.Test;
import org.testcontainers.junit.jupiter.Testcontainers;

/**
 * {@link ForeignTenantCursorProbe} against the fixture service: red against a cursor that binds neither its tenant
 * nor its scope
 * ({@code FIXTURE_DEFECT=cursor-unbound}), green against the sound service,
 * and red where the profile declares a departure. Needs Docker; stands down without it.
 */
@Testcontainers(disabledWithoutDocker = true)
class ForeignTenantCursorRedProofIT {

    @Test
    void red_against_cursor_unbound() {
        RedProof.red(ForeignTenantCursorProbe.class, "profiles/cursor-unbound.yaml",
            "REST list on the service of the other tenant with a cursor of the tenant of the kit: answered 200",
            "with a cursor of the tenant of the kit");
    }

    @Test
    void green_against_the_sound_service() {
        RedProof.green(ForeignTenantCursorProbe.class);
    }

    @Test
    void a_declared_departure_is_reported_for_it_admits_none() {
        RedProof.admitsNone(ForeignTenantCursorProbe.class);
    }
}
