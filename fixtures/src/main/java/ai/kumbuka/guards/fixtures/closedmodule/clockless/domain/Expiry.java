/*
 * Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
 * SPDX-License-Identifier: AGPL-3.0-only
 * This file is part of Kumbuka and is licensed under the GNU Affero
 * General Public License v3.0 only. See the LICENSE file in the
 * repository root for the full licence text.
 */
package ai.kumbuka.guards.fixtures.closedmodule.clockless.domain;

import java.time.Instant;

/** The planted defect: the time is read past the injected clock. */
public final class Expiry {

    public boolean passed(Instant until) {
        return Instant.now().isAfter(until);
    }
}
