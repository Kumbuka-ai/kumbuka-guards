/*
 * Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
 * SPDX-License-Identifier: AGPL-3.0-only
 * This file is part of Kumbuka and is licensed under the GNU Affero
 * General Public License v3.0 only. See the LICENSE file in the
 * repository root for the full licence text.
 */
package ai.kumbuka.guards.fixtureservice;

import ai.kumbuka.guards.probes.isolation.ScopeIsolationProbe;
import org.junit.jupiter.api.Test;
import org.testcontainers.junit.jupiter.Testcontainers;

/**
 * {@link ScopeIsolationProbe} against the fixture service: red against a scope visible to every member of the tenant,
 * granted or not
 * ({@code FIXTURE_DEFECT=scope-open}), green against the sound service,
 * and red where the profile declares a departure. Needs Docker; stands down without it.
 */
@Testcontainers(disabledWithoutDocker = true)
class ScopeIsolationRedProofIT {

    @Test
    void red_against_scope_open() {
        RedProof.red(ScopeIsolationProbe.class, "profiles/scope-open.yaml",
            "REST read of the object by a member without a grant: answered 200",
            "without a grant");
    }

    @Test
    void green_against_the_sound_service() {
        RedProof.green(ScopeIsolationProbe.class);
    }

    @Test
    void a_declared_departure_is_reported_for_it_admits_none() {
        RedProof.admitsNone(ScopeIsolationProbe.class);
    }
}
