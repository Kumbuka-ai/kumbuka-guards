/*
 * Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
 * SPDX-License-Identifier: AGPL-3.0-only
 * This file is part of Kumbuka and is licensed under the GNU Affero
 * General Public License v3.0 only. See the LICENSE file in the
 * repository root for the full licence text.
 */
package ai.kumbuka.guards.fixtures.entrypath.good.adapter.rest;

import ai.kumbuka.guards.fixtures.entrypath.good.surface.Bound;
import ai.kumbuka.guards.fixtures.entrypath.good.surface.VerbSurface;

/** The REST adapter: it calls the verb surface. */
public class NoteResource {
    private final VerbSurface verbs = new VerbSurface();

    public String read(String address) {
        return verbs.read(address) + new Bound(1).value();
    }
}
