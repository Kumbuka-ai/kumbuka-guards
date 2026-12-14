/*
 * Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
 * SPDX-License-Identifier: AGPL-3.0-only
 * This file is part of Kumbuka and is licensed under the GNU Affero
 * General Public License v3.0 only. See the LICENSE file in the
 * repository root for the full licence text.
 */
package ai.kumbuka.guards.fixtures.closedmodule.prose.adapter.rest;

import jakarta.ws.rs.core.Response;

/** The planted defect: a refused caller gets a sentence written in Java. */
public final class UnauthorizedMapper {

    public Response toResponse(RuntimeException refused) {
        return Response.status(Response.Status.UNAUTHORIZED)
            .entity("the token has expired, sign in again")
            .build();
    }
}
