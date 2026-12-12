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
import ai.kumbuka.guards.probes.Answer;
import ai.kumbuka.guards.probes.Bindings;
import ai.kumbuka.guards.probes.Caller;
import ai.kumbuka.guards.probes.Isolated;
import ai.kumbuka.guards.probes.McpResult;
import ai.kumbuka.guards.probes.ProbeFixture.Role;
import ai.kumbuka.guards.probes.ServiceDatabase;
import ai.kumbuka.guards.probes.ServiceDatabase.Relation;
import ai.kumbuka.guards.probes.ServiceExtension;
import ai.kumbuka.guards.probes.ServiceUnderTest;
import ai.kumbuka.guards.probes.WireRules;
import ai.kumbuka.guards.statics.Findings;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * A grant the runtime role does not hold is a refusal, loud in the database
 * and loud on the wire, never an empty answer (ADR-0001 C1, C2; ADR-0006 C8;
 * C8.3).
 *
 * <p>In the database: every relation outside the service's schemas on which
 * the runtime role holds no privilege -- the platform's tables behind its
 * published contract, a neighbour's table, and a table of the probe's own that
 * nobody is granted anything on, so that the measurement is never empty --
 * refuses its read with {@code 42501}. A role that reads it is exempt from the
 * grants, and isolation built from absent grants is void.
 *
 * <p>And no role of the cluster but the runtime role and the migrator holds a
 * privilege on a relation of the service's schemas -- no provider role, no
 * neighbour's role -- superusers and the predefined roles of PostgreSQL aside
 * (ADR-0001 C2, ADR-0006 C11).
 *
 * <p>On the wire, against a service of its own: once every privilege of the
 * runtime role on the relations of the service's schemas and on the relations
 * of {@code database.grants} is revoked, a read and a list of the visible scope
 * answer {@code UNEXPECTED_FAILURE} 500 on REST and a tool error of that code on
 * MCP. A page with no objects or {@code NOT_FOUND} would tell the caller that
 * nothing is there, which is not what the database said.
 *
 * <p>Admits no declared departure: the rule holds for every service.
 */
@Testcontainers(disabledWithoutDocker = true)
@ExtendWith({GuardProfileExtension.class, ServiceExtension.class})
public final class MissingGrantProbe {

    @Test
    void a_missing_grant_is_refused_in_the_database_and_answered_as_a_failure(GuardProfile profile,
                                                                            @Isolated ServiceUnderTest service) {
        Findings findings = Findings.of(profile, MissingGrantProbe.class, "ADR-0006 C8");
        ServiceDatabase database = service.database();
        database.installHelpers();
        String runtime = Measured.runtimeRole(service, findings);
        List<Relation> ungranted = database.asSuperuser(connection -> {
            List<Relation> none = new ArrayList<>();
            for (Relation relation : ServiceDatabase.everyRelation(connection)) {
                if (!database.settings().schemas().contains(relation.schema())
                        && ServiceDatabase.privileges(connection, runtime, relation).isEmpty()) {
                    none.add(relation);
                }
            }
            return none;
        });
        for (Relation relation : ungranted) {
            try {
                long rows = database.as(runtime, connection -> ServiceDatabase.count(connection, relation));
                findings.add(relation.qualified(), "the runtime role " + runtime + " holds no privilege on it and read "
                    + rows + " rows of it without being refused");
            } catch (IllegalStateException e) {
                String refusal = Measured.rootMessage(e);
                if (!refusal.startsWith("42501")) {
                    findings.add(relation.qualified(), "the runtime role " + runtime + " holds no privilege on it, "
                        + "and its read failed other than as a refused grant: " + refusal);
                }
            }
        }

        java.util.Optional<String> migrator = Measured.migrator(service, findings);
        database.asSuperuser(connection -> {
            List<Relation> own = new ArrayList<>(database.tables(connection));
            own.addAll(database.views(connection));
            for (String role : ServiceDatabase.grantableRoles(connection)) {
                if (role.equals(runtime) || migrator.map(role::equals).orElse(false)) {
                    continue;
                }
                for (Relation relation : own) {
                    java.util.Set<String> held = ServiceDatabase.privileges(connection, role, relation);
                    if (!held.isEmpty()) {
                        findings.add(relation.qualified(), "the role " + role + ", neither the runtime role nor the "
                            + "migrator, holds " + held + " on it");
                    }
                }
            }
            return null;
        });

        Caller writer = service.writer();
        Bindings visible = Bindings.in(service.fixture().scopes().visible());
        Bindings object = visible.at(String.valueOf(service.create().get("address")));
        Map<String, java.util.Set<String>> declared = service.fixture().database().grants();
        database.asSuperuser(connection -> {
            List<Relation> granted = new ArrayList<>(database.tables(connection));
            granted.addAll(database.views(connection));
            for (Relation relation : ServiceDatabase.everyRelation(connection)) {
                if (declared.containsKey(relation.qualified()) && !granted.contains(relation)) {
                    granted.add(relation);
                }
            }
            for (Relation relation : granted) {
                ServiceDatabase.revokeAll(connection, runtime, relation);
            }
            return null;
        });
        failure(findings, "REST list of the visible scope with the grants revoked",
            service.rest(writer, Role.LIST, visible).send());
        failure(findings, "REST read of an object with the grants revoked",
            service.rest(writer, Role.READ, object).send());
        failure(findings, "MCP list of the visible scope with the grants revoked",
            writer.tool(service.tool(Role.LIST), service.arguments(Role.LIST, visible)));
        failure(findings, "MCP read of an object with the grants revoked",
            writer.tool(service.tool(Role.READ), service.arguments(Role.READ, object)));

        findings.assertNoneAdmittingNoDeparture("a grant the runtime role does not hold is refused by the database "
                + "and answered on the wire as an unexpected failure",
            "Create the runtime role without SUPERUSER and BYPASSRLS, grant it only what it needs, and let a "
                + "refused statement reach the catch-all of the adapters instead of answering empty (ADR-0006 C8, "
                + "C8.3).");
    }

    private static void failure(Findings findings, String what, Answer answer) {
        String wrong = WireRules.refusal(answer, 500, "UNEXPECTED_FAILURE");
        if (wrong != null) {
            findings.add(what, wrong + "; the database refused the statement, and the answer must not say that "
                + "nothing is there");
        }
    }

    private static void failure(Findings findings, String what, McpResult result) {
        String wrong = WireRules.refusal(result, "UNEXPECTED_FAILURE");
        if (wrong != null) {
            findings.add(what, wrong + "; the database refused the statement, and the answer must not say that "
                + "nothing is there");
        }
    }
}
