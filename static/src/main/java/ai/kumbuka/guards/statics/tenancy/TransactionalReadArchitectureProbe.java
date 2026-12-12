/*
 * Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
 * SPDX-License-Identifier: AGPL-3.0-only
 * This file is part of Kumbuka and is licensed under the GNU Affero
 * General Public License v3.0 only. See the LICENSE file in the
 * repository root for the full licence text.
 */
package ai.kumbuka.guards.statics.tenancy;

import ai.kumbuka.guards.core.GuardProfile;
import ai.kumbuka.guards.core.GuardProfileExtension;
import ai.kumbuka.guards.statics.Findings;
import ai.kumbuka.guards.statics.GuardedClasses;
import ai.kumbuka.guards.statics.ProbeSettings;
import com.tngtech.archunit.core.domain.JavaClass;
import com.tngtech.archunit.core.domain.JavaMethod;
import com.tngtech.archunit.core.domain.JavaModifier;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.util.Set;

/**
 * Every public method of a {@code @TenantBound} class that holds an
 * {@code EntityManager} carries {@code @Transactional} (C19.3).
 *
 * <p>{@code @TenantBound} binds the tenant on the connection inside a
 * transaction, because that is where a connection exists to bind it on. A
 * public method without a transaction gets a connection per statement and no
 * binding; the policy predicate is NULL, the read returns nothing, and nothing
 * raises -- an empty answer that reads as "it does not exist". The rule is the
 * blunt one C19.3 writes, not "every method that touches the entity manager":
 * deciding that would mean reading method bodies and guessing.
 *
 * <p>The annotations are read from the compiled classes: {@code tenancy.TenantBound}
 * of the service on the class, {@code jakarta.transaction.Transactional} on the
 * class or the method. A class holds an entity manager when it declares a
 * field whose type is {@code jakarta.persistence.EntityManager} or one of its
 * subtypes. A class without one has nothing a missing transaction affects.
 *
 * <p>Settings: {@code minimumClasses} (default 1, the floor of bound classes
 * holding an entity manager). Departures are declared per method as
 * {@code <class>.<method>}, the class fully qualified.
 */
@ExtendWith(GuardProfileExtension.class)
public final class TransactionalReadArchitectureProbe {

    private static final String ENTITY_MANAGER = "jakarta.persistence.EntityManager";
    private static final String TRANSACTIONAL = "jakarta.transaction.Transactional";

    @Test
    void every_public_method_of_a_bound_class_with_an_entity_manager_carries_a_transaction(GuardProfile profile) {
        ProbeSettings settings = ProbeSettings.of(profile, TransactionalReadArchitectureProbe.class.getSimpleName(),
            "minimumClasses");
        String bound = profile.basePackage() + ".tenancy.TenantBound";
        Findings findings = Findings.of(profile, TransactionalReadArchitectureProbe.class, "C19.3");
        int judged = 0;
        for (JavaClass type : GuardedClasses.of(profile)) {
            if (!type.isAnnotatedWith(bound) || type.getFields().stream()
                    .noneMatch(field -> field.getRawType().isAssignableTo(ENTITY_MANAGER))) {
                continue;
            }
            judged++;
            if (type.isAnnotatedWith(TRANSACTIONAL)) {
                continue;
            }
            for (JavaMethod method : type.getMethods()) {
                Set<JavaModifier> modifiers = method.getModifiers();
                if (modifiers.contains(JavaModifier.PUBLIC) && !modifiers.contains(JavaModifier.STATIC)
                        && !modifiers.contains(JavaModifier.SYNTHETIC) && !modifiers.contains(JavaModifier.BRIDGE)
                        && !method.isAnnotatedWith(TRANSACTIONAL)) {
                    findings.add(type.getName() + "." + method.getName(), "is public in a @TenantBound class that "
                        + "holds an EntityManager, and carries no @Transactional");
                }
            }
        }
        int floor = settings.integer("minimumClasses", 1);
        if (judged < floor) {
            throw new AssertionError(TransactionalReadArchitectureProbe.class.getSimpleName() + " against "
                + profile.service() + ": found " + judged + " @TenantBound class(es) holding an EntityManager, fewer "
                + "than the floor of " + floor + "; check the base package and " + bound);
        }
        findings.assertNone("every public method of a @TenantBound class that holds an EntityManager carries "
                + "@Transactional",
            "Add @Transactional to the method or the class, or make the method static where it needs no database.");
    }
}
