/*
 * Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
 * SPDX-License-Identifier: AGPL-3.0-only
 * This file is part of Kumbuka and is licensed under the GNU Affero
 * General Public License v3.0 only. See the LICENSE file in the
 * repository root for the full licence text.
 */
package ai.kumbuka.guards.adoption.repository;

import ai.kumbuka.guards.adoption.domain.Note;
import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;

import java.util.Optional;

/** The repository: the access API, and a locking read that refreshes under the lock (C11.1). */
public class NoteRepository {

    private final EntityManager entities;

    public NoteRepository(EntityManager entities) {
        this.entities = entities;
    }

    public Optional<Note> find(long id) {
        return Optional.ofNullable(entities.find(Note.class, id));
    }

    public Note lock(long id) {
        return underLock(entities.find(Note.class, id, LockModeType.PESSIMISTIC_WRITE));
    }

    private Note underLock(Note note) {
        entities.refresh(note);
        return note;
    }
}
