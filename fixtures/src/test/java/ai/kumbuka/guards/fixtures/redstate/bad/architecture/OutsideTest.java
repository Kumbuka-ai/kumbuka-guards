/*
 * Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
 * SPDX-License-Identifier: AGPL-3.0-only
 * This file is part of Kumbuka and is licensed under the GNU Affero
 * General Public License v3.0 only. See the LICENSE file in the
 * repository root for the full licence text.
 */
package ai.kumbuka.guards.fixtures.redstate.bad.architecture;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/** THE PLANTED DEFECT: the marker stands in a field and a comment, outside every assertion description. */
class OutsideTest {

    private static final String NOTE = "RED STATE, observed: once, by hand";

    /* RED STATE, observed: in a comment */
    @Test
    void a_rule_holds() {
        assertThat(List.of(NOTE)).as("the rule").isNotEmpty();
    }
}
