/*
 * Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
 * SPDX-License-Identifier: AGPL-3.0-only
 * This file is part of Kumbuka and is licensed under the GNU Affero
 * General Public License v3.0 only. See the LICENSE file in the
 * repository root for the full licence text.
 */
package ai.kumbuka.guards.probes.isolation;

import ai.kumbuka.guards.core.GuardProfile;
import ai.kumbuka.guards.core.GuardProfileExtension;
import ai.kumbuka.guards.probes.Environments;
import ai.kumbuka.guards.probes.ProbeFixture;
import ai.kumbuka.guards.probes.ServiceDatabase;
import ai.kumbuka.guards.probes.ServiceExtension;
import ai.kumbuka.guards.statics.Findings;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.util.List;

/**
 * The image migrates an empty database at its start and becomes ready, and
 * starts again on the database it migrated without changing it (C18.1, C18.2;
 * C24.1; ADR-0005 C2).
 *
 * <p>Against a database container of its own, holding nothing but what the
 * probe fixture's {@code database.before} lays down: the image becomes ready;
 * the migration history holds at least one versioned migration and no failed
 * one; every schema of {@code settings.Database.schemas} exists and is owned by
 * the role that installed the history. A second container of the image on the
 * same database becomes ready as well, and the history stands as the first
 * start left it: a start against a migrated database migrates nothing again.
 *
 * <p>It takes the probe fixture alone and starts the image itself, so that a
 * start that fails is its finding and not the failure of a shared start.
 * Admits no declared departure: every service starts this way.
 */
@Testcontainers(disabledWithoutDocker = true)
@ExtendWith({GuardProfileExtension.class, ServiceExtension.class})
public final class ColdStartProbe {

    @Test
    void the_image_migrates_an_empty_database_and_starts_again_on_it(GuardProfile profile, ProbeFixture fixture) {
        Findings findings = Findings.of(profile, ColdStartProbe.class, "C18.1");
        try (Environments.Attempt cold = Environments.attempt(profile, fixture, null)) {
            if (!cold.ready()) {
                findings.add("start against an empty database", "the image did not become ready: " + cold.failure());
            } else {
                ServiceDatabase database = cold.database();
                List<ServiceDatabase.HistoryRow> first = database.asSuperuser(database::historyRows);
                if (first.stream().noneMatch(row -> row.version() != null)) {
                    findings.add("migration history", "it holds no versioned migration after the start");
                }
                first.stream().filter(row -> !row.success()).forEach(row -> findings.add("migration history",
                    "the migration " + row.version() + " is recorded as failed"));
                database.asSuperuser(connection -> {
                    for (String schema : database.settings().schemas()) {
                        String owner = ServiceDatabase.schemaOwner(connection, schema).orElse(null);
                        if (owner == null) {
                            findings.add("schema " + schema, "the start left no such schema");
                        } else if (first.stream().noneMatch(row -> owner.equals(row.installedBy()))) {
                            findings.add("schema " + schema, "it is owned by " + owner + ", which installed no "
                                + "migration of the history");
                        }
                    }
                    return null;
                });
                try {
                    cold.service().again();
                    List<ServiceDatabase.HistoryRow> second = database.asSuperuser(database::historyRows);
                    if (!second.equals(first)) {
                        findings.add("start against the migrated database", "the history changed from " + first
                            + " to " + second);
                    }
                } catch (IllegalStateException e) {
                    findings.add("start against the migrated database", e.getMessage());
                }
            }
        }
        findings.assertNoneAdmittingNoDeparture("the image migrates an empty database at its start, becomes ready, "
                + "and starts again on it without migrating anything again",
            "Let the image create its schemas and migrate them at start under its migrator, and keep every "
                + "migration applicable to an empty database (C18.1, C18.2).");
    }
}
