/*
 * Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
 * SPDX-License-Identifier: AGPL-3.0-only
 * This file is part of Kumbuka and is licensed under the GNU Affero
 * General Public License v3.0 only. See the LICENSE file in the
 * repository root for the full licence text.
 */
package ai.kumbuka.guards.fixtures.impl;

import ai.kumbuka.guards.core.GuardProfile;
import ai.kumbuka.guards.core.GuardProfileExtension;
import ai.kumbuka.guards.statics.GuardedClasses;
import com.tngtech.archunit.core.domain.JavaClass;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * DEMONSTRATION ONLY, never published: the shape of a static probe of the kit.
 * No class under the base package is named {@code *Impl}, unless the profile
 * declares the departure with its reason.
 *
 * <p>Its name matches none of Surefire's test name patterns, so it runs only
 * through the harness, against a fixture profile.
 */
@ExtendWith(GuardProfileExtension.class)
class NoImplSuffixProbe {

    @Test
    void no_class_under_the_base_package_is_named_impl(GuardProfile profile) {
        String guard = NoImplSuffixProbe.class.getSimpleName();
        List<String> offenders = GuardedClasses.of(profile).stream()
            .filter(type -> type.getSimpleName().endsWith("Impl"))
            .map(JavaClass::getName)
            .filter(name -> profile.exceptionFor(guard, name).isEmpty())
            .sorted()
            .toList();

        assertThat(offenders)
            .as("classes named *Impl under %s; name the class after what it does, "
                + "or declare the departure with its reason in the profile", profile.basePackage())
            .isEmpty();
    }
}
