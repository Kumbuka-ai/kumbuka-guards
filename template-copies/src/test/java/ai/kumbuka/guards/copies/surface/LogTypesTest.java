/*
 * Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
 * SPDX-License-Identifier: AGPL-3.0-only
 * This file is part of Kumbuka and is licensed under the GNU Affero
 * General Public License v3.0 only. See the LICENSE file in the
 * repository root for the full licence text.
 */
package ai.kumbuka.guards.copies.surface;

import org.junit.jupiter.api.Test;

import java.lang.reflect.Constructor;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The two platform types of the canonical sources a log line and a text may
 * carry (C12.3, C13.2): final, with a private constructor, and no public
 * factory from a text or a number.
 */
class LogTypesTest {

    @Test
    void a_count_is_the_size_of_a_collection_and_nothing_else() {
        assertThat(Count.of(List.of("a", "b", "c"))).hasToString("3");
        assertThat(Count.of(Set.of())).hasToString("0");
    }

    @Test
    void a_verb_name_is_built_from_the_declaration_and_compares_by_its_name() {
        assertThat(VerbName.of("copies_read")).hasToString("copies_read")
            .isEqualTo(VerbName.of("copies_read")).isNotEqualTo(VerbName.of("copies_write"))
            .hasSameHashCodeAs(VerbName.of("copies_read"));
    }

    @Test
    void neither_type_can_be_built_from_a_caller_value_outside_its_package() throws Exception {
        for (Class<?> type : List.of(Count.class, VerbName.class)) {
            assertThat(Modifier.isFinal(type.getModifiers())).as("%s is final", type.getSimpleName()).isTrue();
            for (Constructor<?> constructor : type.getDeclaredConstructors()) {
                assertThat(Modifier.isPrivate(constructor.getModifiers())).as("%s constructor", type.getSimpleName())
                    .isTrue();
            }
            for (Method method : type.getDeclaredMethods()) {
                if (Modifier.isPublic(method.getModifiers()) && Modifier.isStatic(method.getModifiers())) {
                    assertThat(method.getParameterTypes()).as("%s.%s", type.getSimpleName(), method.getName())
                        .doesNotContain(String.class, int.class, long.class, Integer.class, Long.class,
                            java.util.UUID.class, java.time.Duration.class);
                }
            }
        }
        assertThat(Modifier.isPublic(VerbName.class.getDeclaredMethod("of", String.class).getModifiers()))
            .as("the factory from a declared name is reachable from the package surface alone").isFalse();
    }
}
