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
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;

/**
 * The runtime role holds exactly the enumerated grants on the relations of its
 * own schemas, read from the catalogue and held in both directions (C19.4;
 * ADR-0005 C2, C3, C4, C7, C8).
 *
 * <p>For every table and view of the service's schemas, the table privileges
 * the runtime role holds ({@code has_table_privilege}, over SELECT, INSERT,
 * UPDATE, DELETE, TRUNCATE, REFERENCES and TRIGGER) are exactly those
 * {@code database.grants} of the probe fixture names for it: a privilege held
 * and not named is reported, and so is one named and not held, because a
 * one-sided check is green against a schema the service cannot write to at all.
 * On the migration history it holds nothing, whatever the fixture names. A
 * relation the fixture names in the service's schemas that the database does
 * not hold is reported too. On every schema of the service the runtime role
 * holds USAGE and not CREATE, and the migrator owns the schema.
 *
 * <p>Which privileges a table needs is the service's fact and stands in the
 * fixture; the rule that they are enumerated, and match, is the probe's.
 * Admits no declared departure: C19.4 and ADR-0005 hold for every service.
 */
@Testcontainers(disabledWithoutDocker = true)
@ExtendWith({GuardProfileExtension.class, ServiceExtension.class})
public final class ServiceRolePrivilegeProbe {

    @Test
    void the_runtime_role_holds_exactly_the_enumerated_grants_on_its_schemas(GuardProfile profile,
                                                                           ServiceUnderTest service) {
        Findings findings = Findings.of(profile, ServiceRolePrivilegeProbe.class, "C19.4");
        ServiceDatabase database = service.database();
        String runtime = Measured.runtimeRole(service, findings);
        Optional<String> migrator = Measured.migrator(service, findings);
        Map<String, Set<String>> declared = service.fixture().database().grants();
        database.asSuperuser(connection -> {
            List<Relation> relations = new ArrayList<>(database.tables(connection));
            relations.addAll(database.views(connection));
            Set<String> present = new TreeSet<>();
            for (Relation relation : relations) {
                present.add(relation.qualified());
                Set<String> held = ServiceDatabase.privileges(connection, runtime, relation);
                boolean history = relation.name().equals(database.settings().history());
                Set<String> expected = history ? Set.of() : declared.getOrDefault(relation.qualified(), Set.of());
                Set<String> excess = new TreeSet<>(held);
                excess.removeAll(expected);
                Set<String> missing = new TreeSet<>(expected);
                missing.removeAll(held);
                if (!excess.isEmpty()) {
                    findings.add(relation.qualified(), "the runtime role " + runtime + " holds " + excess
                        + (history ? ", and it holds nothing on the migration history (ADR-0005 C4)"
                            : ", which database.grants of the probe fixture does not name"));
                }
                if (!missing.isEmpty()) {
                    findings.add(relation.qualified(), "the runtime role " + runtime + " lacks " + missing
                        + ", which database.grants of the probe fixture names");
                }
                if (history && declared.containsKey(relation.qualified())) {
                    findings.add(relation.qualified(), "database.grants of the probe fixture names privileges on the "
                        + "migration history, on which the runtime role holds nothing (ADR-0005 C4)");
                }
            }
            for (String relation : declared.keySet()) {
                String schema = relation.substring(0, relation.indexOf('.'));
                if (database.settings().schemas().contains(schema) && !present.contains(relation)) {
                    findings.add(relation, "database.grants of the probe fixture names it, and the schemas of the "
                        + "service hold no such relation");
                }
            }
            for (String schema : database.settings().schemas()) {
                if (!ServiceDatabase.schemaPrivilege(connection, runtime, schema, "USAGE")) {
                    findings.add("schema " + schema, "the runtime role " + runtime + " holds no USAGE on it");
                }
                if (ServiceDatabase.schemaPrivilege(connection, runtime, schema, "CREATE")) {
                    findings.add("schema " + schema, "the runtime role " + runtime + " holds CREATE on it");
                }
                Optional<String> owner = ServiceDatabase.schemaOwner(connection, schema);
                if (owner.isEmpty()) {
                    findings.add("schema " + schema, "the database holds no such schema");
                } else if (migrator.isPresent() && !owner.get().equals(migrator.get())) {
                    findings.add("schema " + schema, "it is owned by " + owner.get() + ", not by the migrator "
                        + migrator.get() + " (ADR-0005 C2)");
                }
            }
            return null;
        });
        findings.assertNoneAdmittingNoDeparture("the runtime role holds exactly the enumerated grants on the "
                + "relations of its schemas, nothing on the migration history, and USAGE without CREATE on the "
                + "schemas the migrator owns",
            "Grant the runtime role in the migrations exactly the privileges each table needs, individually on "
                + "named tables, and name the same privileges under database.grants of the probe fixture (C19.4, "
                + "ADR-0005).");
    }
}
