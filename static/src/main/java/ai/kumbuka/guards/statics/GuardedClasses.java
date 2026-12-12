/*
 * Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
 * SPDX-License-Identifier: AGPL-3.0-only
 * This file is part of Kumbuka and is licensed under the GNU Affero
 * General Public License v3.0 only. See the LICENSE file in the
 * repository root for the full licence text.
 */
package ai.kumbuka.guards.statics;

import ai.kumbuka.guards.core.GuardProfile;
import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;

/**
 * The classes a static guard inspects: the production classes under the base
 * package of the profile.
 *
 * <p>Classes of a test tree are left out ({@link ImportOption.DoNotIncludeTests}),
 * so a guard judges the service and not its tests or planted counter-examples. An
 * import that finds no class at all is refused rather than handed on: a guard
 * over an empty set is green whatever the service does, typically because the
 * base package in the profile is misspelled.
 */
public final class GuardedClasses {

    private GuardedClasses() {
    }

    /** The production classes under {@code profile.basePackage()}, never empty. */
    public static JavaClasses of(GuardProfile profile) {
        JavaClasses classes = new ClassFileImporter()
            .withImportOption(new ImportOption.DoNotIncludeTests())
            .importPackages(profile.basePackage());
        if (classes.isEmpty()) {
            throw new IllegalStateException("no production class found under the base package '"
                + profile.basePackage() + "' of the guard profile of " + profile.service()
                + "; a guard over no classes would pass whatever the service does");
        }
        return classes;
    }
}
