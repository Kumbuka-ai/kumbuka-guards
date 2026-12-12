/*
 * Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
 * SPDX-License-Identifier: AGPL-3.0-only
 * This file is part of Kumbuka and is licensed under the GNU Affero
 * General Public License v3.0 only. See the LICENSE file in the
 * repository root for the full licence text.
 */
package ai.kumbuka.guards.fixtures.logtype.good.surface;

import java.util.UUID;

/** A scope id, built from a resolved scope only. */
public final class ScopeId {

    private final UUID id;

    private ScopeId(UUID id) {
        this.id = id;
    }

    static ScopeId resolved(UUID id) {
        return new ScopeId(id);
    }

    @Override
    public String toString() {
        return id.toString();
    }
}
