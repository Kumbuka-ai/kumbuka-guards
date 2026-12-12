/*
 * Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
 * SPDX-License-Identifier: AGPL-3.0-only
 * This file is part of Kumbuka and is licensed under the GNU Affero
 * General Public License v3.0 only. See the LICENSE file in the
 * repository root for the full licence text.
 */
package ai.kumbuka.guards.adoption.domain;

import java.time.Clock;

/** The producer of the one clock of the service (C20.1). */
public final class ServiceClock {

    public Clock clock() {
        return Clock.systemUTC();
    }
}
