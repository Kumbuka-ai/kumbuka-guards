/*
 * Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
 * SPDX-License-Identifier: AGPL-3.0-only
 * This file is part of Kumbuka and is licensed under the GNU Affero
 * General Public License v3.0 only. See the LICENSE file in the
 * repository root for the full licence text.
 */
package ai.kumbuka.guards.fixtures.txread.good.repository;

import ai.kumbuka.guards.fixtures.txread.good.tenancy.TenantBound;
import jakarta.persistence.EntityManager;
import jakarta.transaction.Transactional;

/** A bound repository whose class carries the transaction. */
@TenantBound
@Transactional
public class TagRepository {
    private EntityManager entities;

    public Object find(long id) {
        return entities.find(Object.class, id);
    }
}
