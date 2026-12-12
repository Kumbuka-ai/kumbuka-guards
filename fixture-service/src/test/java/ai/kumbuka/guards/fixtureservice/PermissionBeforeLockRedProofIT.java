/*
 * Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
 * SPDX-License-Identifier: AGPL-3.0-only
 * This file is part of Kumbuka and is licensed under the GNU Affero
 * General Public License v3.0 only. See the LICENSE file in the
 * repository root for the full licence text.
 */
package ai.kumbuka.guards.fixtureservice;

import ai.kumbuka.guards.probes.isolation.PermissionBeforeLockProbe;
import org.junit.jupiter.api.Test;
import org.testcontainers.junit.jupiter.Testcontainers;

/**
 * {@link PermissionBeforeLockProbe} against the fixture service: red against the lock decided before the permission
 * ({@code FIXTURE_DEFECT=lock-first}), green against the sound service,
 * and red where the profile declares a departure. Needs Docker; stands down without it.
 */
@Testcontainers(disabledWithoutDocker = true)
class PermissionBeforeLockRedProofIT {

    @Test
    void red_against_lock_first() {
        RedProof.red(PermissionBeforeLockProbe.class, "profiles/lock-first.yaml",
            "REST create by the reader in the locked scope: answered 409",
            "by the reader");
    }

    @Test
    void green_against_the_sound_service() {
        RedProof.green(PermissionBeforeLockProbe.class);
    }

    @Test
    void a_declared_departure_is_reported_for_it_admits_none() {
        RedProof.admitsNone(PermissionBeforeLockProbe.class);
    }
}
