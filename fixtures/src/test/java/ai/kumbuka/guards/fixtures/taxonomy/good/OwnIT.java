/*
 * Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
 * SPDX-License-Identifier: AGPL-3.0-only
 * This file is part of Kumbuka and is licensed under the GNU Affero
 * General Public License v3.0 only. See the LICENSE file in the
 * repository root for the full licence text.
 */
package ai.kumbuka.guards.fixtures.taxonomy.good;

import org.junit.jupiter.api.Test;

/** A test class of the fixture. */
class OwnIT {

    Object database = new ai.kumbuka.guards.fixtures.taxonomy.PostgreSQLContainer("postgres:16");

    @Test
    void t() {
        // The fixture runs nothing; the probe reads the class.
    }
}
