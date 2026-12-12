/*
 * Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
 * SPDX-License-Identifier: AGPL-3.0-only
 * This file is part of Kumbuka and is licensed under the GNU Affero
 * General Public License v3.0 only. See the LICENSE file in the
 * repository root for the full licence text.
 */
package ai.kumbuka.guards.adoption.surface;

import ai.kumbuka.guards.adoption.domain.Note;
import ai.kumbuka.guards.adoption.domain.NoteService;

/** The verb surface: the check order, once for both adapters. */
public class VerbSurface {
    private final NoteService notes;
    private final PlatformLog log;

    public VerbSurface(NoteService notes, PlatformLog log) {
        this.notes = notes;
        this.log = log;
    }

    public Note read(String scope, long id) {
        log.written(SurfaceDeclaration.READ);
        return notes.read(scope, id);
    }
}
