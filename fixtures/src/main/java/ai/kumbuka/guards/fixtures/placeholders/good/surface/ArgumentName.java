/*
 * Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
 * SPDX-License-Identifier: AGPL-3.0-only
 * This file is part of Kumbuka and is licensed under the GNU Affero
 * General Public License v3.0 only. See the LICENSE file in the
 * repository root for the full licence text.
 */
package ai.kumbuka.guards.fixtures.placeholders.good.surface;

/** An argument of the declaration, built only from it. */
public final class ArgumentName {

    private final String name;

    private ArgumentName(String name) {
        this.name = name;
    }

    static ArgumentName declared(String name) {
        return new ArgumentName(name);
    }

    @Override
    public String toString() {
        return name;
    }
}
