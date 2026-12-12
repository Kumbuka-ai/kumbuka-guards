/*
 * Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
 * SPDX-License-Identifier: AGPL-3.0-only
 * This file is part of Kumbuka and is licensed under the GNU Affero
 * General Public License v3.0 only. See the LICENSE file in the
 * repository root for the full licence text.
 */
package ai.kumbuka.guards.fixtures.naming.bad.repository;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;

/** THE PLANTED DEFECT: an entity outside domain, carrying a suffix. */
public class NoteRepository {

    /** An entity nested in a repository: outside domain, named with a suffix. */
    @Entity
    public static class NoteView {

        @Id
        Long id;
    }
}
