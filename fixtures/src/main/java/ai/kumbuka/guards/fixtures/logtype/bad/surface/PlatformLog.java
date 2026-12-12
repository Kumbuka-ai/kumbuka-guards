/*
 * Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
 * SPDX-License-Identifier: AGPL-3.0-only
 * This file is part of Kumbuka and is licensed under the GNU Affero
 * General Public License v3.0 only. See the LICENSE file in the
 * repository root for the full licence text.
 */
package ai.kumbuka.guards.fixtures.logtype.bad.surface;

/** THE PLANTED DEFECT: a facade method that takes a String. */
public final class PlatformLog {

    public void written(VerbName verb, ScopeId scope) {
        // A facade method as the probe reads it; the fixture writes no line.
    }

    public void said(String text) {
        // A facade method as the probe reads it; the fixture writes no line.
    }
}
