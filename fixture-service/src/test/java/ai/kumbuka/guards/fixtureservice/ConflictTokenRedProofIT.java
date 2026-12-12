/*
 * Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
 * SPDX-License-Identifier: AGPL-3.0-only
 * This file is part of Kumbuka and is licensed under the GNU Affero
 * General Public License v3.0 only. See the LICENSE file in the
 * repository root for the full licence text.
 */
package ai.kumbuka.guards.fixtureservice;

import ai.kumbuka.guards.probes.wire.ConflictTokenProbe;
import org.junit.jupiter.api.Test;
import org.testcontainers.junit.jupiter.Testcontainers;

/**
 * {@link ConflictTokenProbe} against the fixture service: red against a stale conflict token accepted
 * ({@code FIXTURE_DEFECT=token-unchecked}), green against the sound service, and red
 * where the profile declares a departure. Needs Docker; stands down without it.
 */
@Testcontainers(disabledWithoutDocker = true)
class ConflictTokenRedProofIT {

    @Test
    void red_against_token_unchecked() {
        RedProof.red(ConflictTokenProbe.class, "profiles/token-unchecked.yaml",
            "REST update under a token no longer the object's: answered 200",
            "under a token no longer the object's");
    }

    @Test
    void green_against_the_sound_service() {
        RedProof.green(ConflictTokenProbe.class);
    }

    @Test
    void a_declared_departure_is_reported_for_it_admits_none() {
        RedProof.admitsNone(ConflictTokenProbe.class);
    }
}
