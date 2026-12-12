/*
 * Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
 * SPDX-License-Identifier: AGPL-3.0-only
 * This file is part of Kumbuka and is licensed under the GNU Affero
 * General Public License v3.0 only. See the LICENSE file in the
 * repository root for the full licence text.
 */
package ai.kumbuka.guards.fixtures.lockedread.good.repository;

import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;

/** The sound case: every locking read answers through underLock, which refreshes. */
public class NoteRepository {

    private final EntityManager entities;

    public NoteRepository(EntityManager entities) {
        this.entities = entities;
    }

    public Object lockedJpql(long id) {
        return underLock(entities.createQuery("SELECT n FROM Note n WHERE n.id = :id")
            .setParameter("id", id)
            .setLockMode(LockModeType.PESSIMISTIC_WRITE)
            .getSingleResult());
    }

    public Object lockedNative(long id) {
        return underLock(entities.createNativeQuery("SELECT * FROM note WHERE id = ? FOR NO KEY UPDATE")
            .setParameter(1, id)
            .getSingleResult());
    }

    private Object underLock(Object found) {
        entities.refresh(found);
        return found;
    }
}
