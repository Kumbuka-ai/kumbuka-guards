/*
 * Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
 * SPDX-License-Identifier: AGPL-3.0-only
 * This file is part of Kumbuka and is licensed under the GNU Affero
 * General Public License v3.0 only. See the LICENSE file in the
 * repository root for the full licence text.
 */
package ai.kumbuka.guards.fixtures.refusalcoverage.good.contract;

/** The marked test: it raises each code it can with the marked value. */
class MarkedIT {
    static final String MARK = "planted-value-7f3a";

    void every_code() {
        raise(RefusalCode.NOT_FOUND, MARK);
        raise(RefusalCode.SCOPE_LOCKED, MARK);
    }
}
