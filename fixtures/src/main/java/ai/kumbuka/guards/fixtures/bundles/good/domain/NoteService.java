/*
 * Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
 * SPDX-License-Identifier: AGPL-3.0-only
 * This file is part of Kumbuka and is licensed under the GNU Affero
 * General Public License v3.0 only. See the LICENSE file in the
 * repository root for the full licence text.
 */
package ai.kumbuka.guards.fixtures.bundles.good.domain;

import java.util.Objects;

/** The sound case: a refusal carries no sentence; a developer note may. */
public final class NoteService {

    public void lock(Object scope) {
        Objects.requireNonNull(scope, "a scope is resolved before it is locked");
        if (scope instanceof String) {
            throw new IllegalStateException("the scope and its mapping have parted");
        }
        throw new FixtureException(FixtureException.Reason.SCOPE_LOCKED, "SCOPE_LOCKED");
    }
}
