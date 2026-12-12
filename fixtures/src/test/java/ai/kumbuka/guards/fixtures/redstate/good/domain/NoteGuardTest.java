/*
 * Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
 * SPDX-License-Identifier: AGPL-3.0-only
 * This file is part of Kumbuka and is licensed under the GNU Affero
 * General Public License v3.0 only. See the LICENSE file in the
 * repository root for the full licence text.
 */
package ai.kumbuka.guards.fixtures.redstate.good.domain;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/** A gate by its name, outside the gate package, with its red run observed. */
class NoteGuardTest {

    @Test
    void the_guard_reports_a_planted_case() {
        assertThat(List.of("planted")).as("""
            RED STATE, observed: the planted case is reported""").hasSize(1);
    }
}
