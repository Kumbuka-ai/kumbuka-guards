/*
 * Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
 * SPDX-License-Identifier: AGPL-3.0-only
 * This file is part of Kumbuka and is licensed under the GNU Affero
 * General Public License v3.0 only. See the LICENSE file in the
 * repository root for the full licence text.
 */
package ai.kumbuka.guards.fixtures.rawsql.bad.domain;

import jakarta.persistence.EntityManager;

/** A domain service that issues native SQL itself, without a binding. */
public class NoteService {
    private final EntityManager entities;

    public NoteService(EntityManager entities) {
        this.entities = entities;
    }

    public Object latest() {
        return entities.createNativeQuery("SELECT max(id) FROM note").getSingleResult();
    }
}
