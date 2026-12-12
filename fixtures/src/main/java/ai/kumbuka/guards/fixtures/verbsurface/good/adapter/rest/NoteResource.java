/*
 * Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
 * SPDX-License-Identifier: AGPL-3.0-only
 * This file is part of Kumbuka and is licensed under the GNU Affero
 * General Public License v3.0 only. See the LICENSE file in the
 * repository root for the full licence text.
 */
package ai.kumbuka.guards.fixtures.verbsurface.good.adapter.rest;

import jakarta.ws.rs.GET;
import jakarta.ws.rs.PATCH;
import jakarta.ws.rs.Path;

/** The REST adapter of the verb surface. */
@Path("/api/")
public class NoteResource {

    @GET
    @Path("{scope}/{selector}")
    public String query() {
        return "query";
    }

    @PATCH
    @Path("/{scope}/{selector}/{id: [0-9]+}")
    public String update() {
        return "update";
    }
}
