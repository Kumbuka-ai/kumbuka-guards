/*
 * Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
 * SPDX-License-Identifier: AGPL-3.0-only
 * This file is part of Kumbuka and is licensed under the GNU Affero
 * General Public License v3.0 only. See the LICENSE file in the
 * repository root for the full licence text.
 */
package ai.kumbuka.guards.fixtures.copiedprobe.architecture;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/** Planted: a guard under the name of a guard the kit's drift probe replaces, with a body of its own. */
class TenancyTemplateDriftTest {

    @Test
    void the_template_has_not_drifted() {
        assertThat("tenancy").isNotEmpty();
    }
}
