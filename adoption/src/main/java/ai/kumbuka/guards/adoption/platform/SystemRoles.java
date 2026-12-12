/*
 * Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
 * SPDX-License-Identifier: AGPL-3.0-only
 * This file is part of Kumbuka and is licensed under the GNU Affero
 * General Public License v3.0 only. See the LICENSE file in the
 * repository root for the full licence text.
 */
package ai.kumbuka.guards.adoption.platform;

import java.util.Collection;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

/** The community edition's role source: the roles of the catalogue and the permissions of their rows. */
public final class SystemRoles {
    private static final Map<String, Set<String>> MAPPING = Map.of(
        "owner", Set.of("notes.note.read", "notes.note.update", "notes.vocabulary.manage"),
        "notes-reader", Set.of("notes.note.read"));

    private SystemRoles() {
    }

    public static Set<String> mapped() {
        return MAPPING.keySet();
    }

    public static Set<String> permissionsOf(Collection<String> roles) {
        Set<String> granted = new TreeSet<>();
        roles.forEach(role -> granted.addAll(MAPPING.getOrDefault(role, Set.of())));
        return granted;
    }
}
