/*
 * Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
 * SPDX-License-Identifier: AGPL-3.0-only
 * This file is part of Kumbuka and is licensed under the GNU Affero
 * General Public License v3.0 only. See the LICENSE file in the
 * repository root for the full licence text.
 */
package ai.kumbuka.guards.fixtures.lockedread.bad.repository.sub;

import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;

/** THE PLANTED DEFECT, one package below repository: a locking read without a refresh. */
public class SubRepository {

    private final EntityManager entities;

    public SubRepository(EntityManager entities) {
        this.entities = entities;
    }

    public Object lockedInSubpackage(long id) {
        return entities.find(Object.class, id, LockModeType.PESSIMISTIC_WRITE);
    }
}
