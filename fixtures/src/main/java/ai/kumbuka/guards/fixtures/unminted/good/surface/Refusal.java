/*
 * Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
 * SPDX-License-Identifier: AGPL-3.0-only
 * This file is part of Kumbuka and is licensed under the GNU Affero
 * General Public License v3.0 only. See the LICENSE file in the
 * repository root for the full licence text.
 */
package ai.kumbuka.guards.fixtures.unminted.good.surface;

/** The envelope of a refusal. */
public record Refusal(String reason, String reference) {

    /** The bare factory: the envelope of an unexpected failure, from a reference it is handed. */
    public static Refusal unexpected(String reference) {
        return new Refusal("UNEXPECTED_FAILURE", reference);
    }

    /** Another factory, which the mint does not use. */
    public static Refusal other(String reference) {
        return new Refusal("OTHER", reference);
    }
}
