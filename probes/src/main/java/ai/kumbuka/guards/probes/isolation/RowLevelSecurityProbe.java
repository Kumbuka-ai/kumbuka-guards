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
import ai.kumbuka.guards.probes.KitRealm;
import ai.kumbuka.guards.probes.ServiceDatabase;
import ai.kumbuka.guards.probes.ServiceDatabase.Relation;
import ai.kumbuka.guards.probes.ServiceExtension;
import ai.kumbuka.guards.probes.ServiceUnderTest;
import ai.kumbuka.guards.statics.Findings;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.util.List;
import java.util.Optional;

/**
 * Row level security separates the tenants on every tenant-bound table of the
 * service, measured in the database the image migrated (C19.4; ADR-0001 C1).
 *
 * <p>A table is tenant-bound where it carries the tenant column
 * ({@code settings.Database.tenantColumn}, {@code tenant_id} by default). Each
 * such table has row level security enabled and forced and at least one
 * policy. Both halves are measured, because a probe that only finds a foreign
 * row absent is green against a table in which no row ever landed: the table
 * holds rows of both tenants of the kit, laid down by the seed of the probe
 * fixture ({@code database.after}) or by the service; the runtime role bound to
 * each tenant ({@code settings.Database.binding}, transaction-local) sees
 * exactly that tenant's rows, as many as the superuser counts past every
 * policy; the owner of the table, bound to one tenant, sees exactly that
 * tenant's rows, which only {@code FORCE} makes so; and a copy of a row the
 * runtime role sees, written under its binding with the other tenant in the
 * tenant column, is refused ({@code 42501}).
 *
 * <p>Admits a declared departure per table, target {@code schema.table}, with
 * its reason: a table that deliberately shows a row to every tenant, such as a
 * platform default, departs from the separation and says so in the profile.
 */
@Testcontainers(disabledWithoutDocker = true)
@ExtendWith({GuardProfileExtension.class, ServiceExtension.class})
public final class RowLevelSecurityProbe {

    private static final String A = KitRealm.TENANT_A;
    private static final String B = KitRealm.TENANT_B;

    @Test
    void every_tenant_bound_table_is_forced_and_shows_each_tenant_its_rows_alone(GuardProfile profile,
                                                                               ServiceUnderTest service) {
        Findings findings = Findings.of(profile, RowLevelSecurityProbe.class, "C19.4");
        ServiceDatabase database = service.database();
        database.installHelpers();
        String runtime = Measured.runtimeRole(service, findings);
        List<Relation> tables = database.asSuperuser(database::tenantBound);
        if (tables.isEmpty()) {
            findings.add("schemas " + database.settings().schemas(), "no table carries the tenant column "
                + database.settings().tenantColumn() + ", so no table is tenant-bound and nothing is measured");
        }
        for (Relation table : tables) {
            String target = table.qualified();
            ServiceDatabase.Security security = database.asSuperuser(c -> ServiceDatabase.security(c, table));
            if (!security.enabled()) {
                findings.add(target, "row level security is not enabled (relrowsecurity is false)");
            }
            if (!security.forced()) {
                findings.add(target, "row level security is not forced (relforcerowsecurity is false), so its owner "
                    + security.owner() + " reads and writes past every policy");
            }
            if (security.policies().isEmpty()) {
                findings.add(target, "it carries no policy");
            }
            long ofA = database.asSuperuser(c -> database.rowsOf(c, table, A));
            long ofB = database.asSuperuser(c -> database.rowsOf(c, table, B));
            if (ofA == 0 || ofB == 0) {
                findings.add(target, "it holds " + ofA + " rows of tenant A and " + ofB + " of tenant B; the seed "
                    + "of the probe fixture (database.after) lays down rows of both tenants, so that a policy is told apart "
                    + "from an empty table");
                continue;
            }
            seen(findings, database, runtime, "the runtime role", table, A, ofA);
            seen(findings, database, runtime, "the runtime role", table, B, ofB);
            seen(findings, database, security.owner(), "its owner", table, A, ofA);
            Optional<String> written = Measured.of(findings, target, "the write of a row of tenant B under the "
                + "binding of tenant A", () -> database.as(runtime, c -> database.writeCopy(c, table, A, A, B)));
            written.filter(result -> !result.startsWith("42501")).ifPresent(result -> findings.add(target,
                "the runtime role " + runtime + " bound to tenant A wrote a row of tenant B, or was refused by "
                    + "something other than the policy: " + result));
        }
        findings.assertNone("every tenant-bound table has row level security enabled and forced, and each tenant, "
                + "bound, sees its own rows and no other's",
            "Enable and force row level security with a policy on the tenant column against the binding on every "
                + "tenant-bound table in the migrations, and seed rows of both tenants in the probe fixture (C19.4).");
    }

    private static void seen(Findings findings, ServiceDatabase database, String role, String who, Relation table,
                             String tenant, long expected) {
        String name = tenant.equals(A) ? "A" : "B";
        Measured.of(findings, table.qualified(), who + " " + role + " reading bound to tenant " + name,
            () -> database.as(role, c -> database.countBound(c, table, tenant))).ifPresent(seen -> {
                if (seen != expected) {
                    findings.add(table.qualified(), who + " " + role + " bound to tenant " + name + " sees " + seen
                        + " rows, and tenant " + name + " holds " + expected
                        + (seen > expected ? ": it sees rows of another tenant" : ": the policy hides its own rows"));
                }
            });
    }
}
