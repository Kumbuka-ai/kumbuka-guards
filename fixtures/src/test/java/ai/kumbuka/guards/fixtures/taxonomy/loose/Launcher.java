/*
 * Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
 * SPDX-License-Identifier: AGPL-3.0-only
 * This file is part of Kumbuka and is licensed under the GNU Affero
 * General Public License v3.0 only. See the LICENSE file in the
 * repository root for the full licence text.
 */
package ai.kumbuka.guards.fixtures.taxonomy.loose;

/** Starts the composition for a test that drives it without the service: a third step from the stack. */
public final class Launcher {

    private Launcher() {
    }

    static Object start() {
        new Composition().start();
        return "started";
    }
}
