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

import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;

/**
 * The service runs under a role of its own, separate from the migrator, that
 * nothing exempts from row level security, that owns nothing, and that holds
 * nothing beyond its own schemas but the grants the probe fixture names (C19.4;
 * ADR-0005 C1; ADR-0006 C1, C2, C11).
 *
 * <p>The runtime role is the role the service's sessions run under in its
 * database after a call, the migrator the installer of the migration history;
 * neither is taken from the profile, which may only state which role it
 * expects. The runtime role is not the migrator; it is no superuser and carries
 * neither {@code BYPASSRLS}, {@code CREATEROLE} nor {@code CREATEDB}; it owns no
 * relation, sequence or schema anywhere in the database; and on every relation
 * outside the service's schemas (the probe's own helpers aside) it holds
 * exactly the privileges {@code database.grants} of the probe fixture names --
 * the published contract of the platform, read access alone -- and nothing on
 * any other.
 *
 * <p>Admits no declared departure: C19.4 holds for every service.
 */
@Testcontainers(disabledWithoutDocker = true)
@ExtendWith({GuardProfileExtension.class, ServiceExtension.class})
public final class ServiceRoleConformanceProbe {

    @Test
    void the_runtime_role_is_its_own_unprivileged_and_holds_nothing_beyond_its_schemas(GuardProfile profile,
                                                                                     ServiceUnderTest service) {
        Findings findings = Findings.of(profile, ServiceRoleConformanceProbe.class, "C19.4");
        ServiceDatabase database = service.database();
        String runtime = Measured.runtimeRole(service, findings);
        Optional<String> migrator = Measured.migrator(service, findings);
        String target = "runtime role " + runtime;
        if (migrator.isPresent() && migrator.get().equals(runtime)) {
            findings.add(target, "the service's sessions run under the role that migrated its schema and owns it; "
                + "C19.4 separates the runtime role from the migrator");
        }
        Map<String, Set<String>> declared = service.fixture().database().grants();
        database.asSuperuser(connection -> {
            ServiceDatabase.RoleAttributes attributes = ServiceDatabase.attributes(connection, runtime).orElseThrow();
            if (attributes.superuser()) {
                findings.add(target, "it is a superuser, which no policy binds");
            }
            if (attributes.bypassRls()) {
                findings.add(target, "it carries BYPASSRLS, which no policy binds");
            }
            if (attributes.createRole()) {
                findings.add(target, "it carries CREATEROLE");
            }
            if (attributes.createDb()) {
                findings.add(target, "it carries CREATEDB");
            }
            for (String owned : ServiceDatabase.ownedBy(connection, runtime)) {
                findings.add(target, "it owns " + owned + "; a service role owns nothing (ADR-0005 C1)");
            }
            for (Relation relation : ServiceDatabase.everyRelation(connection)) {
                if (database.settings().schemas().contains(relation.schema())
                        || relation.schema().equals(ServiceDatabase.PROBE_SCHEMA)) {
                    continue;
                }
                Set<String> held = ServiceDatabase.privileges(connection, runtime, relation);
                Set<String> expected = declared.getOrDefault(relation.qualified(), Set.of());
                Set<String> excess = new TreeSet<>(held);
                excess.removeAll(expected);
                Set<String> missing = new TreeSet<>(expected);
                missing.removeAll(held);
                if (!excess.isEmpty()) {
                    findings.add(target, "it holds " + excess + " on " + relation + " outside its own schemas, which "
                        + "database.grants of the probe fixture does not name (ADR-0006 C1)");
                }
                if (!missing.isEmpty()) {
                    findings.add(target, "it lacks " + missing + " on " + relation + ", which database.grants of the "
                        + "probe fixture names");
                }
            }
            return null;
        });
        findings.assertNoneAdmittingNoDeparture("the service runs under a role of its own that nothing exempts from "
                + "row level security, that owns nothing and that holds nothing beyond its own schemas but the "
                + "published contract",
            "Connect the service's pool as its runtime role, created without SUPERUSER, BYPASSRLS, CREATEROLE and "
                + "CREATEDB, migrate as a separate role that owns the schema, and grant the runtime role nothing "
                + "outside its schemas but read access to the published contract (C19.4, ADR-0005, ADR-0006).");
    }
}
