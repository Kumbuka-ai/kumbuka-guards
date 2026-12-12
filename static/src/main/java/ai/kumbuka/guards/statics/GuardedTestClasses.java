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
 * The classes a probe of the test tree inspects: the compiled test classes
 * under the base package of the profile.
 *
 * <p>The counterpart of {@link GuardedClasses} for the probes that judge a
 * service's tests rather than its production code. Only classes from a test
 * output location are taken ({@link ImportOption.OnlyIncludeTests}), so the
 * production classes of the same package stay out. An import that finds no
 * class is refused: a probe over no tests passes whatever the tests do.
 */
public final class GuardedTestClasses {

    private GuardedTestClasses() {
    }

    /** The test classes under {@code profile.basePackage()}, never empty. */
    public static JavaClasses of(GuardProfile profile) {
        JavaClasses classes = new ClassFileImporter()
            .withImportOption(new ImportOption.OnlyIncludeTests())
            .importPackages(profile.basePackage());
        if (classes.isEmpty()) {
            throw new IllegalStateException("no test class found under the base package '"
                + profile.basePackage() + "' of the guard profile of " + profile.service()
                + "; a probe over no tests would pass whatever the tests do");
        }
        return classes;
    }
}
