/*
 * Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
 * SPDX-License-Identifier: AGPL-3.0-only
 * This file is part of Kumbuka and is licensed under the GNU Affero
 * General Public License v3.0 only. See the LICENSE file in the
 * repository root for the full licence text.
 */
package ai.kumbuka.guards.fixtures.rawsql.good.repository;

import ai.kumbuka.guards.fixtures.rawsql.good.tenancy.TenantBound;
import jakarta.persistence.EntityManager;

/** A repository with one native statement under its binding. */
public class NoteRepository {
    private final EntityManager entities;

    public NoteRepository(EntityManager entities) {
        this.entities = entities;
    }

    @TenantBound
    public Object count() {
        return entities.createNativeQuery("SELECT count(*) FROM note").getSingleResult();
    }
}
