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
import ai.kumbuka.guards.probes.KitRealm;
import ai.kumbuka.guards.probes.ServiceDatabase;
import ai.kumbuka.guards.probes.ServiceExtension;
import ai.kumbuka.guards.probes.ServiceUnderTest;
import ai.kumbuka.guards.statics.Findings;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.stream.Collectors;

/**
 * Every migration runs with the tenant bound, so that a migration carrying DML
 * meets the policies as the service does (C18.1, {@code TenantMigrationCallback}
 * on {@code BEFORE_EACH_MIGRATE}; C19.4).
 *
 * <p>Witnessed from outside the image: before the image starts against a
 * database container of its own, the probe installs an event trigger that
 * records, for every DDL command, the role that ran it and the value the
 * binding variable held in its transaction. After the start, every command the
 * migrator ran inside a migration -- the creation of the schemas and of the
 * migration history aside, which the migration tool runs before any migration
 * -- saw the tenant the service is bound to ({@code {tenant.a}}). At least one
 * such command is witnessed, or nothing is measured.
 *
 * <p>Admits no declared departure: C18.1 holds for every service.
 */
@Testcontainers(disabledWithoutDocker = true)
@ExtendWith({GuardProfileExtension.class, ServiceExtension.class})
public final class MigrationCallbackWitnessProbe {

    @Test
    void every_migration_runs_with_the_tenant_bound(GuardProfile profile, ServiceUnderTest service) {
        Findings findings = Findings.of(profile, MigrationCallbackWitnessProbe.class, "C18.1");
        try (Environments.Attempt witnessed = Environments.attempt(profile, service.fixture(),
                database -> database.asSuperuser(connection -> {
                    database.installWitness(connection);
                    return null;
                }))) {
            if (!witnessed.ready()) {
                findings.add("start with the witness", "the image did not become ready: " + witnessed.failure());
            } else {
                ServiceDatabase database = witnessed.database();
                String history = database.settings().history();
                Set<String> installers = database.asSuperuser(database::installers);
                List<ServiceDatabase.Witnessed> commands = database.asSuperuser(ServiceDatabase::witnessed).stream()
                    .filter(command -> installers.contains(command.role()))
                    .filter(command -> !"CREATE SCHEMA".equals(command.commandTag()))
                    .filter(command -> command.objectIdentity() == null || !command.objectIdentity().contains(history))
                    .toList();
                if (commands.isEmpty()) {
                    findings.add("migrations", "no DDL command of a migration was witnessed, run by " + installers
                        + ", so the binding is not measured");
                }
                judge(findings, commands, database.settings().binding(), Map.of());
            }
        }
        verdict(findings, List.of());
    }

    /**
     * Records every command of {@code commands}, the DDL the migrator ran
     * inside the migrations, that saw another value of {@code binding} than
     * the tenant the service is bound to; {@code migrations} holds the text of
     * every file of the migration lines by its target.
     */
    static void judge(Findings findings, List<ServiceDatabase.Witnessed> commands, String binding,
                      Map<String, String> migrations) {
        Map<String, List<ServiceDatabase.Witnessed>> byBinding = new TreeMap<>(commands.stream()
            .filter(command -> !KitRealm.TENANT_A.equals(command.binding()))
            .collect(Collectors.groupingBy(command -> String.valueOf(command.binding()))));
        byBinding.forEach((value, unbound) -> findings.add("migrations", unbound.size() + " DDL commands "
            + "of the migrations ran with " + binding + " = '" + value + "' where "
            + "the tenant " + KitRealm.TENANT_A + " is bound, among them " + unbound.get(0).commandTag() + " "
            + unbound.get(0).objectIdentity()));
    }

    /**
     * The verdict over {@code findings}; {@code lines} are the migration lines
     * of the module, each relative to the module directory and ended by a
     * slash, or empty for the module directory itself.
     */
    static void verdict(Findings findings, List<String> lines) {
        findings.assertNoneAdmittingNoDeparture("every migration runs with the tenant bound",
            "Register TenantMigrationCallback in quarkus.flyway.callbacks and bind the tenant transaction-local on "
                + "BEFORE_EACH_MIGRATE (C18.1, C19.4).");
    }
}
