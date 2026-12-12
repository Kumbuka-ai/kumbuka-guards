/*
 * Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
 * SPDX-License-Identifier: AGPL-3.0-only
 * This file is part of Kumbuka and is licensed under the GNU Affero
 * General Public License v3.0 only. See the LICENSE file in the
 * repository root for the full licence text.
 */
package ai.kumbuka.guards.fixtureservice;

import ai.kumbuka.guards.probes.isolation.TenancyCompletenessProbe;
import org.junit.jupiter.api.Test;
import org.testcontainers.junit.jupiter.Testcontainers;

/**
 * {@link TenancyCompletenessProbe} against the fixture service: red against a table without the tenant column and
 * without a policy
 * ({@code FIXTURE_DEFECT=table-unbound}), green against the sound service,
 * and red where the profile declares a departure the service no longer makes. Needs Docker; stands down without it.
 */
@Testcontainers(disabledWithoutDocker = true)
class TenancyCompletenessRedProofIT {

    @Test
    void red_against_table_unbound() {
        RedProof.red(TenancyCompletenessProbe.class, "profiles/table-unbound.yaml",
            "fixture.note_cache: it carries no column tenant_id",
            "fixture.note_cache");
    }

    @Test
    void green_against_the_sound_service() {
        RedProof.green(TenancyCompletenessProbe.class);
    }

    @Test
    void a_declared_departure_that_no_longer_exists_is_reported() {
        RedProof.declared(TenancyCompletenessProbe.class,
            "declares departures from TenancyCompletenessProbe that the service no longer makes");
    }
}
