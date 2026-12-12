/*
 * Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
 * SPDX-License-Identifier: AGPL-3.0-only
 * This file is part of Kumbuka and is licensed under the GNU Affero
 * General Public License v3.0 only. See the LICENSE file in the
 * repository root for the full licence text.
 */
package ai.kumbuka.guards.fixtures.persistence.bad.domain;

import jakarta.persistence.EntityManager;

/** THE PLANTED DEFECT: the access API in the domain. */
public class NoteService {

    private final EntityManager entities;

    public NoteService(EntityManager entities) {
        this.entities = entities;
    }

    public Note read(long id) {
        return entities.find(Note.class, id);
    }
}
