/*
 * Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
 * SPDX-License-Identifier: AGPL-3.0-only
 * This file is part of Kumbuka and is licensed under the GNU Affero
 * General Public License v3.0 only. See the LICENSE file in the
 * repository root for the full licence text.
 */
package ai.kumbuka.guards.adoption.repository;

/** The keyset clause of a page, in the one class C9.3 names. */
public record KeysetClause(int size) {

    /** The clause of the first page. */
    public static final KeysetClause FIRST_PAGE = new KeysetClause(50);
}
