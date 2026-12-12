/*
 * Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
 * SPDX-License-Identifier: AGPL-3.0-only
 * This file is part of Kumbuka and is licensed under the GNU Affero
 * General Public License v3.0 only. See the LICENSE file in the
 * repository root for the full licence text.
 */
package ai.kumbuka.guards.fixtures.rawsql.bad.repository;

import ai.kumbuka.guards.fixtures.rawsql.bad.tenancy.TenantBound;
import jakarta.persistence.EntityManager;

/** A bound repository with two native statements. */
@TenantBound
public class NoteRepository {
    private final EntityManager entities;

    public NoteRepository(EntityManager entities) {
        this.entities = entities;
    }

    public Object count() {
        return entities.createNativeQuery("SELECT count(*) FROM note").getSingleResult();
    }

    public Object first() {
        // entities.createNativeQuery("a comment is no statement")
        return entities.createNativeQuery("SELECT min(id) FROM note").getSingleResult();
    }
}
