/*
 * Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
 * SPDX-License-Identifier: AGPL-3.0-only
 * This file is part of Kumbuka and is licensed under the GNU Affero
 * General Public License v3.0 only. See the LICENSE file in the
 * repository root for the full licence text.
 */
package ai.kumbuka.guards.fixtures.taxonomy.loose;

/** The containers of the tests, started once: an identity provider, and no database among them. */
public final class Stack {

    private static Object idp;

    private Stack() {
    }

    public static synchronized void start() {
        if (idp == null) {
            idp = new StringBuilder("keycloak");
        }
    }
}
