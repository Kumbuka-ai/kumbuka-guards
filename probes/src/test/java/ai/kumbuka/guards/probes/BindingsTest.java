/*
 * Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
 * SPDX-License-Identifier: AGPL-3.0-only
 * This file is part of Kumbuka and is licensed under the GNU Affero
 * General Public License v3.0 only. See the LICENSE file in the
 * repository root for the full licence text.
 */
package ai.kumbuka.guards.probes;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** An address, its REST path and its scope, as C3.1 and C6.4 relate them. */
class BindingsTest {

    @Test
    void derives_the_path_and_the_scope_of_an_address() {
        assertThat(Bindings.pathOf("notes://probe-notes/note/7")).isEqualTo("/api/probe-notes/note/7");
        assertThat(Bindings.scopeOf("notes://probe-notes/note/7")).isEqualTo("probe-notes");
        assertThat(Bindings.withScope("notes://probe-notes/note/7", "nowhere")).isEqualTo("notes://nowhere/note/7");
    }

    @Test
    void puts_a_path_the_given_number_of_marker_segments_below_an_object() {
        String address = "notes://probe-notes/note/7";
        assertThat(Bindings.below(address, 1)).isEqualTo(Bindings.pathOf(address) + "/" + WireRules.MARK)
            .isEqualTo("/api/probe-notes/note/7/zzprobe7781");
        assertThat(Bindings.below(address, 2)).isEqualTo("/api/probe-notes/note/7/zzprobe7781/zzprobe7781");
        assertThatThrownBy(() -> Bindings.below(address, 0)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void renders_each_placeholder_and_a_fresh_unique_value_each_time() {
        Bindings bindings = new Bindings("probe-notes", "notes://probe-notes/note/7", "u1");
        assertThat(bindings.render("{path}:withdraw {scope} {unique} {address}"))
            .isEqualTo("/api/probe-notes/note/7:withdraw probe-notes u1 notes://probe-notes/note/7");
        assertThat(Bindings.fresh()).matches("u[0-9a-f]{12}").isNotEqualTo(Bindings.fresh());
    }

    @Test
    void refuses_to_render_an_object_it_was_not_given() {
        assertThatThrownBy(() -> Bindings.in("probe-notes").render("{path}"))
            .hasMessageContaining("gave it no address");
    }
}
