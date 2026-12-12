/*
 * Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
 * SPDX-License-Identifier: AGPL-3.0-only
 * This file is part of Kumbuka and is licensed under the GNU Affero
 * General Public License v3.0 only. See the LICENSE file in the
 * repository root for the full licence text.
 */
package ai.kumbuka.guards.adoption.adapter.rest;

import jakarta.ws.rs.GET;
import jakarta.ws.rs.Path;

/** The literal path declaration (C3.2). */
@Path("/api/declaration")
public class DeclarationResource {
    @GET
    public String declaration() {
        return "declaration";
    }
}
