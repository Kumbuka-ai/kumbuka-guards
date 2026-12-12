/*
 * Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
 * SPDX-License-Identifier: AGPL-3.0-only
 * This file is part of Kumbuka and is licensed under the GNU Affero
 * General Public License v3.0 only. See the LICENSE file in the
 * repository root for the full licence text.
 */
package ai.kumbuka.guards.fixtures.bundles.bad.repository;

import ai.kumbuka.guards.fixtures.bundles.bad.domain.FixtureException;

/** THE PLANTED DEFECT: a repository that constructs a refusal, and so reaches a caller. */
public final class NoteRepository {

    public void refuse() {
        throw new FixtureException(FixtureException.Reason.SCOPE_LOCKED, "SCOPE_LOCKED");
    }
}
