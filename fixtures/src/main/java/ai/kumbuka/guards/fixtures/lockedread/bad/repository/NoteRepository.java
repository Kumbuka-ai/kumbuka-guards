/*
 * Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
 * SPDX-License-Identifier: AGPL-3.0-only
 * This file is part of Kumbuka and is licensed under the GNU Affero
 * General Public License v3.0 only. See the LICENSE file in the
 * repository root for the full licence text.
 */
package ai.kumbuka.guards.fixtures.lockedread.bad.repository;

import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;

/** THE PLANTED DEFECT: two locking reads without a refresh, and one that refreshes through a helper. */
public class NoteRepository {

    private final EntityManager entities;

    public NoteRepository(EntityManager entities) {
        this.entities = entities;
    }

    public Object lockedJpql(long id) {
        return entities.createQuery("SELECT n FROM Note n WHERE n.id = :id")
            .setParameter("id", id)
            .setLockMode(LockModeType.PESSIMISTIC_WRITE)
            .getSingleResult();
    }

    public Object lockedNative(long id) {
        // underLock is named here in a comment and refreshes nothing.
        return entities.createNativeQuery("SELECT * FROM note WHERE id = ? FOR UPDATE")
            .setParameter(1, id)
            .getSingleResult();
    }

    public Object lockedAndRefreshed(long id) {
        return at(id, LockModeType.PESSIMISTIC_WRITE);
    }

    private Object at(long id, LockModeType mode) {
        Object found = entities.find(Object.class, id, mode);
        entities.refresh(found);
        return found;
    }
}
