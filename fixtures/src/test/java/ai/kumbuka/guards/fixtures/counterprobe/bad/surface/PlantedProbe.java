/*
 * Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
 * SPDX-License-Identifier: AGPL-3.0-only
 * This file is part of Kumbuka and is licensed under the GNU Affero
 * General Public License v3.0 only. See the LICENSE file in the
 * repository root for the full licence text.
 */
package ai.kumbuka.guards.fixtures.counterprobe.bad.surface;

import ai.kumbuka.guards.fixtures.counterprobe.bad.CounterProbe;
import ai.kumbuka.guards.fixtures.counterprobe.bad.surface.RefusalCode;

/**
 * THE PLANTED DEFECT: a counter-probe that imports a production type, names
 * one by its qualified name, and uses one of its own package. The name
 * ai.kumbuka.guards.fixtures.counterprobe.bad.domain.EntryType in this comment
 * is no use.
 */
@CounterProbe
class PlantedProbe {

    Object kind = ai.kumbuka.guards.fixtures.counterprobe.bad.domain.EntryType.DECISION;
    Object bound = Bound.MAX;
    String text = "ai.kumbuka.guards.fixtures.counterprobe.bad.surface.RefusalCode in a string is no use";
}
