/*
 * Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
 * SPDX-License-Identifier: AGPL-3.0-only
 * This file is part of Kumbuka and is licensed under the GNU Affero
 * General Public License v3.0 only. See the LICENSE file in the
 * repository root for the full licence text.
 */
package ai.kumbuka.guards.adoption.adapter.payload;

import com.fasterxml.jackson.annotation.JsonProperty;

import java.time.Instant;

/**
 * The answer about one note.
 *
 * @param address        the address of the note
 * @param conflictToken  the token of its current state
 */
public record NotePayload(@JsonProperty("address") String address,
                          @JsonProperty("conflict_token") Instant conflictToken) {
}
