/*
 * Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
 * SPDX-License-Identifier: AGPL-3.0-only
 * This file is part of Kumbuka and is licensed under the GNU Affero
 * General Public License v3.0 only. See the LICENSE file in the
 * repository root for the full licence text.
 */
package ai.kumbuka.guards.fixtures.logtype.bad.surface;

import java.util.UUID;

/** THE PLANTED DEFECT: an allowed type with a public factory from a UUID. */
public final class ScopeId {

    private final UUID id;

    private ScopeId(UUID id) {
        this.id = id;
    }

    public static ScopeId of(UUID id) {
        return new ScopeId(id);
    }

    @Override
    public String toString() {
        return id.toString();
    }
}
