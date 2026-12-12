/*
 * Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
 * SPDX-License-Identifier: AGPL-3.0-only
 * This file is part of Kumbuka and is licensed under the GNU Affero
 * General Public License v3.0 only. See the LICENSE file in the
 * repository root for the full licence text.
 */
package ai.kumbuka.guards.fixtures.bundles.good.repository;

/** A repository speaks SQL, which reads as prose, and reaches no caller. */
public final class NoteRepository {

    static final String SELECT = "SELECT id FROM note WHERE scope_id = ? AND state IS NOT NULL";
}
