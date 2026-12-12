/*
 * Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
 * SPDX-License-Identifier: AGPL-3.0-only
 * This file is part of Kumbuka and is licensed under the GNU Affero
 * General Public License v3.0 only. See the LICENSE file in the
 * repository root for the full licence text.
 */
package ai.kumbuka.guards.fixtures.bundles.bad.domain;

/** THE PLANTED DEFECT: a sentence handed to a refusal, and one kept in a constant. */
public final class NoteService {

    static final String ADVICE = "Send the type again with a hyphen";

    public void lock() {
        throw new FixtureException(FixtureException.Reason.SCOPE_LOCKED, "the scope is locked for writes");
    }
}
