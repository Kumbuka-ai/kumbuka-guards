/*
 * Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
 * SPDX-License-Identifier: AGPL-3.0-only
 * This file is part of Kumbuka and is licensed under the GNU Affero
 * General Public License v3.0 only. See the LICENSE file in the
 * repository root for the full licence text.
 */
package ai.kumbuka.guards.adoption.adapter.rest;

import ai.kumbuka.guards.adoption.surface.AdministrationSurface;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;

/** The REST adapter of the administration surface, under the reserved segment admin (C3.5). */
@Path("/api/{scope}/admin")
public class VocabularyResource {
    private final AdministrationSurface administration;

    public VocabularyResource(AdministrationSurface administration) {
        this.administration = administration;
    }

    @GET
    @Path("/statuses")
    public int statuses(@PathParam("scope") String scope) {
        return administration.statuses(scope);
    }
}
