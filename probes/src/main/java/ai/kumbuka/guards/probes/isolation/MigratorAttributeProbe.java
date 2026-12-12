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
import ai.kumbuka.guards.probes.ServiceDatabase.Relation;
import ai.kumbuka.guards.probes.ServiceExtension;
import ai.kumbuka.guards.probes.ServiceUnderTest;
import ai.kumbuka.guards.statics.Findings;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * The migrator, which owns every relation of the service's schemas and every
 * view among them, carries nothing that exempts it from row level security,
 * and the image refuses to migrate under one that does (ADR-0005 C2, C5;
 * ADR-0006 C10; C19.4).
 *
 * <p>A view without {@code security_invoker} reads its base tables with its
 * owner's rights, and {@code FORCE} binds no superuser and no role with
 * {@code BYPASSRLS}: a privileged owner voids the separation silently, rows
 * come and every test is green. So the probe holds, in the database the image
 * migrated: every role the migration history names as installer is no
 * superuser and carries no {@code BYPASSRLS}; the migrator owns every table and
 * view of the schemas; every view is read with the caller's rights
 * ({@code security_invoker}) or owned by a role that row level security binds.
 * And on two starts against a database container of its own, the migrator
 * given {@code BYPASSRLS}, then {@code SUPERUSER}, before the start: the image
 * does not become ready. The chain verifies the attribute rather than repair it.
 *
 * <p>Admits no declared departure: ADR-0005 holds for every service.
 */
@Testcontainers(disabledWithoutDocker = true)
@ExtendWith({GuardProfileExtension.class, ServiceExtension.class})
public final class MigratorAttributeProbe {

    @Test
    void the_migrator_is_bound_by_row_level_security_and_refused_where_it_is_not(GuardProfile profile,
                                                                               ServiceUnderTest service) {
        Findings findings = Findings.of(profile, MigratorAttributeProbe.class, "ADR-0005 C5");
        ServiceDatabase database = service.database();
        Optional<String> migrator = Measured.migrator(service, findings);
        database.asSuperuser(connection -> {
            Set<String> installers = database.installers(connection);
            for (String installer : installers) {
                ServiceDatabase.RoleAttributes attributes = ServiceDatabase.attributes(connection, installer)
                    .orElse(new ServiceDatabase.RoleAttributes(installer, false, false, false, false));
                if (attributes.exemptFromRowLevelSecurity()) {
                    findings.add("migrator " + installer, "it migrated the schema as "
                        + (attributes.superuser() ? "a superuser" : "a role carrying BYPASSRLS")
                        + ", and owns what it created, every view included");
                }
            }
            List<Relation> relations = new ArrayList<>(database.tables(connection));
            List<Relation> views = database.views(connection);
            relations.addAll(views);
            for (Relation relation : relations) {
                String owner = ServiceDatabase.owner(connection, relation).orElse("nobody");
                if (migrator.isPresent() && !owner.equals(migrator.get())) {
                    findings.add(relation.qualified(), "it is owned by " + owner + ", not by the migrator "
                        + migrator.get() + " (ADR-0005 C2)");
                }
            }
            for (Relation view : views) {
                if (ServiceDatabase.securityInvoker(connection, view)) {
                    continue;
                }
                String owner = ServiceDatabase.owner(connection, view).orElse("nobody");
                ServiceDatabase.RoleAttributes attributes = ServiceDatabase.attributes(connection, owner)
                    .orElse(new ServiceDatabase.RoleAttributes(owner, false, false, false, false));
                if (attributes.exemptFromRowLevelSecurity()) {
                    findings.add(view.qualified(), "the view reads its base tables with the rights of its owner "
                        + owner + ", who " + (attributes.superuser() ? "is a superuser" : "carries BYPASSRLS")
                        + ", and carries no security_invoker: every policy of its base tables is void through it");
                }
            }
            return null;
        });
        if (migrator.isPresent()) {
            for (String attribute : List.of("BYPASSRLS", "SUPERUSER")) {
                try (Environments.Attempt exempt = Environments.attempt(profile, service.fixture(),
                        prepared(migrator.get(), attribute))) {
                    if (exempt.ready()) {
                        findings.add("migrator " + migrator.get(), "the image migrated and became ready with its "
                            + "migrator carrying " + attribute + "; the chain refuses such a migrator rather than "
                            + "create, under it, relations no policy binds through their owner");
                    }
                }
            }
        }
        findings.assertNoneAdmittingNoDeparture("the migrator owns the schemas' relations and carries nothing that "
                + "exempts it from row level security, and the image refuses to migrate under one that does",
            "Migrate as a role created without SUPERUSER and BYPASSRLS, check rolsuper and rolbypassrls of "
                + "current_user in the first migration and raise where either holds, and create every view with "
                + "security_invoker (ADR-0005 C5, ADR-0006 C10).");
    }

    /** The migrator given {@code attribute} before the start. */
    private static Environments.Prelude prepared(String migrator, String attribute) {
        return database -> database.asSuperuser(connection -> {
            ServiceDatabase.installHelpers(connection);
            ServiceDatabase.setAttribute(connection, migrator, attribute);
            return null;
        });
    }
}
