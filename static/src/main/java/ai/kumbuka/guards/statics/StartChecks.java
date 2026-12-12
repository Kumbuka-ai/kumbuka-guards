/*
 * Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
 * SPDX-License-Identifier: AGPL-3.0-only
 * This file is part of Kumbuka and is licensed under the GNU Affero
 * General Public License v3.0 only. See the LICENSE file in the
 * repository root for the full licence text.
 */
package ai.kumbuka.guards.statics;

import com.tngtech.archunit.core.domain.JavaClass;
import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.domain.JavaMethod;
import com.tngtech.archunit.core.domain.JavaParameter;

import java.util.Optional;

/**
 * The start checks of a service, read from its compiled classes: the classes
 * the contract names as the check that refuses the start
 * ({@code IdentityConfigurationGuard}, {@code TenancyConfigurationGuard},
 * {@code DeclarationGuard}, {@code RefusalCatalogueGuard}).
 *
 * <p>A class refuses the start only if the container runs it at the start: it
 * observes Quarkus' {@code StartupEvent} with CDI's {@code @Observes}, or it
 * carries {@code @Startup}. A class of the right name that nothing runs at the
 * start is a description of a guard, not a guard. The annotations are read by
 * name, so the kit depends on neither CDI nor Quarkus.
 */
public final class StartChecks {

    static final String OBSERVES = "jakarta.enterprise.event.Observes";
    static final String STARTUP_EVENT = "io.quarkus.runtime.StartupEvent";
    static final String STARTUP = "io.quarkus.runtime.Startup";

    private StartChecks() {
    }

    /** The class {@code layer.simpleName} under the base package, where the import holds it. */
    public static Optional<JavaClass> find(JavaClasses classes, String basePackage, String layerAndName) {
        String name = basePackage + "." + layerAndName;
        return classes.contain(name) ? Optional.of(classes.get(name)) : Optional.empty();
    }

    /** Whether the container runs {@code type} at the start of the application. */
    public static boolean runsAtTheStart(JavaClass type) {
        if (type.isAnnotatedWith(STARTUP)) {
            return true;
        }
        for (JavaMethod method : type.getMethods()) {
            if (method.isAnnotatedWith(STARTUP)) {
                return true;
            }
            for (JavaParameter parameter : method.getParameters()) {
                if (parameter.isAnnotatedWith(OBSERVES) && parameter.getRawType().getName().equals(STARTUP_EVENT)) {
                    return true;
                }
            }
        }
        return false;
    }

    /**
     * Records in {@code findings} what keeps the start check {@code layer.simpleName}
     * from refusing the start: its absence, or nothing running it at the start.
     */
    public static void require(JavaClasses classes, String basePackage, String layerAndName, String rule,
                               Findings findings) {
        String name = basePackage + "." + layerAndName;
        Optional<JavaClass> check = find(classes, basePackage, layerAndName);
        if (check.isEmpty()) {
            findings.add(name, "is absent; " + rule + " has the start refused by this class");
        } else if (!runsAtTheStart(check.get())) {
            findings.add(name, "observes no StartupEvent and carries no @Startup, so nothing runs it at the start");
        }
    }
}
