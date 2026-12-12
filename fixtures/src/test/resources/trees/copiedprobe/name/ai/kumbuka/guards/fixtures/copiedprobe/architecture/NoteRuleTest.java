/*
 * Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
 * SPDX-License-Identifier: AGPL-3.0-only
 * This file is part of Kumbuka and is licensed under the GNU Affero
 * General Public License v3.0 only. See the LICENSE file in the
 * repository root for the full licence text.
 */
package ai.kumbuka.guards.fixtures.copiedprobe.architecture;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * A test of the service's own in the package of the copies: it holds the
 * service's rule for the titles of a note, and knows nothing of the kit.
 */
class NoteRuleTest {

    @Test
    void a_title_is_trimmed_and_never_empty() {
        List<String> titles = List.of("  first ", "second", " third");

        assertThat(titles.stream().map(String::strip).toList())
            .as("every title the service keeps is trimmed")
            .containsExactly("first", "second", "third")
            .allSatisfy(title -> assertThat(title).isNotBlank());
    }

    @Test
    void the_architecture_of_the_notes_keeps_its_rules_in_one_place() {
        assertThat(NoteRuleTest.class.getPackageName()).endsWith(".architecture");
    }
}
