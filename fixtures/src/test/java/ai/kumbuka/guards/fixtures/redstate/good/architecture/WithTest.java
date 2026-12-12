/*
 * Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
 * SPDX-License-Identifier: AGPL-3.0-only
 * This file is part of Kumbuka and is licensed under the GNU Affero
 * General Public License v3.0 only. See the LICENSE file in the
 * repository root for the full licence text.
 */
package ai.kumbuka.guards.fixtures.redstate.good.architecture;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/** The sound case: a gate whose red run is observed in an assertion description over two lines. */
class WithTest {

    @Test
    void the_check_reports_a_violation() {
        assertThat(List.of("planted"))
            .as("a planted offence, "
                + "RED STATE, observed: the planted offence is reported")
            .isNotEmpty();
    }
}
