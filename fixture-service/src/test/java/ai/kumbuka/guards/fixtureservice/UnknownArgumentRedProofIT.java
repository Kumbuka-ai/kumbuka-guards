/*
 * Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
 * SPDX-License-Identifier: AGPL-3.0-only
 * This file is part of Kumbuka and is licensed under the GNU Affero
 * General Public License v3.0 only. See the LICENSE file in the
 * repository root for the full licence text.
 */
package ai.kumbuka.guards.fixtureservice;

import ai.kumbuka.guards.probes.wire.UnknownArgumentProbe;
import org.junit.jupiter.api.Test;
import org.testcontainers.junit.jupiter.Testcontainers;

/**
 * {@link UnknownArgumentProbe} against the fixture service: red against an undeclared member under fields dropped silently
 * ({@code FIXTURE_DEFECT=unknown-dropped}), green against the sound service, and red
 * where the profile declares a departure. Needs Docker; stands down without it.
 */
@Testcontainers(disabledWithoutDocker = true)
class UnknownArgumentRedProofIT {

    @Test
    void red_against_unknown_dropped() {
        RedProof.red(UnknownArgumentProbe.class, "profiles/unknown-dropped.yaml",
            "MCP fixture_create with an undeclared member inside fields: answered 200",
            "undeclared member inside");
    }

    @Test
    void green_against_the_sound_service() {
        RedProof.green(UnknownArgumentProbe.class);
    }

    @Test
    void a_declared_departure_is_reported_for_it_admits_none() {
        RedProof.admitsNone(UnknownArgumentProbe.class);
    }
}
