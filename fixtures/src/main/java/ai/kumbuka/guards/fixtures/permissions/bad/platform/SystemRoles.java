/*
 * Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
 * SPDX-License-Identifier: AGPL-3.0-only
 * This file is part of Kumbuka and is licensed under the GNU Affero
 * General Public License v3.0 only. See the LICENSE file in the
 * repository root for the full licence text.
 */
package ai.kumbuka.guards.fixtures.permissions.bad.platform;

import java.util.Collection;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

/** A role source wrong in every way the probe exists for. */
public final class SystemRoles {
    private static final Map<String, Set<String>> MAPPING = Map.of(
        "owner", Set.of("fixture.note.read"),
        "fixture-reader", Set.of("fixture.note.read", "fixture.note.update"),
        "administration", Set.of("fixture.note.read"),
        "stray", Set.of("fixture.note.read"));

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
