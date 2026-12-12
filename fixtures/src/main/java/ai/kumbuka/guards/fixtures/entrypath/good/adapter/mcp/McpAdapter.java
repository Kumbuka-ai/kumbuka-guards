/*
 * Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
 * SPDX-License-Identifier: AGPL-3.0-only
 * This file is part of Kumbuka and is licensed under the GNU Affero
 * General Public License v3.0 only. See the LICENSE file in the
 * repository root for the full licence text.
 */
package ai.kumbuka.guards.fixtures.entrypath.good.adapter.mcp;

import ai.kumbuka.guards.fixtures.entrypath.good.surface.VerbSurface;

/** The MCP adapter: it calls the verb surface. */
public class McpAdapter {
    private final VerbSurface verbs = new VerbSurface();

    public String call(String address) {
        return verbs.read(address);
    }
}
