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
import ai.kumbuka.guards.probes.DatabaseSettings;
import ai.kumbuka.guards.probes.ServiceDatabase;
import ai.kumbuka.guards.probes.ServiceDatabase.Relation;
import ai.kumbuka.guards.probes.ServiceExtension;
import ai.kumbuka.guards.probes.ServiceUnderTest;
import ai.kumbuka.guards.statics.Findings;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

/**
 * Every table of the service's schemas is tenant-bound, and every policy on it
 * keys on the tenant column against the binding (C19.4; ADR-0001 C1).
 *
 * <p>The tables are read from the catalogue, so a table a later migration adds
 * is measured on the day it ships. Every table of the schemas
 * ({@code settings.Database.schemas}) but the migration history carries the
 * tenant column, has row level security enabled and forced, and at least one
 * policy; the condition of every policy on it, {@code USING} and
 * {@code WITH CHECK} alike, names the tenant column and the binding variable.
 * A table that is deliberately not tenant-bound is a departure.
 *
 * <p>Admits a declared departure per table, target {@code schema.table}, with
 * its reason; a declared table that has since become tenant-bound is reported.
 */
@Testcontainers(disabledWithoutDocker = true)
@ExtendWith({GuardProfileExtension.class, ServiceExtension.class})
public final class TenancyCompletenessProbe {

    @Test
    void every_table_is_tenant_bound_and_every_policy_keys_on_the_tenant(GuardProfile profile,
                                                                        ServiceUnderTest service) {
        Findings findings = Findings.of(profile, TenancyCompletenessProbe.class, "C19.4");
        ServiceDatabase database = service.database();
        DatabaseSettings settings = database.settings();
        database.asSuperuser(connection -> {
            List<Relation> tables = database.tables(connection);
            if (tables.stream().noneMatch(t -> !t.name().equals(settings.history()))) {
                findings.add("schemas " + settings.schemas(), "they hold no table but the migration history, so "
                    + "nothing is measured; settings.Database.schemas names the schemas the migrations create");
            }
            for (Relation table : tables) {
                if (table.name().equals(settings.history())) {
                    continue;
                }
                String target = table.qualified();
                if (!ServiceDatabase.hasColumn(connection, table, settings.tenantColumn())) {
                    findings.add(target, "it carries no column " + settings.tenantColumn() + ", so it is not "
                        + "tenant-bound");
                    continue;
                }
                ServiceDatabase.Security security = ServiceDatabase.security(connection, table);
                if (!security.enabled() || !security.forced()) {
                    findings.add(target, "row level security is " + (security.enabled() ? "" : "not enabled and ")
                        + (security.forced() ? "forced" : "not forced"));
                }
                List<String[]> policies = policies(connection, table);
                if (policies.isEmpty()) {
                    findings.add(target, "it carries no policy");
                }
                for (String[] policy : policies) {
                    keyed(findings, target, policy[0], "USING", policy[1], settings);
                    keyed(findings, target, policy[0], "WITH CHECK", policy[2], settings);
                }
            }
            return null;
        });
        findings.assertNone("every table of the service's schemas is tenant-bound, and every policy keys on the tenant "
                + "column against the binding",
            "Give the table the tenant column, enable and force row level security, and key its policy on "
                + "<tenant column> = NULLIF(current_setting('<binding>', true), '')::uuid for USING and WITH CHECK "
                + "(C19.4).");
    }

    private static void keyed(Findings findings, String target, String policy, String clause, String condition,
                              DatabaseSettings settings) {
        if (condition == null) {
            findings.add(target, "the policy " + policy + " has no " + clause + " condition");
        } else if (!condition.contains(settings.tenantColumn()) || !condition.contains(settings.binding())) {
            findings.add(target, "the " + clause + " condition of the policy " + policy + " does not key on "
                + settings.tenantColumn() + " against " + settings.binding() + ": " + condition);
        }
    }

    /** Name, {@code USING} and {@code WITH CHECK} of every policy on {@code table}. */
    private static List<String[]> policies(Connection connection, Relation table) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(
                "SELECT policyname, qual, with_check, cmd FROM pg_policies WHERE schemaname = ? AND tablename = ? "
                    + "ORDER BY policyname")) {
            statement.setString(1, table.schema());
            statement.setString(2, table.name());
            List<String[]> policies = new ArrayList<>();
            try (ResultSet rows = statement.executeQuery()) {
                while (rows.next()) {
                    String command = rows.getString(4);
                    String withCheck = rows.getString(3);
                    // A policy for SELECT or DELETE takes no WITH CHECK; its USING is what binds.
                    if (withCheck == null && ("SELECT".equals(command) || "DELETE".equals(command))) {
                        withCheck = rows.getString(2);
                    }
                    policies.add(new String[] {rows.getString(1), rows.getString(2), withCheck});
                }
            }
            return policies;
        }
    }
}
