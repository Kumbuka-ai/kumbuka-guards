/*
 * Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
 * SPDX-License-Identifier: AGPL-3.0-only
 * This file is part of Kumbuka and is licensed under the GNU Affero
 * General Public License v3.0 only. See the LICENSE file in the
 * repository root for the full licence text.
 */
package ai.kumbuka.guards.copies.domain;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** A page is its objects and where the listing goes on, and nothing else (C9.2). */
class PageTest {

    @Test
    void a_page_holds_its_objects_as_they_were_and_the_cursor_of_the_next() {
        List<String> objects = new ArrayList<>(List.of("a", "b"));
        Page<String> page = new Page<>(objects, Optional.of("cursor"));
        objects.add("c");

        assertThat(page.objects()).as("a page does not change with the list it was made from")
            .containsExactly("a", "b");
        assertThatThrownBy(() -> page.objects().add("d")).isInstanceOf(UnsupportedOperationException.class);
        assertThat(page.nextCursor()).contains("cursor");
    }

    @Test
    void the_last_page_says_so_by_an_empty_cursor_and_never_by_null() {
        assertThat(new Page<>(List.of(), Optional.empty()).nextCursor()).isEmpty();
        assertThatThrownBy(() -> new Page<>(List.of(), null)).isInstanceOf(NullPointerException.class);
    }

    @Test
    void a_page_has_exactly_two_members() {
        assertThat(Page.class.getRecordComponents()).extracting(c -> c.getName())
            .containsExactly("objects", "nextCursor");
    }
}
