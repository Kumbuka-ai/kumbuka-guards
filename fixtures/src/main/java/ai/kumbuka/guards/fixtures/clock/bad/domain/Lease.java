/*
 * Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
 * SPDX-License-Identifier: AGPL-3.0-only
 * This file is part of Kumbuka and is licensed under the GNU Affero
 * General Public License v3.0 only. See the LICENSE file in the
 * repository root for the full licence text.
 */
package ai.kumbuka.guards.fixtures.clock.bad.domain;

import java.time.Clock;
import java.time.Instant;
import java.util.function.Supplier;

/** THE PLANTED DEFECT: three reads of the time past the injected clock, and one that keeps to it. */
public final class Lease {

    private final Clock clock;

    public Lease(Clock clock) {
        this.clock = clock;
    }

    public Instant start() {
        return Instant.now();
    }

    public long millis() {
        return System.currentTimeMillis();
    }

    public Supplier<Instant> later() {
        return Instant::now;
    }

    public Clock own() {
        return Clock.systemUTC();
    }

    public Instant admitted() {
        return Instant.now(clock);
    }
}
