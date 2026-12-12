/*
 * Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
 * SPDX-License-Identifier: AGPL-3.0-only
 * This file is part of Kumbuka and is licensed under the GNU Affero
 * General Public License v3.0 only. See the LICENSE file in the
 * repository root for the full licence text.
 */
package ai.kumbuka.guards.adoption.repository;

import ai.kumbuka.guards.adoption.domain.Note;
import ai.kumbuka.guards.adoption.tenancy.TenantBound;
import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;
import jakarta.transaction.Transactional;

import java.util.Optional;

/**
 * The repository: the access API, bound to the tenant, each public method
 * in a transaction (C19.3), and a locking read that refreshes under the
 * lock (C11.1).
 */
@TenantBound
public class NoteRepository {
    private final EntityManager entities;

    public NoteRepository(EntityManager entities) {
        this.entities = entities;
    }

    @Transactional
    public Optional<Note> find(long id) {
        return Optional.ofNullable(entities.find(Note.class, id));
    }

    @Transactional
    public Note lock(long id) {
        return underLock(entities.find(Note.class, id, LockModeType.PESSIMISTIC_WRITE));
    }

    @Transactional
    public int statuses() {
        return KeysetClause.FIRST_PAGE.size();
    }

    private Note underLock(Note note) {
        entities.refresh(note);
        return note;
    }
}
