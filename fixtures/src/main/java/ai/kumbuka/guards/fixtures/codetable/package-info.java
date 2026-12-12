/*
 * Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
 * SPDX-License-Identifier: AGPL-3.0-only
 * This file is part of Kumbuka and is licensed under the GNU Affero
 * General Public License v3.0 only. See the LICENSE file in the
 * repository root for the full licence text.
 */
/**
 * The fixture of {@code SharedCodeTableProbe}: the code table and the payload
 * of data of each case. {@code good} carries every row of binding every with
 * its status, three conditional rows and a code of its own; {@code missing}
 * lacks {@code HEADER_INVALID}; {@code status} answers
 * {@code CONFLICT_TOKEN_STALE} with 409; {@code member} writes the member
 * {@code holder}.
 */
package ai.kumbuka.guards.fixtures.codetable;
