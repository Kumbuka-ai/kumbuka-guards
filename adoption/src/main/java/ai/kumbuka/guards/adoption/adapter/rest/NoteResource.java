/*
 * Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
 * SPDX-License-Identifier: AGPL-3.0-only
 * This file is part of Kumbuka and is licensed under the GNU Affero
 * General Public License v3.0 only. See the LICENSE file in the
 * repository root for the full licence text.
 */
package ai.kumbuka.guards.adoption.adapter.rest;

import ai.kumbuka.guards.adoption.adapter.payload.NotePayload;
import ai.kumbuka.guards.adoption.domain.Note;
import ai.kumbuka.guards.adoption.surface.VerbSurface;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;

/** The REST adapter: it calls the verb surface and answers with a record. */
@Path("/api")
public class NoteResource {
    private final VerbSurface surface;

    public NoteResource(VerbSurface surface) {
        this.surface = surface;
    }

    @GET
    @Path("/{scope}/note/{id}")
    public NotePayload read(@PathParam("scope") String scope, @PathParam("id") long id) {
        Note note = surface.read(scope, id);
        return new NotePayload("notes://" + scope + "/note/" + id, note.updatedAt());
    }
}
