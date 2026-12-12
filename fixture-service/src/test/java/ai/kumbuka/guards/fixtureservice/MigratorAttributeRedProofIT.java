/*
 * Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
 * SPDX-License-Identifier: AGPL-3.0-only
 * This file is part of Kumbuka and is licensed under the GNU Affero
 * General Public License v3.0 only. See the LICENSE file in the
 * repository root for the full licence text.
 */
package ai.kumbuka.guards.fixtureservice;

import ai.kumbuka.guards.probes.isolation.MigratorAttributeProbe;
import org.junit.jupiter.api.Test;
import org.testcontainers.junit.jupiter.Testcontainers;

/**
 * {@link MigratorAttributeProbe} against the fixture service: red against a migrator carrying BYPASSRLS, left unchecked
 * ({@code FIXTURE_DEFECT=migrator-unchecked}) and against a view read with the rights of such a migrator ({@code
 * FIXTURE_DEFECT=view-definer}), green against the sound service,
 * and red where the profile declares a departure. Needs Docker; stands down without it.
 */
@Testcontainers(disabledWithoutDocker = true)
class MigratorAttributeRedProofIT {

    @Test
    void red_against_migrator_unchecked() {
        RedProof.red(MigratorAttributeProbe.class, "profiles/migrator-unchecked.yaml",
            "kumbuka-guards-probe-exempt-migrator.yaml",
            "migrator fixture_exempt_migrator: it migrated the schema as a role carrying BYPASSRLS",
            "fixture_exempt_migrator");
    }

    @Test
    void red_against_view_definer() {
        RedProof.red(MigratorAttributeProbe.class, "profiles/view-definer.yaml",
            "kumbuka-guards-probe-exempt-migrator.yaml",
            "fixture.note_summary: the view reads its base tables with the rights of its owner fixture_exempt_migrator",
            "fixture_exempt_migrator");
    }

    @Test
    void green_against_the_sound_service() {
        RedProof.green(MigratorAttributeProbe.class);
    }

    @Test
    void a_declared_departure_is_reported_for_it_admits_none() {
        RedProof.admitsNone(MigratorAttributeProbe.class);
    }
}
