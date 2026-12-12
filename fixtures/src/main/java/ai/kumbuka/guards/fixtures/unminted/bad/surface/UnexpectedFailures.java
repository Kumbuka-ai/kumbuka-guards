/*
 * Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
 * SPDX-License-Identifier: AGPL-3.0-only
 * This file is part of Kumbuka and is licensed under the GNU Affero
 * General Public License v3.0 only. See the LICENSE file in the
 * repository root for the full licence text.
 */
package ai.kumbuka.guards.fixtures.unminted.bad.surface;

/** A mint that hands out a reference it did not draw. */
public final class UnexpectedFailures {
    private UnexpectedFailures() {
    }

    public static Refusal refuse(String reference) {
        return Refusal.unexpected(reference);
    }
}
