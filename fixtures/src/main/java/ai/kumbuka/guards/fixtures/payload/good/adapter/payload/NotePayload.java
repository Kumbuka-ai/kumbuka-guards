/*
 * Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
 * SPDX-License-Identifier: AGPL-3.0-only
 * This file is part of Kumbuka and is licensed under the GNU Affero
 * General Public License v3.0 only. See the LICENSE file in the
 * repository root for the full licence text.
 */
package ai.kumbuka.guards.fixtures.payload.good.adapter.payload;

import com.fasterxml.jackson.annotation.JsonProperty;

import java.util.Map;

/**
 * An answer: a record with explicit snake_case names, the content of fields a map.
 *
 * @param address the address of the note
 * @param fields  the fields of the note
 */
public record NotePayload(@JsonProperty("address") String address, @JsonProperty("fields") Map<String, Object> fields) {
}
