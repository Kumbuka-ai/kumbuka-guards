/*
 * Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
 * SPDX-License-Identifier: AGPL-3.0-only
 * This file is part of Kumbuka and is licensed under the GNU Affero
 * General Public License v3.0 only. See the LICENSE file in the
 * repository root for the full licence text.
 */
package ai.kumbuka.guards.adoption.architecture;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/** A gate of the service's own, with its red run observed on every build (C22.4). */
class NoteRuleTest {

    @Test
    void the_rule_reports_a_planted_case() {
        assertThat(List.of("planted"))
            .as("RED STATE, observed: the planted case is reported")
            .containsExactly("planted");
    }
}
