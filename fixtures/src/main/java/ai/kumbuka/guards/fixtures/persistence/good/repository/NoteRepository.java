/*
 * Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
 * SPDX-License-Identifier: AGPL-3.0-only
 * This file is part of Kumbuka and is licensed under the GNU Affero
 * General Public License v3.0 only. See the LICENSE file in the
 * repository root for the full licence text.
 */
package ai.kumbuka.guards.fixtures.persistence.good.repository;

import ai.kumbuka.guards.fixtures.persistence.good.domain.Note;
import jakarta.persistence.EntityManager;
import jakarta.persistence.NoResultException;

/** The sound case: the access API in repository. */
public class NoteRepository {

    private final EntityManager entities;

    public NoteRepository(EntityManager entities) {
        this.entities = entities;
    }

    public Note read(long id) {
        try {
            return entities.find(Note.class, id);
        } catch (NoResultException absent) {
            return null;
        }
    }
}
