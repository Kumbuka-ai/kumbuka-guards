/*
 * Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
 * SPDX-License-Identifier: AGPL-3.0-only
 * This file is part of Kumbuka and is licensed under the GNU Affero
 * General Public License v3.0 only. See the LICENSE file in the
 * repository root for the full licence text.
 */
package ai.kumbuka.guards.adoption.adapter.rest;

import ai.kumbuka.guards.adoption.adapter.payload.RefusalDataPayload;
import ai.kumbuka.guards.adoption.adapter.payload.RefusalPayload;
import ai.kumbuka.guards.adoption.surface.RefusalCode;

/** The edge of REST: maps a refusal to its envelope (C8.2). */
public final class RefusalMapper {
    private RefusalMapper() {
    }

    public static RefusalPayload envelope(RefusalCode code) {
        return new RefusalPayload(code.name(), new RefusalDataPayload(null, null, null, null));
    }
}
