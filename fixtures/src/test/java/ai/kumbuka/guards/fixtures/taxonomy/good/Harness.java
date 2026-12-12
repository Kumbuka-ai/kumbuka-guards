/*
 * Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
 * SPDX-License-Identifier: AGPL-3.0-only
 * This file is part of Kumbuka and is licensed under the GNU Affero
 * General Public License v3.0 only. See the LICENSE file in the
 * repository root for the full licence text.
 */
package ai.kumbuka.guards.fixtures.taxonomy.good;

/** A harness that starts the database for a probe that drives it without the service. */
public final class Harness {

    private Harness() {
    }

    static Object start() {
        return new ai.kumbuka.guards.fixtures.taxonomy.PostgreSQLContainer("postgres:16");
    }
}
