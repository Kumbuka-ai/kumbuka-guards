/*
 * Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
 * SPDX-License-Identifier: AGPL-3.0-only
 * This file is part of Kumbuka and is licensed under the GNU Affero
 * General Public License v3.0 only. See the LICENSE file in the
 * repository root for the full licence text.
 */
package ai.kumbuka.guards.statics.layers;

import ai.kumbuka.guards.core.GuardProfile;
import ai.kumbuka.guards.core.GuardProfileExtension;
import ai.kumbuka.guards.statics.Findings;
import ai.kumbuka.guards.statics.GuardedClasses;
import ai.kumbuka.guards.statics.ServiceClasses;
import ai.kumbuka.guards.statics.SourceTree;
import com.tngtech.archunit.core.domain.Dependency;
import com.tngtech.archunit.core.domain.JavaClass;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.util.List;
import java.util.Set;

/**
 * The JPA access API only in {@code repository}, mapping annotations only on
 * the entities in {@code domain}, and no Panache (C17.1).
 *
 * <p>{@code jakarta.persistence} holds two kinds of type, and the rule splits
 * along them. <strong>The access API</strong> -- the entity manager, queries,
 * lock and flush modes, the criteria API, the persistence context, the
 * exceptions an access throws -- is
 * confined to {@code repository}; the contract names its two exceptions in
 * {@code tenancy}, {@code TenantDatabaseBinding} and
 * {@code TenantMigrationCallback}, and admits them here. <strong>The mapping
 * types</strong> -- every other type of {@code jakarta.persistence}, the
 * annotations that say what a row looks like -- are confined to
 * {@code domain}. Panache ({@code io.quarkus.hibernate.orm.panache}) is
 * refused everywhere: Active Record makes the entity the access API, and
 * "persistence lives in one package" stops being checkable.
 *
 * <p>Read from the compiled production classes: every dependency counts,
 * whether it comes from an import, a fully qualified name, a signature or an
 * annotation.
 *
 * <p>Departures are declared per class, by the fully qualified name of its
 * top-level class.
 */
@ExtendWith(GuardProfileExtension.class)
public final class PersistenceBoundaryProbe {

    /** The types of {@code jakarta.persistence} that reach the database rather than describe a row. */
    public static final Set<String> ACCESS_TYPES = Set.of(
        "jakarta.persistence.EntityManager",
        "jakarta.persistence.EntityManagerFactory",
        "jakarta.persistence.EntityTransaction",
        "jakarta.persistence.Query",
        "jakarta.persistence.TypedQuery",
        "jakarta.persistence.StoredProcedureQuery",
        "jakarta.persistence.LockModeType",
        "jakarta.persistence.FlushModeType",
        "jakarta.persistence.NoResultException",
        "jakarta.persistence.NonUniqueResultException",
        "jakarta.persistence.PersistenceContext",
        "jakarta.persistence.PersistenceUnit",
        "jakarta.persistence.EntityGraph",
        "jakarta.persistence.Tuple",
        "jakarta.persistence.PersistenceUnitUtil");

    /** The classes of {@code tenancy} C17.1 admits to the access API, relative to the base package. */
    public static final List<String> TENANCY_ACCESS = List.of("tenancy.TenantDatabaseBinding",
        "tenancy.TenantMigrationCallback");

    private static final String PERSISTENCE = "jakarta.persistence.";

    private static final String PANACHE = "io.quarkus.hibernate.orm.panache";

    @Test
    void jpa_lives_where_the_layer_model_puts_it(GuardProfile profile) {
        Findings findings = Findings.of(profile, PersistenceBoundaryProbe.class, "C17.1");
        List<String> admitted = TENANCY_ACCESS.stream().map(t -> profile.basePackage() + "." + t).toList();
        for (JavaClass type : GuardedClasses.of(profile)) {
            String owner = ServiceClasses.topLevelOf(type.getName());
            String layer = SourceTree.layerOf(profile.basePackage(), type.getPackageName());
            for (Dependency dependency : type.getDirectDependenciesFromSelf()) {
                String target = dependency.getTargetClass().getName();
                if (target.startsWith(PANACHE)) {
                    findings.add(owner, "uses Panache, " + target);
                } else if (isAccess(target)) {
                    if (!layer.equals("repository") && !admitted.contains(owner)) {
                        findings.add(owner, "uses the access API " + target + " outside repository");
                    }
                } else if (target.startsWith(PERSISTENCE) && !layer.equals("domain")) {
                    findings.add(owner, "uses the mapping type " + target + " outside domain");
                }
            }
        }
        findings.assertNone("the JPA access API lives in repository, the mapping on the entities in domain, and "
                + "Panache nowhere",
            "Move the statement into a repository class, the mapping onto an entity in domain, and replace Panache "
                + "by the entity manager in repository.");
    }

    private static boolean isAccess(String type) {
        return ACCESS_TYPES.contains(type) || type.startsWith(PERSISTENCE + "criteria.")
            || (type.startsWith(PERSISTENCE) && type.endsWith("Exception"))
            || type.startsWith(PERSISTENCE + "metamodel.");
    }
}
