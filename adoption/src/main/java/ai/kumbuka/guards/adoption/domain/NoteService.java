/*
 * Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
 * SPDX-License-Identifier: AGPL-3.0-only
 * This file is part of Kumbuka and is licensed under the GNU Affero
 * General Public License v3.0 only. See the LICENSE file in the
 * repository root for the full licence text.
 */
package ai.kumbuka.guards.adoption.domain;

import ai.kumbuka.guards.binding.ScopePermission;
import ai.kumbuka.guards.adoption.repository.NoteRepository;
import io.quarkus.security.PermissionsAllowed;

import java.time.Clock;
import java.time.Instant;

/**
 * The domain service, the gate of every call: each method checks the
 * permission the catalogue gives it over the scope it addresses, and reads
 * the time from the injected clock.
 */
public class NoteService {
    private final NoteRepository notes;
    private final Clock clock;

    public NoteService(NoteRepository notes, Clock clock) {
        this.notes = notes;
        this.clock = clock;
    }

    @PermissionsAllowed(value = "notes.note.read", permission = ScopePermission.class, params = "scope")
    public Note read(String scope, long id) {
        return notes.find(id).orElseThrow(() -> new NotesException(NotesException.Reason.SCOPE_LOCKED));
    }

    @PermissionsAllowed(value = "notes.note.update", permission = ScopePermission.class, params = "scope")
    public Note touch(String scope, long id) {
        Note note = notes.lock(id);
        note.touch(Instant.now(clock));
        return note;
    }

    @PermissionsAllowed(value = "notes.vocabulary.manage", permission = ScopePermission.class, params = "scope")
    public int statuses(String scope) {
        return notes.statuses();
    }
}
