/*
 * Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
 * SPDX-License-Identifier: AGPL-3.0-only
 * This file is part of Kumbuka and is licensed under the GNU Affero
 * General Public License v3.0 only. See the LICENSE file in the
 * repository root for the full licence text.
 */
package ai.kumbuka.guards.fixtures.verbsurface.bad.adapter.rest;

import jakarta.ws.rs.DELETE;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.Path;

/** The REST adapter, with a route nobody declared. */
@Path("/api")
public class NoteResource {

    @GET
    @Path("/{scope}/{selector}")
    public String query() {
        return "query";
    }

    @DELETE
    @Path("/{scope}/{selector}/{id}")
    public String delete() {
        return "delete";
    }

    @GET
    @Path("/{scope}/admin/statuses")
    public String statuses() {
        return "statuses";
    }

    @POST
    @Path("/admin/{scope}/statuses")
    public String declareStatus() {
        return "declared";
    }

    public String helper() {
        return "no route";
    }
}
