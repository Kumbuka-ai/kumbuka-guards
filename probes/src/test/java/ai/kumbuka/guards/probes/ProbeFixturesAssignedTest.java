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

/** The members a service assigns to each object, as the probe fixture names them under {@code assigned}. */
class ProbeFixturesAssignedTest {

    @Test
    void reads_the_assigned_members_and_none_where_the_fixture_names_none() {
        assertThat(ProbeFixtures.load("fixtures/notes-assigned.yaml").assigned()).containsExactly("fields.number");
        assertThat(ProbeFixtures.load("fixtures/notes.yaml").assigned()).isEmpty();
    }

    @Test
    void refuses_a_path_that_is_no_member_path() {
        assertThatThrownBy(() -> ProbeFixtures.load("fixtures/assigned-malformed.yaml"))
            .isInstanceOf(ProbeFixtureException.class)
            .hasMessageContaining("assigned[0]: 'fields.Number' is no member path");
    }
}
