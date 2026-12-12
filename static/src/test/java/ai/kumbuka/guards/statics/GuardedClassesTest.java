/*
 * Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
 * SPDX-License-Identifier: AGPL-3.0-only
 * This file is part of Kumbuka and is licensed under the GNU Affero
 * General Public License v3.0 only. See the LICENSE file in the
 * repository root for the full licence text.
 */
package ai.kumbuka.guards.statics;

import ai.kumbuka.guards.core.GuardProfile;
import ai.kumbuka.guards.core.ProfileKind;
import com.tngtech.archunit.core.domain.JavaClass;
import com.tngtech.archunit.core.domain.JavaClasses;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** The import takes the production classes of the base package and refuses an empty result. */
class GuardedClassesTest {

    @Test
    void imports_the_production_classes_of_the_base_package_and_leaves_the_tests_out() {
        JavaClasses classes = GuardedClasses.of(profile("ai.kumbuka.guards.statics"));

        assertThat(classes.stream().map(JavaClass::getName).toList())
            .contains(GuardedClasses.class.getName())
            .doesNotContain(GuardedClassesTest.class.getName());
    }

    @Test
    void refuses_a_base_package_without_classes() {
        assertThatThrownBy(() -> GuardedClasses.of(profile("ai.kumbuka.absent")))
            .isInstanceOf(IllegalStateException.class)
            .hasMessageStartingWith("no production class found under the base package 'ai.kumbuka.absent' "
                + "of the guard profile of kit");
    }

    private static GuardProfile profile(String basePackage) {
        return new GuardProfile(ProfileKind.SERVICE, "kit", basePackage, List.of(), Map.of());
    }
}
