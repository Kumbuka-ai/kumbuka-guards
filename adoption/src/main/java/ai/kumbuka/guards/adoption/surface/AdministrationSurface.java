/*
 * Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
 * SPDX-License-Identifier: AGPL-3.0-only
 * This file is part of Kumbuka and is licensed under the GNU Affero
 * General Public License v3.0 only. See the LICENSE file in the
 * repository root for the full licence text.
 */
package ai.kumbuka.guards.adoption.surface;

import ai.kumbuka.guards.adoption.domain.NoteService;

/** The administration surface, by which a scope's vocabulary is kept (C1.6). */
public class AdministrationSurface {
    private final NoteService notes;

    public AdministrationSurface(NoteService notes) {
        this.notes = notes;
    }

    public int statuses(String scope) {
        return notes.statuses(scope);
    }
}
