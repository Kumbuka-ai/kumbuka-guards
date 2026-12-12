/*
 * Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
 * SPDX-License-Identifier: AGPL-3.0-only
 * This file is part of Kumbuka and is licensed under the GNU Affero
 * General Public License v3.0 only. See the LICENSE file in the
 * repository root for the full licence text.
 */
package ai.kumbuka.guards.fixtures.logaccess.good.domain;

/** A domain class: it logs nothing. */
public final class NoteService {

    public int count(java.util.List<String> notes) {
        return notes.size();
    }
}
