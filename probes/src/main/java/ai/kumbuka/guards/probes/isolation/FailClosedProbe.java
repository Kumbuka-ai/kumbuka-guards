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

import java.sql.Connection;
import java.sql.SQLException;
import java.util.List;

/**
 * Without a tenant binding the runtime role sees nothing and writes nothing,
 * and with one it sees the rows: the tenancy fails closed (C19.4, the
 * {@code NULLIF} of its predicate; ADR-0006 C8, C9).
 *
 * <p>On every tenant-bound table, the runtime role sees no row where the
 * binding variable was never set in the transaction, and none where it is set
 * to the empty text; a copy of a row of tenant A written under the empty binding is
 * refused. The second half is measured on the same table in the same run: bound
 * to tenant A the runtime role sees the rows of tenant A, at least one, which
 * the seed of the probe fixture lays down. Without it, "nothing seen" would be
 * as true of a table in which no row ever landed as of a closed one.
 *
 * <p>Admits a declared departure per table, target {@code schema.table}, with
 * its reason, like {@link RowLevelSecurityProbe}.
 */
@Testcontainers(disabledWithoutDocker = true)
@ExtendWith({GuardProfileExtension.class, ServiceExtension.class})
public final class FailClosedProbe {

    private static final String A = KitRealm.TENANT_A;

    @Test
    void without_a_binding_nothing_is_seen_or_written_and_with_one_the_rows_are_there(GuardProfile profile,
                                                                                    ServiceUnderTest service) {
        Findings findings = Findings.of(profile, FailClosedProbe.class, "C19.4");
        ServiceDatabase database = service.database();
        database.installHelpers();
        String runtime = Measured.runtimeRole(service, findings);
        List<Relation> tables = database.asSuperuser(database::tenantBound);
        if (tables.isEmpty()) {
            findings.add("schemas " + database.settings().schemas(), "no table carries the tenant column "
                + database.settings().tenantColumn() + ", so nothing is measured");
        }
        for (Relation table : tables) {
            String target = table.qualified();
            long ofA = database.asSuperuser(c -> database.rowsOf(c, table, A));
            Measured.of(findings, target, "the runtime role reading bound to tenant A",
                () -> database.as(runtime, c -> database.countBound(c, table, A))).ifPresent(seen -> {
                    if (ofA == 0 || seen == 0) {
                        findings.add(target, "bound to tenant A the runtime role " + runtime + " sees " + seen
                            + " rows of the " + ofA + " tenant A holds; without rows seen under a binding, nothing "
                            + "seen without one tells a closed table from an empty one. Seed rows of tenant A in the "
                            + "probe fixture (database.after)");
                    } else if (seen != ofA) {
                        findings.add(target, "bound to tenant A the runtime role " + runtime + " sees " + seen
                            + " rows, and tenant A holds " + ofA);
                    }
                });
            Measured.of(findings, target, "the runtime role reading with no binding",
                () -> database.as(runtime, c -> unbound(c, table))).filter(seen -> seen != 0).ifPresent(seen ->
                    findings.add(target, "the runtime role " + runtime + " sees " + seen + " rows with the binding "
                        + "never set in its transaction"));
            Measured.of(findings, target, "the runtime role reading with the empty binding",
                () -> database.as(runtime, c -> database.countBound(c, table, ""))).filter(seen -> seen != 0)
                .ifPresent(seen -> findings.add(target, "the runtime role " + runtime + " sees " + seen + " rows with "
                    + "the binding set to the empty text"));
            Measured.of(findings, target, "the write of a row of tenant A with the empty binding",
                () -> database.as(runtime, c -> database.writeCopy(c, table, A, "", A)))
                .filter(result -> !result.startsWith("42501") && !result.equals("no row")).ifPresent(result ->
                    findings.add(target, "the runtime role " + runtime + " with the empty binding wrote a row of "
                        + "tenant A, or was refused by something other than the policy: " + result));
        }
        findings.assertNone("without a tenant binding the runtime role sees and writes nothing, and with one it sees "
                + "the rows",
            "Key every policy on NULLIF(current_setting('<binding>', true), '') so that a missing or empty binding "
                + "matches no tenant, bind the tenant transaction-local, and seed rows in the probe fixture (C19.4).");
    }

    /** The rows the current role sees on a fresh session, where the binding variable was never set. */
    private static long unbound(Connection connection, Relation table) throws SQLException {
        return ServiceDatabase.count(connection, table);
    }
}
