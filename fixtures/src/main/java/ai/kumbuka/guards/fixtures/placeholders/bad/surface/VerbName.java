/*
 * Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
 * SPDX-License-Identifier: AGPL-3.0-only
 * This file is part of Kumbuka and is licensed under the GNU Affero
 * General Public License v3.0 only. See the LICENSE file in the
 * repository root for the full licence text.
 */
package ai.kumbuka.guards.fixtures.placeholders.bad.surface;

/** THE PLANTED DEFECT: a placeholder type with a public constructor from a String. */
public final class VerbName {

    private final String name;

    public VerbName(String name) {
        this.name = name;
    }

    @Override
    public String toString() {
        return name;
    }
}
