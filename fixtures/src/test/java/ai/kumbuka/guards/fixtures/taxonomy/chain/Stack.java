/*
 * Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
 * SPDX-License-Identifier: AGPL-3.0-only
 * This file is part of Kumbuka and is licensed under the GNU Affero
 * General Public License v3.0 only. See the LICENSE file in the
 * repository root for the full licence text.
 */
package ai.kumbuka.guards.fixtures.taxonomy.chain;

/** The containers of the tests, started once: the database among them, constructed in a step of its own. */
public final class Stack {

    private static Object postgres;

    private Stack() {
    }

    public static synchronized void start() {
        if (postgres == null) {
            startPostgres();
        }
    }

    private static void startPostgres() {
        postgres = new ai.kumbuka.guards.fixtures.taxonomy.PostgreSQLContainer("postgres:16");
    }
}
