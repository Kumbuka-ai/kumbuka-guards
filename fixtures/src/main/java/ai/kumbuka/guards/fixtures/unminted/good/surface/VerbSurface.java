/*
 * Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
 * SPDX-License-Identifier: AGPL-3.0-only
 * This file is part of Kumbuka and is licensed under the GNU Affero
 * General Public License v3.0 only. See the LICENSE file in the
 * repository root for the full licence text.
 */
package ai.kumbuka.guards.fixtures.unminted.good.surface;

/** The verb surface: it has the mint refuse. */
public class VerbSurface {
    public Refusal fail() {
        return UnexpectedFailures.refuse();
    }
}
