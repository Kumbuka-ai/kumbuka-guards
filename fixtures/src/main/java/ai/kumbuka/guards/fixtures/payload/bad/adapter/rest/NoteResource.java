/*
 * Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
 * SPDX-License-Identifier: AGPL-3.0-only
 * This file is part of Kumbuka and is licensed under the GNU Affero
 * General Public License v3.0 only. See the LICENSE file in the
 * repository root for the full licence text.
 */
package ai.kumbuka.guards.fixtures.payload.bad.adapter.rest;

import jakarta.ws.rs.GET;

import java.util.List;
import java.util.Map;

/** THE PLANTED DEFECT: answers built as maps. */
public class NoteResource {

    @GET
    Map<String, Object> answer() {
        return Map.of();
    }

    public List<Map<String, Object>> listing() {
        return List.of();
    }

    private Map<String, Object> readRequest() {
        return Map.of();
    }
}
