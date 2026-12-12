/*
 * Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
 * SPDX-License-Identifier: AGPL-3.0-only
 * This file is part of Kumbuka and is licensed under the GNU Affero
 * General Public License v3.0 only. See the LICENSE file in the
 * repository root for the full licence text.
 */
package ai.kumbuka.guards.adoption.adapter.mcp;

import java.util.List;

/** The tools of the assistant surface, named by the identities of the declaration. */
public final class McpTools {

    private McpTools() {
    }

    public static List<String> names() {
        return List.of("notes_read");
    }
}
