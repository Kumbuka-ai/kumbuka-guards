/*
 * Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
 * SPDX-License-Identifier: AGPL-3.0-only
 * This file is part of Kumbuka and is licensed under the GNU Affero
 * General Public License v3.0 only. See the LICENSE file in the
 * repository root for the full licence text.
 */
package ai.kumbuka.guards.fixtures.refusals.good.surface;

/** The catalogue of the codes the service answers with. */
public enum RefusalCode {
    NOT_FOUND, UNEXPECTED_FAILURE, PAYLOAD_MALFORMED, CONFLICT_TOKEN_STALE
}
