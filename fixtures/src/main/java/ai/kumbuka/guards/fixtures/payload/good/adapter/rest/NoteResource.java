/*
 * Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
 * SPDX-License-Identifier: AGPL-3.0-only
 * This file is part of Kumbuka and is licensed under the GNU Affero
 * General Public License v3.0 only. See the LICENSE file in the
 * repository root for the full licence text.
 */
package ai.kumbuka.guards.fixtures.payload.good.adapter.rest;

import ai.kumbuka.guards.fixtures.payload.good.adapter.payload.NotePayload;
import jakarta.ws.rs.GET;

import java.util.HashMap;
import java.util.Map;

/** The sound case: the resource answers with a record; a private helper may read into a map. */
public class NoteResource {

    @GET
    public NotePayload read() {
        return new NotePayload("fixture://scope/note/1", readRequest());
    }

    private Map<String, Object> readRequest() {
        return new HashMap<>();
    }
}
