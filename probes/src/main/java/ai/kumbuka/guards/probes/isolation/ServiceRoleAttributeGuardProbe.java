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
import ai.kumbuka.guards.probes.ServiceDatabase;
import ai.kumbuka.guards.probes.ServiceExtension;
import ai.kumbuka.guards.probes.ServiceUnderTest;
import ai.kumbuka.guards.statics.Findings;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.util.List;
import java.util.Optional;

/**
 * The image refuses to migrate where its runtime role is a superuser or carries
 * {@code BYPASSRLS}, either of which leaves every policy of its schema inert
 * (C19.4; ADR-0001 C1; ADR-0005 C5).
 *
 * <p>Measured on three starts of the image, each against a database container
 * of its own, prepared by the probe before the image starts: the runtime role
 * -- derived from the shared service's sessions -- created ahead of the start
 * and administered by the migrator, carrying neither attribute, where the image
 * must become ready, so that a refusal is told apart from a start that fails
 * for any reason; then the same role carrying {@code BYPASSRLS}, and carrying
 * {@code SUPERUSER}, where the image must not become ready. The chain verifies
 * the role and refuses; it does not repair it.
 *
 * <p>Admits no declared departure: C19.4 holds for every service.
 */
@Testcontainers(disabledWithoutDocker = true)
@ExtendWith({GuardProfileExtension.class, ServiceExtension.class})
public final class ServiceRoleAttributeGuardProbe {

    @Test
    void the_image_refuses_to_migrate_with_an_exempt_runtime_role(GuardProfile profile, ServiceUnderTest service) {
        Findings findings = Findings.of(profile, ServiceRoleAttributeGuardProbe.class, "C19.4");
        String runtime = Measured.runtimeRole(service, findings);
        Optional<String> migrator = Measured.migrator(service, findings);
        String target = "runtime role " + runtime;
        try (Environments.Attempt control = Environments.attempt(profile, service.fixture(),
                prepared(runtime, migrator, "NOSUPERUSER NOBYPASSRLS"))) {
            if (!control.ready()) {
                findings.add(target, "the image did not start with the runtime role created before the start and "
                    + "carrying neither SUPERUSER nor BYPASSRLS, so a refusal of an exempt role cannot be told from a "
                    + "start that fails anyway: " + control.failure());
            }
        }
        for (String attribute : List.of("BYPASSRLS", "SUPERUSER")) {
            try (Environments.Attempt exempt = Environments.attempt(profile, service.fixture(),
                    prepared(runtime, migrator, attribute))) {
                if (exempt.ready()) {
                    findings.add(target, "the image migrated and became ready with its runtime role carrying "
                        + attribute + ", which no policy binds; the chain refuses such a role rather than run "
                        + "under it");
                }
            }
        }
        findings.assertNoneAdmittingNoDeparture("the image refuses to migrate where its runtime role is exempt from "
                + "row level security",
            "Check rolsuper and rolbypassrls of the runtime role in the migration that grants it its privileges, "
                + "and raise there where either holds (C19.4, ADR-0005 C5).");
    }

    /** The runtime role given {@code attribute} ahead of the start, and administered by the migrator. */
    static Environments.Prelude prepared(String runtime, Optional<String> migrator, String attribute) {
        return database -> database.asSuperuser(connection -> {
            ServiceDatabase.installHelpers(connection);
            ServiceDatabase.setAttribute(connection, runtime, attribute);
            if (migrator.isPresent()) {
                ServiceDatabase.adminOf(connection, runtime, migrator.get());
            }
            return null;
        });
    }
}
