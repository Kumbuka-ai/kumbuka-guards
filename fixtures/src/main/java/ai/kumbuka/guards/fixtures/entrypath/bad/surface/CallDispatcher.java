/*
 * Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
 * SPDX-License-Identifier: AGPL-3.0-only
 * This file is part of Kumbuka and is licensed under the GNU Affero
 * General Public License v3.0 only. See the LICENSE file in the
 * repository root for the full licence text.
 */
package ai.kumbuka.guards.fixtures.entrypath.bad.surface;

import ai.kumbuka.guards.fixtures.entrypath.bad.domain.NoteService;

/** A router between the adapters and the verb surface, which reaches the domain service itself. */
public class CallDispatcher {
    private final NoteService notes = new NoteService();

    public String dispatch(String address) {
        return notes.read(address);
    }
}
