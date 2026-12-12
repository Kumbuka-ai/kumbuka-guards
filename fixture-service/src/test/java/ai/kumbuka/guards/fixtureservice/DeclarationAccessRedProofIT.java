/*
 * Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
 * SPDX-License-Identifier: AGPL-3.0-only
 * This file is part of Kumbuka and is licensed under the GNU Affero
 * General Public License v3.0 only. See the LICENSE file in the
 * repository root for the full licence text.
 */
package ai.kumbuka.guards.fixtureservice;

import ai.kumbuka.guards.probes.wire.DeclarationAccessProbe;
import org.junit.jupiter.api.Test;
import org.testcontainers.junit.jupiter.Testcontainers;

/**
 * {@link DeclarationAccessProbe} against the fixture service: red against an ETag that is not the declaration's version
 * ({@code FIXTURE_DEFECT=declaration-etag}), green against the sound service, and red
 * where the profile declares a departure. Needs Docker; stands down without it.
 */
@Testcontainers(disabledWithoutDocker = true)
class DeclarationAccessRedProofIT {

    @Test
    void red_against_declaration_etag() {
        RedProof.red(DeclarationAccessProbe.class, "profiles/declaration-etag.yaml",
            "GET /api/declaration ETag: is \"sha256:0000",
            "ETag");
    }

    @Test
    void green_against_the_sound_service() {
        RedProof.green(DeclarationAccessProbe.class);
    }

    @Test
    void a_departure_from_a_path_it_no_longer_serves_is_reported() {
        RedProof.declared(DeclarationAccessProbe.class, "The profile declares departures from DeclarationAccessProbe that the service no longer makes");
    }
}
