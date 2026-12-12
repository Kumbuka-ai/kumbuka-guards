/*
 * Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
 * SPDX-License-Identifier: AGPL-3.0-only
 * This file is part of Kumbuka and is licensed under the GNU Affero
 * General Public License v3.0 only. See the LICENSE file in the
 * repository root for the full licence text.
 */
package ai.kumbuka.guards.adoption.domain;

import ai.kumbuka.guards.adoption.repository.NoteRepository;

import java.time.Clock;
import java.time.Instant;

/** The domain service: it reads the time from the injected clock. */
public class NoteService {

    private final NoteRepository notes;
    private final Clock clock;

    public NoteService(NoteRepository notes, Clock clock) {
        this.notes = notes;
        this.clock = clock;
    }

    public Note read(long id) {
        return notes.find(id).orElseThrow(() -> new NotesException(NotesException.Reason.SCOPE_LOCKED));
    }

    public Note touch(long id) {
        Note note = notes.lock(id);
        note.touch(Instant.now(clock));
        return note;
    }
}
