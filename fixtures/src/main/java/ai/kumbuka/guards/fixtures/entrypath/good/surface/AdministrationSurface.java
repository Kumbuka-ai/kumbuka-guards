/*
 * Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
 * SPDX-License-Identifier: AGPL-3.0-only
 * This file is part of Kumbuka and is licensed under the GNU Affero
 * General Public License v3.0 only. See the LICENSE file in the
 * repository root for the full licence text.
 */
package ai.kumbuka.guards.fixtures.entrypath.good.surface;

import ai.kumbuka.guards.fixtures.entrypath.good.domain.NoteService;

/** The administration surface: the entry by which scope vocabulary is kept. */
public class AdministrationSurface {
    private final NoteService notes = new NoteService();

    public String statuses(String scope) {
        return notes.read(scope);
    }
}
