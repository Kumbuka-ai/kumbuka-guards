/*
 * Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
 * SPDX-License-Identifier: AGPL-3.0-only
 * This file is part of Kumbuka and is licensed under the GNU Affero
 * General Public License v3.0 only. See the LICENSE file in the
 * repository root for the full licence text.
 */
package ai.kumbuka.guards.fixtures.txread.bad.repository;

import ai.kumbuka.guards.fixtures.txread.bad.tenancy.TenantBound;
import jakarta.persistence.EntityManager;
import jakarta.transaction.Transactional;

/** A bound repository with a public read outside a transaction. */
@TenantBound
public class NoteRepository {
    private EntityManager entities;

    public Object read(long id) {
        return entities.find(Object.class, id);
    }

    @Transactional
    public Object write(long id) {
        return entities.find(Object.class, id);
    }

    public static String table() {
        return "note";
    }
}
