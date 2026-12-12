/*
 * Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
 * SPDX-License-Identifier: AGPL-3.0-only
 * This file is part of Kumbuka and is licensed under the GNU Affero
 * General Public License v3.0 only. See the LICENSE file in the
 * repository root for the full licence text.
 */
package ai.kumbuka.guards.fixtures.impl.good;

/** The sound case: the service is a class named after what it does. */
public class OrderService {

    /** Places an order and returns its number. */
    public long place(String item) {
        return item.length();
    }
}
