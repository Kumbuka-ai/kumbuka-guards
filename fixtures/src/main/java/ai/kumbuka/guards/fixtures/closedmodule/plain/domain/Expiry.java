/*
 * Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
 * SPDX-License-Identifier: AGPL-3.0-only
 * This file is part of Kumbuka and is licensed under the GNU Affero
 * General Public License v3.0 only. See the LICENSE file in the
 * repository root for the full licence text.
 */
package ai.kumbuka.guards.fixtures.closedmodule.plain.domain;

import java.time.Clock;
import java.time.Instant;

/** The sound case: the time is read from the injected clock. */
public final class Expiry {

    private final Clock clock;

    public Expiry(Clock clock) {
        this.clock = clock;
    }

    public boolean passed(Instant until) {
        return Instant.now(clock).isAfter(until);
    }
}
