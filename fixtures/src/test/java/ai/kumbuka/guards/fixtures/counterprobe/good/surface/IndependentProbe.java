/*
 * Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
 * SPDX-License-Identifier: AGPL-3.0-only
 * This file is part of Kumbuka and is licensed under the GNU Affero
 * General Public License v3.0 only. See the LICENSE file in the
 * repository root for the full licence text.
 */
package ai.kumbuka.guards.fixtures.counterprobe.good.surface;

import ai.kumbuka.guards.fixtures.counterprobe.good.CounterProbe;

import java.util.List;

/** The sound case: a counter-probe whose expectation is its own. */
@CounterProbe
class IndependentProbe {

    List<String> expected = List.of("NOT_FOUND", "UNEXPECTED_FAILURE");
}
