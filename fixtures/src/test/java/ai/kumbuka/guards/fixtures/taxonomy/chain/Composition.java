/*
 * Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
 * SPDX-License-Identifier: AGPL-3.0-only
 * This file is part of Kumbuka and is licensed under the GNU Affero
 * General Public License v3.0 only. See the LICENSE file in the
 * repository root for the full licence text.
 */
package ai.kumbuka.guards.fixtures.taxonomy.chain;

/** A test resource that starts nothing itself and leaves the start to the stack. */
public class Composition {

    public Object start() {
        Stack.start();
        return "started";
    }
}
