/*
 * Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
 * SPDX-License-Identifier: AGPL-3.0-only
 * This file is part of Kumbuka and is licensed under the GNU Affero
 * General Public License v3.0 only. See the LICENSE file in the
 * repository root for the full licence text.
 */
package ai.kumbuka.guards.fixtures.validation.bad.adapter.payload;

import jakarta.validation.constraints.Pattern;

/**
 * THE PLANTED DEFECT: a constraint that decides a vocabulary before the scope is known.
 *
 * @param type the type
 */
public record NotePayload(@Pattern(regexp = "^(decision|open-question)$", message = "not a declared selector") String type) {
}
